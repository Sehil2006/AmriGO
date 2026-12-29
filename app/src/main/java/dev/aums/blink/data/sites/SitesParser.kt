package dev.aums.blink.data.sites

import dev.aums.blink.data.auth.PortalEndpoints
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * HTML parsing for the AUMS Sakai portal pages used by Sites.
 *
 * The portal is legacy Sakai markup with layout tables and JS-driven actions.
 * Parsers key off documented class names, form ids, and column labels so
 * networking stays separate and every shape can be unit tested.
 */
object SitesParser {

    private val whitespace = Regex("\\s+")
    private val sitePath = Regex("/portal/site/([^/?#]+)")
    private val courseCodePattern = Regex("[A-Z0-9]{4,}")

    fun parseSites(html: String): List<SiteTerm>? {
        val document = Jsoup.parse(html)
        val termNodes = document.select(".fav-sites-term")
        if (termNodes.isEmpty()) return null

        val terms = mutableListOf<SiteTerm>()
        for (termNode in termNodes) {
            val termTitle = normalize(
                termNode.selectFirst("h3.favorites-term-header")?.text()
                    ?: termNode.selectFirst("h3")?.text().orEmpty(),
            )
            if (termTitle.isBlank() || termTitle.equals("OTHER", ignoreCase = true)) continue

            val sites = mutableListOf<CourseSite>()
            for (entry in termNode.select(".fav-sites-entry")) {
                if (entry.hasClass("my-workspace")) continue
                val anchor = entry.selectFirst(".fav-title a[href]")
                    ?: entry.selectFirst("a[href]")
                    ?: continue
                val href = anchor.attr("href").trim()
                if (href.isBlank() || href.startsWith("javascript:", ignoreCase = true) || href == "#") {
                    continue
                }
                val absoluteUrl = anchor.absUrl("href").ifBlank { href }
                val siteId = sitePath.find(absoluteUrl)?.groupValues?.getOrNull(1)
                    ?.let { decode(it) }
                    ?: continue
                val fullTitle = normalize(anchor.attr("title")).ifBlank {
                    normalize(anchor.text())
                }
                if (fullTitle.isBlank() || fullTitle.equals("Home", ignoreCase = true)) continue

                sites += CourseSite(
                    id = siteId,
                    title = fullTitle,
                    courseCode = courseCodeFor(fullTitle),
                    termTitle = termTitle,
                )
            }
            if (sites.isNotEmpty()) terms += SiteTerm(title = termTitle, sites = sites)
        }
        return SiteTermOrder.order(terms)
    }

    fun parseTools(html: String, baseUrl: String): SiteToolLinks? {
        val document = parseDocument(html, baseUrl)
        val menu = document.selectFirst("#toolMenu") ?: return null
        var resourcesUrl: String? = null
        var assignmentsUrl: String? = null
        for (anchor in menu.select("a[href]")) {
            val label = normalize(anchor.text())
            val absolute = anchor.absUrl("href").ifBlank { anchor.attr("href") }
            if (absolute.isBlank() || !isHttpsUrl(absolute)) continue
            when {
                label.equals("Resources", ignoreCase = true) && resourcesUrl == null ->
                    resourcesUrl = absolute

                label.equals("Assignments", ignoreCase = true) && assignmentsUrl == null ->
                    assignmentsUrl = absolute
            }
        }

        // Sakai omits the current tool from the rendered tool list. Its link is
        // still present in the menuMessage script, so recover it from there.
        // Without this, a site whose home page is the Assignments tool appears
        // to have Resources only.
        for (script in menu.select("script")) {
            val data = script.data()
            val label = SCRIPT_TITLE.find(data)?.groupValues?.getOrNull(1)
                ?.let { raw -> normalize(Jsoup.parse(raw).text()) }
                ?: continue
            val rawLink = SCRIPT_LINK.find(data)?.groupValues?.getOrNull(1) ?: continue
            val absolute = baseUrl.toHttpUrlOrNull()
                ?.resolve(rawLink)
                ?.toString()
                ?: rawLink
            if (absolute.isBlank() || !isHttpsUrl(absolute)) continue
            when {
                label.equals("Resources", ignoreCase = true) && resourcesUrl == null ->
                    resourcesUrl = absolute

                label.equals("Assignments", ignoreCase = true) && assignmentsUrl == null ->
                    assignmentsUrl = absolute
            }
        }
        return SiteToolLinks(resourcesUrl = resourcesUrl, assignmentsUrl = assignmentsUrl)
    }

    fun parseResourceDirectory(
        html: String,
        baseUrl: String,
        path: String = "",
        fetchedAt: Long = 0L,
    ): ResourceDirectory? {
        val document = parseDocument(html, baseUrl)
        val container = document.selectFirst(".directoryIndex") ?: return null
        val baseHttpUrl = baseUrl.toHttpUrlOrNull()
        val directItems = container.selectFirst("ul")
            ?.children()
            ?.filter { child -> child.tagName() == "li" }
            .orEmpty()
            .ifEmpty { container.select("li") }
        val entries = directItems.mapNotNull { li ->
            val anchor = li.selectFirst("a[href]") ?: li.selectFirst("a[data-url]")
            val rawHref = anchor?.attr("href")?.trim().orEmpty()
            val hrefAttr = rawHref.takeUnless { href ->
                href.isBlank() || href == "#" || href.startsWith("javascript:", ignoreCase = true)
            }.orEmpty()
            val dataUrl = anchor?.attr("data-url")?.trim().orEmpty()
                .ifBlank { li.attr("data-url").trim() }
            val href = hrefAttr.ifBlank { dataUrl }
            if (href.isBlank()) return@mapNotNull null
            val name = normalize(anchor?.text().orEmpty())
                .ifBlank { normalize(li.ownText()) }
            if (name.isBlank() || name == "." || name == "..") return@mapNotNull null

            val absoluteUrl = when {
                hrefAttr.isNotBlank() && anchor != null -> anchor.absUrl("href").ifBlank { href }
                href.startsWith("http://", ignoreCase = true) ||
                    href.startsWith("https://", ignoreCase = true) -> href

                else -> baseHttpUrl?.resolve(href)?.toString() ?: href
            }
            // Portal links must stay on HTTPS; cleartext URLs are dropped.
            if (!isHttpsUrl(absoluteUrl)) return@mapNotNull null
            val isFolder = li.hasClass("folder") ||
                li.hasAttr("data-url") ||
                anchor?.hasClass("folder") == true ||
                anchor?.hasAttr("data-url") == true ||
                li.children().any { child -> child.tagName() == "ul" } ||
                li.classNames().any { it.contains("folder", ignoreCase = true) } ||
                anchor?.classNames()?.any { it.contains("folder", ignoreCase = true) } == true ||
                href.endsWith("/")

            ResourceEntry(
                name = name,
                url = absoluteUrl,
                relativePath = relativeContentPath(absoluteUrl),
                isFolder = isFolder,
            )
        }.distinctBy { entry -> entry.url }
        return ResourceDirectory(
            path = path.trim('/'),
            url = baseUrl,
            entries = entries,
            fetchedAt = fetchedAt,
        )
    }

    fun parseAssignments(html: String, baseUrl: String): List<AssignmentSummary>? {
        val document = parseDocument(html, baseUrl)
        val body = document.selectFirst(".portletBody") ?: document.body()
        val bodyText = normalize(body.text()).lowercase(Locale.ROOT)
        if (bodyText.contains("there are currently no assignments at this location") ||
            bodyText.contains("there are no assignments")
        ) {
            return emptyList()
        }

        for (table in document.select("table")) {
            val rows = table.select("tr").filter { row -> row.closest("table") == table }
            val headerIndex = rows.indexOfFirst { row ->
                row.selectFirst("table") == null && assignmentColumns(cellsOf(row)) != null
            }
            if (headerIndex < 0) continue
            val columns = assignmentColumns(cellsOf(rows[headerIndex])) ?: continue
            val assignments = mutableListOf<AssignmentSummary>()

            for (row in rows.drop(headerIndex + 1)) {
                if (row.selectFirst("table") != null) continue
                val cells = cellsOf(row)
                if (cells.size <= columns.title) continue
                val cellElements = row.children()
                    .filter { child -> child.tagName() == "td" || child.tagName() == "th" }
                val titleCell = cellElements.getOrNull(columns.title) ?: continue
                val anchor = titleCell.selectFirst("a[href]") ?: continue
                val href = anchor.attr("href").trim()
                if (href.isBlank() ||
                    href.startsWith("#") ||
                    href.startsWith("javascript:", ignoreCase = true)
                ) {
                    continue
                }
                val title = normalize(anchor.text()).ifBlank { cells.getOrElse(columns.title) { "" } }
                if (title.isBlank()) continue

                assignments += AssignmentSummary(
                    title = title,
                    status = cells.getOrElse(columns.status) { "" },
                    openDate = columns.open?.let { cells.getOrNull(it) }.orEmpty(),
                    dueDate = columns.due?.let { cells.getOrNull(it) }.orEmpty(),
                    detailUrl = anchor.absUrl("href").ifBlank { href }
                        .takeIf { isHttpsUrl(it) } ?: continue,
                )
            }
            return assignments
        }
        return null
    }

    fun parseSubmissionForm(html: String, baseUrl: String): SubmissionForm? =
        parseSubmissionForm(parseDocument(html, baseUrl), baseUrl)

    fun parseAssignmentDetail(
        html: String,
        baseUrl: String,
        sourceUrl: String = "",
    ): AssignmentDetail? {
        val document = parseDocument(html, baseUrl)
        val body = document.selectFirst(".portletBody") ?: return null
        val summary = parseItemSummary(body)
        val heading = normalize(
            body.select("h3").firstOrNull { heading ->
                val text = normalize(heading.text())
                text.isNotBlank() && !text.equals("Submission", ignoreCase = true)
            }?.text().orEmpty(),
        )
        val summaryTitle = summaryValue(summary, "Title")
        val title = summaryTitle
            ?: heading.substringBefore(" - ").trim().takeIf { it.isNotBlank() }
            ?: return null
        val status = summaryValue(summary, "Status")
            ?: statusFromHeading(heading, title)
            ?: ""

        val form = parseSubmissionForm(document, baseUrl)
        val submissionAttachments = parseSubmissionAttachments(document, baseUrl)
        val instructionSection = instructionSection(body, baseUrl)
        val instructions = instructionSection.text
        val additionalResources = attachmentsAfterHeading(body, baseUrl, "Additional resources for assignment")
        val errors = parseActionErrors(document)

        return AssignmentDetail(
            sourceUrl = sourceUrl,
            title = title,
            status = status,
            dueDate = summaryValue(summary, "Due"),
            submittedDate = summaryValue(summary, "Submitted Date"),
            submittedBy = summaryValue(summary, "Student"),
            resubmissionsAllowed = summaryValue(summary, "Number of resubmissions allowed"),
            acceptResubmissionUntil = summaryValue(summary, "Accept Resubmission Until"),
            gradeScale = summaryValue(summary, "Grade Scale"),
            instructions = instructions,
            instructionLinks = instructionSection.links,
            additionalResources = additionalResources,
            submissionAttachments = submissionAttachments,
            submissionText = form?.textareaValue.orEmpty(),
            allowTextSubmission = form?.hasTextarea == true,
            canSubmit = form != null && !form.isConfirmation,
            submissionForm = form,
            actionErrors = errors,
        )
    }

    fun parseActionErrors(html: String): List<String> = parseActionErrors(Jsoup.parse(html))

    private fun parseActionErrors(document: Document): List<String> =
        document.select(".sak-banner-error, .alertMessage")
            .filterNot { element ->
                element.closest(".modal") != null ||
                    element.id() == "remove-error" ||
                    element.id() == "upload-error"
            }
            .map { element -> normalize(element.text()) }
            .filter { text ->
                text.isNotBlank() &&
                    !text.equals("Error removing image", ignoreCase = true) &&
                    !text.equals("Error uploading image", ignoreCase = true)
            }
            .distinct()

    private fun parseSubmissionForm(document: Document, baseUrl: String): SubmissionForm? {
        val form = document.selectFirst("form#addSubmissionForm") ?: return null
        val fields = linkedMapOf<String, String>()
        for (input in form.select("input[type=hidden]")) {
            val name = input.attr("name").trim()
            if (name.isNotEmpty()) {
                fields[name] = input.attr("value")
            }
        }
        val textarea = form.selectFirst("textarea[name]") ?: form.selectFirst("textarea")
        val textareaName = textarea?.attr("name")?.trim()?.takeIf { it.isNotEmpty() }
        val textareaValue = textarea?.wholeText()?.trim().orEmpty()
        val csrf = fields["sakai_csrf_token"]
            ?: form.selectFirst("input[name=sakai_csrf_token]")?.attr("value")
        val actionUrl = form.absUrl("action").ifBlank { form.attr("action").trim() }
        if (actionUrl.isBlank() || !isHttpsUrl(actionUrl)) return null

        return SubmissionForm(
            actionUrl = actionUrl,
            fields = fields,
            hasTextarea = textarea != null,
            textareaName = textareaName,
            textareaValue = textareaValue,
            hasFileInput = form.selectFirst("input[type=file]") != null,
            csrfToken = csrf,
            isConfirmation = form.selectFirst("input[name=post]") != null,
        )
    }

    private fun parseItemSummary(body: Element): Map<String, String> {
        val summary = linkedMapOf<String, String>()
        for (row in body.select(".itemSummary .row")) {
            val header = normalize(
                row.selectFirst(".itemSummaryHeader")?.text().orEmpty(),
            ).trimEnd(':').trim()
            val value = normalize(row.selectFirst(".itemSummaryValue")?.text().orEmpty())
            if (header.isNotEmpty()) summary[header] = value
        }
        if (summary.isEmpty()) {
            // Submitted-assignment summaries are a plain table with th/td
            // pairs rather than the newer div.row itemSummary layout.
            for (row in body.select(".itemSummary tr")) {
                val headerNode = row.selectFirst("th, .itemSummaryHeader") ?: continue
                val valueNode = row.selectFirst("td, .itemSummaryValue") ?: continue
                val header = normalize(headerNode.text()).trimEnd(':').trim()
                val value = normalize(valueNode.text())
                if (header.isNotEmpty()) summary[header] = value
            }
        }
        if (summary.isEmpty()) {
            for (headerNode in body.select(".itemSummaryHeader")) {
                val header = normalize(headerNode.text()).trimEnd(':').trim()
                val valueNode = headerNode.parent()?.selectFirst(".itemSummaryValue")
                    ?: headerNode.nextElementSibling()?.takeIf {
                        it.hasClass("itemSummaryValue")
                    }
                val value = normalize(valueNode?.text().orEmpty())
                if (header.isNotEmpty()) summary[header] = value
            }
        }
        return summary
    }

    private fun summaryValue(summary: Map<String, String>, key: String): String? =
        summary.entries.firstOrNull { entry -> entry.key.equals(key, ignoreCase = true) }
            ?.value
            ?.takeIf { value -> value.isNotBlank() }

    private fun statusFromHeading(heading: String, title: String): String? {
        val prefix = "$title - "
        if (heading.startsWith(prefix, ignoreCase = true)) {
            return heading.substring(prefix.length).trim().takeIf { it.isNotBlank() }
        }
        return heading.takeIf { it.contains(" - ") }
            ?.substringAfterLast(" - ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private data class InstructionSection(
        val text: String,
        val links: List<InstructionLink>,
    )

    /** Reads the instructions block, preferring "Instructions" over "Assignment Text". */
    private fun instructionSection(body: Element, baseUrl: String): InstructionSection {
        val instructions = sectionContent(body, "Instructions", baseUrl)
        if (instructions.text.isNotBlank() || instructions.links.isNotEmpty()) return instructions
        return sectionContent(body, "Assignment Text", baseUrl)
    }

    private fun sectionContent(
        body: Element,
        headingText: String,
        baseUrl: String,
    ): InstructionSection {
        val heading = body.select("h4, h3").firstOrNull { element ->
            normalize(element.text()).equals(headingText, ignoreCase = true)
        } ?: return InstructionSection("", emptyList())
        val parts = mutableListOf<String>()
        val links = mutableListOf<InstructionLink>()
        var sibling = heading.nextElementSibling()
        while (sibling != null) {
            if (sibling.tagName() in setOf("h3", "h4", "form", "hr")) break
            val text = normalizeBlock(sibling)
            if (text.isNotBlank()) {
                parts += text
                links += instructionLinks(sibling, baseUrl)
            }
            sibling = sibling.nextElementSibling()
        }
        return InstructionSection(
            text = parts.joinToString("\n\n").trim(),
            links = links,
        )
    }

    /**
     * Real anchors inside an instruction block. The visible label is kept as-is
     * and the href is resolved against the page URL. Only http(s) links with a
     * dotted host are kept; portal-host http links are upgraded to https.
     */
    private fun instructionLinks(root: Element, baseUrl: String): List<InstructionLink> {
        val links = mutableListOf<InstructionLink>()
        for (anchor in root.select("a[href]")) {
            val label = normalize(anchor.text())
            if (label.isBlank()) continue
            val url = resolveInstructionLink(anchor, baseUrl) ?: continue
            links += InstructionLink(text = label, url = url)
        }
        return links
    }

    private fun resolveInstructionLink(anchor: Element, baseUrl: String): String? {
        val href = anchor.attr("href").trim()
        if (href.isBlank() ||
            href.startsWith("#") ||
            href.startsWith("javascript:", ignoreCase = true)
        ) {
            return null
        }
        val candidate = if (href.startsWith("www.", ignoreCase = true)) "https://$href" else href
        val resolved = baseUrl.toHttpUrlOrNull()
            ?.resolve(candidate)
            ?.toString()
            ?: anchor.absUrl("href").ifBlank { candidate }
        val parsed = resolved.toHttpUrlOrNull() ?: return null
        if (parsed.host.isBlank() || !parsed.host.contains('.')) return null
        if (parsed.scheme != "https" && parsed.scheme != "http") return null
        val portalHost = PortalEndpoints.BASE_URL.toHttpUrlOrNull()?.host
        val normalized = if (!parsed.isHttps &&
            portalHost != null &&
            parsed.host.equals(portalHost, ignoreCase = true)
        ) {
            parsed.newBuilder().scheme("https").build()
        } else {
            parsed
        }
        return normalized.toString()
    }

    private fun attachmentsAfterHeading(
        body: Element,
        baseUrl: String,
        headingText: String,
    ): List<SiteAttachment> {
        val heading = body.select("h4, h3").firstOrNull { element ->
            normalize(element.text()).equals(headingText, ignoreCase = true)
        } ?: return emptyList()
        var sibling = heading.nextElementSibling()
        while (sibling != null) {
            if (sibling.tagName() in setOf("h3", "h4", "form", "hr")) break
            val list = when {
                sibling.hasClass("attachList") -> sibling
                else -> sibling.selectFirst("ul.attachList, table.attachList")
            }
            if (list != null) return parseAttachmentList(list, baseUrl)
            sibling = sibling.nextElementSibling()
        }
        return emptyList()
    }

    private fun parseSubmissionAttachments(
        document: Document,
        baseUrl: String,
    ): List<SiteAttachment> {
        val panel = document.selectFirst("#attachmentspanel")
        if (panel != null) {
            val rows = panel.select("tr")
            val attachments = mutableListOf<SiteAttachment>()
            if (rows.isNotEmpty()) {
                for (row in rows) {
                    val anchor = row.select("a[href]").firstOrNull { candidate ->
                        val href = candidate.attr("href").trim()
                        href.isNotBlank() &&
                            !href.startsWith("#") &&
                            !href.startsWith("javascript:", ignoreCase = true)
                    } ?: continue
                    val href = anchor.attr("href").trim()
                    val name = normalize(anchor.text())
                    if (name.isBlank()) continue
                    val url = anchor.absUrl("href").ifBlank { href }
                        .takeIf { isHttpsUrl(it) } ?: continue
                    val meta = row.selectFirst(".textPanelFooter")?.let { cleanMeta(it.text()) }
                    attachments += SiteAttachment(
                        name = name,
                        url = url,
                        meta = meta,
                        removeId = parseRemoveAttachmentId(row),
                    )
                }
            }
            if (attachments.isNotEmpty() || panel.selectFirst("ul.attachList") == null) {
                return attachments.distinctBy { attachment -> attachment.url }
            }
        }

        val body = document.selectFirst(".portletBody") ?: return emptyList()
        return attachmentsAfterHeading(body, baseUrl, "Submitted Attachments")
    }

    /**
     * Sakai's submission attachments panel renders a per-file Remove control:
     * `ASN.doStudentViewSubmissionAction('addSubmissionForm', 'removeAttachment', '<id>', ...)`.
     * The id is what the form's `currentAttachment` must carry on removal.
     */
    private fun parseRemoveAttachmentId(row: Element): String? {
        for (element in row.select("[onclick], a[href]")) {
            val onclick = element.attr("onclick")
            if (onclick.isNotBlank()) {
                REMOVE_ATTACHMENT_CALL.find(onclick)?.groupValues?.getOrNull(1)
                    ?.takeIf { id -> id.isNotBlank() }
                    ?.let { id -> return id }
            }
            val href = element.attr("href")
            if (href.isNotBlank() && href.contains("remove", ignoreCase = true)) {
                val id = Regex("""attachmentId=([^&#'"]+)""")
                    .find(href)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.takeIf { value -> value.isNotBlank() }
                if (id != null) return id
            }
        }
        return null
    }

    private fun parseAttachmentList(list: Element, baseUrl: String): List<SiteAttachment> {
        val items = if (list.tagName() == "ul") list.select("li") else list.select("tr")
        return items.mapNotNull { item ->
            val anchor = item.selectFirst("a[href]") ?: return@mapNotNull null
            val href = anchor.attr("href").trim()
            if (href.isBlank() ||
                href.startsWith("#") ||
                href.startsWith("javascript:", ignoreCase = true)
            ) {
                return@mapNotNull null
            }
            val name = normalize(anchor.text())
            if (name.isBlank()) return@mapNotNull null
            val url = anchor.absUrl("href").ifBlank { href }
                .takeIf { isHttpsUrl(it) } ?: return@mapNotNull null
            val meta = item.selectFirst(".textPanelFooter")?.let { cleanMeta(it.text()) }
            SiteAttachment(name = name, url = url, meta = meta)
        }.distinctBy { attachment -> attachment.url }
    }

    private data class AssignmentColumns(
        val title: Int,
        val status: Int,
        val open: Int?,
        val due: Int?,
    )

    private fun assignmentColumns(cells: List<String>): AssignmentColumns? {
        if (cells.size < 3) return null
        val lower = cells.map { it.lowercase(Locale.ROOT) }

        fun find(vararg terms: String): Int? {
            val exact = lower.indexOfFirst { cell -> terms.any { term -> cell == term } }
            if (exact >= 0) return exact
            return lower.indexOfFirst { cell ->
                cell.length <= 40 && terms.any { term -> cell.contains(term) }
            }.takeIf { it >= 0 }
        }

        val title = find("assignment title", "title")
        val status = find("status")
        val open = find("open date")
        val due = find("due date")
        if (title == null || status == null) return null
        if (setOfNotNull(title, status, open, due).size != listOfNotNull(title, status, open, due).size) {
            return null
        }
        return AssignmentColumns(title = title, status = status, open = open, due = due)
    }

    private fun cellsOf(row: Element): List<String> =
        row.children()
            .filter { child -> child.tagName() == "td" || child.tagName() == "th" }
            .map { child -> normalize(child.text()) }

    private fun parseDocument(html: String, baseUrl: String): Document =
        if (baseUrl.isBlank()) Jsoup.parse(html) else Jsoup.parse(html, baseUrl)

    private fun courseCodeFor(title: String): String? =
        title.substringAfterLast('.', "").trim().takeIf { candidate ->
            candidate.length >= 4 &&
                courseCodePattern.matches(candidate) &&
                candidate.any(Char::isLetter) &&
                candidate.any(Char::isDigit)
        }

    /** Only HTTPS URLs are kept; portal content is never fetched over cleartext. */
    private fun isHttpsUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true)

    private fun relativeContentPath(url: String): String {
        val httpUrl = url.toHttpUrlOrNull() ?: return ""
        val encodedPath = httpUrl.encodedPath
        val prefix = "/access/content/group/"
        val marker = encodedPath.indexOf(prefix)
        if (marker < 0) return ""
        val rest = encodedPath.substring(marker + prefix.length)
        val slash = rest.indexOf('/')
        val relativeEncoded = if (slash >= 0) rest.substring(slash + 1) else ""
        return decode(relativeEncoded).trim('/')
    }

    private fun decode(raw: String): String =
        runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)

    private fun cleanMeta(raw: String): String? =
        normalize(raw).removeSurrounding("(", ")").trim().takeIf { it.isNotBlank() }

    private val SCRIPT_TITLE = Regex("""pageTitle\s*:\s*"([^"]+)"""")
    private val SCRIPT_LINK = Regex("""pageLink\s*:\s*"([^"]+)"""")
    private val REMOVE_ATTACHMENT_CALL =
        Regex("""removeAttachment['"]\s*,\s*['"]([^'"]+)['"]""")

    private fun normalize(raw: String): String =
        raw.replace('\u00A0', ' ')
            .replace(whitespace, " ")
            .trim()

    private fun normalizeBlock(element: Element): String {
        val text = element.text().replace('\u00A0', ' ')
        return text.split('\n')
            .map { line -> normalize(line) }
            .filter { line -> line.isNotBlank() }
            .joinToString("\n")
    }
}
