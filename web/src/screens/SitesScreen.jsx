import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowUpIcon,
  CalendarIcon,
  CheckCircleIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  CloseIcon,
  FolderIcon,
  ListIcon,
  PaperclipIcon,
  TrashIcon,
  UploadIcon,
  WarningIcon,
} from '../components/Icons'
import {
  Dialog,
  EmptyState,
  FileBadge,
  InlineNote,
  ModeSwitch,
  Sheet,
  Skeleton,
  StatusChip,
  cx,
} from '../components/ui'
import { cachePaths, downloadFileUrl, readCachedResponse } from '../lib/api'
import { extractCourseCode, orderSiteTerms, siteTermLabels } from '../lib/format'

const MAX_ATTACHMENTS = 5
const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

function formatBytes(bytes) {
  if (bytes == null) return ''
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

/* ------------------------------------------------------------------ */
/* Resource / attachment preview sheet                                 */
/* ------------------------------------------------------------------ */

function FilePreviewSheet({ file, onClose, addToast, downloadFileUrl }) {
  const open = Boolean(file)

  const download = () => {
    if (!file) return
    const url = downloadFileUrl(file.url)
    // Trigger a browser download by navigating to the proxied URL
    const link = document.createElement('a')
    link.href = url
    link.download = file.name
    document.body.appendChild(link)
    link.click()
    link.remove()
    addToast(`Downloaded ${file.name}`, 'accent')
  }

  return (
    <Sheet open={open} onClose={onClose} title={null}>
      {file ? (
        <div>
          <div className="flex items-start gap-3 pr-8">
            <FileBadge name={file.name} size={44} />
            <div className="min-w-0 flex-1">
              <h2 className="break-words font-display text-[18px] font-bold leading-snug text-ink">
                {file.name}
              </h2>
              <p className="mt-1 text-[12px] text-ink-variant">{file.meta || ''}</p>
            </div>
          </div>

          {file.note ? (
            <p className="mt-3 text-[12.5px] leading-relaxed text-ink-variant">{file.note}</p>
          ) : null}

          <div className="mt-4">
            <InlineNote tone="info">
              Download the file through your browser. The file is proxied through the server so it
              works with your AUMS session cookies.
            </InlineNote>
          </div>

          <div className="mt-5 flex flex-col-reverse gap-2.5 sm:flex-row sm:justify-end">
            <button type="button" onClick={onClose} className="btn-outline sm:min-w-[110px]">
              Close
            </button>
            <button type="button" onClick={download} className="btn-primary sm:min-w-[150px]">
              <UploadIcon size={17} className="rotate-180" />
              Download
            </button>
          </div>
        </div>
      ) : null}
    </Sheet>
  )
}

/* ------------------------------------------------------------------ */
/* Sites list                                                         */
/* ------------------------------------------------------------------ */

function PaneHeader({ eyebrow, title, subtitle }) {
  return (
    <header>
      <p className="eyebrow text-accent">{eyebrow}</p>
      <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.1] tracking-[-0.035em] text-ink sm:text-[34px]">
        {title}
      </h1>
      {subtitle ? <p className="mt-1.5 text-[13px] leading-relaxed text-ink-variant">{subtitle}</p> : null}
    </header>
  )
}

function SitesListView({
  terms,
  selectedTerm,
  setSelectedTerm,
  onOpenSite,
  termLabels,
}) {
  const ordered = useMemo(() => orderSiteTerms(terms), [terms])
  const term = ordered.find((t) => t.title === selectedTerm) || ordered[0] || null
  const labelFor = (title) => termLabels?.[title] || title

  return (
    <div className="mx-auto w-full max-w-[860px]">
      <PaneHeader
        eyebrow="COURSE SITES"
        title="Sites"
        subtitle="Resources and assignments from your AUMS courses."
      />

      <div className="mt-6">
        <p className="eyebrow mb-2 text-ink-variant">SEMESTER</p>
        <div className="no-scrollbar -mx-1 flex gap-2 overflow-x-auto px-1 pb-1" role="tablist" aria-label="Select site semester">
          {ordered.map((t) => {
            const selected = t.title === (term?.title || '')
            return (
              <button
                key={t.title}
                type="button"
                role="tab"
                aria-selected={selected}
                onClick={() => setSelectedTerm(t.title)}
                className={cx(
                  'inline-flex min-h-[40px] shrink-0 items-center whitespace-nowrap rounded-full border px-4 text-[13px] font-bold transition',
                  selected
                    ? 'border-accent bg-accent text-accent-deep'
                    : 'border-line bg-panel text-ink-variant hover:border-accent/40 hover:text-ink',
                )}
              >
                {labelFor(t.title)}
              </button>
            )
          })}
        </div>
      </div>

      {term ? (
        <>
          <div className="mt-6 flex items-end justify-between gap-3 border-b border-line-subtle pb-2.5">
            <h2 className="min-w-0 text-[15px] font-bold text-ink">{labelFor(term.title)}</h2>
            <span className="shrink-0 text-[11.5px] text-ink-variant">
              {term.sites.length === 1 ? '1 site' : `${term.sites.length} sites`}
            </span>
          </div>

          {term.sites.length === 0 ? (
            <div className="card mt-4">
              <EmptyState
                icon={FolderIcon}
                title="No sites this semester"
                body="Choose another semester above to see its course sites."
              />
            </div>
          ) : (
            <div className="mt-3 grid gap-2.5 md:grid-cols-2">
              {term.sites.map((site) => (
                <button
                  key={site.id}
                  type="button"
                  onClick={() => onOpenSite(site)}
                  className="card-interactive flex min-h-[62px] w-full items-center gap-3 px-4 py-3.5 text-left"
                >
                  <span className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-[14px] border border-line-subtle bg-surface text-accent">
                    <FolderIcon size={19} />
                  </span>
                  <span
                    className="min-w-0 flex-1 truncate font-display text-[15px] font-bold leading-snug tracking-[-0.01em] text-ink"
                    title={site.title}
                  >
                    {extractCourseCode(site)}
                  </span>
                  <ChevronRightIcon size={19} className="shrink-0 text-ink-variant" />
                </button>
              ))}
            </div>
          )}
        </>
      ) : (
        <div className="card mt-6">
          <EmptyState
            icon={FolderIcon}
            title="No course sites yet"
            body="Sign in and sync to see your AUMS course sites."
          />
        </div>
      )}
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Site detail: resources & assignments                               */
/* ------------------------------------------------------------------ */

function ResourceRow({ entry, onOpen }) {
  return (
    <button
      type="button"
      onClick={onOpen}
      className="card-interactive flex w-full items-center gap-3 px-3.5 py-3 text-left"
    >
      <span className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl border border-line-subtle bg-surface">
        {entry.isFolder ? (
          <FolderIcon size={20} className="text-accent" />
        ) : (
          <FileBadge name={entry.name} size={28} />
        )}
      </span>
      <span className="min-w-0 flex-1">
        <span className="block break-words text-[14.5px] font-bold leading-snug text-ink">
          {entry.name}
        </span>
        <span className="mt-0.5 block text-[11.5px] text-ink-variant">
          {entry.isFolder
            ? 'Folder'
            : entry.meta
              ? `Tap to open · ${entry.meta}`
              : 'Tap to open'}
        </span>
      </span>
      <ChevronRightIcon size={19} className="shrink-0 text-ink-variant" />
    </button>
  )
}

function ResourcesPane({ site, entries, resourcePath, setResourcePath, onOpenResource }) {
  const segments = resourcePath ? resourcePath.split('/') : []

  const goUp = () => {
    setResourcePath(segments.slice(0, -1).join('/'))
  }

  const currentEntries = entries.filter((e) => {
    if (resourcePath === '') return !e.relativePath.includes('/')
    return e.relativePath.startsWith(resourcePath + '/') && e.relativePath.split('/').length === segments.length + 1
  })

  return (
    <div className="space-y-3">
      <div className="flex items-end justify-between gap-3 pt-1">
        <div className="min-w-0">
          <p className="eyebrow text-ink-variant">RESOURCES</p>
          <h2 className="mt-1 break-words text-[15px] font-bold leading-snug text-ink">
            {segments.length === 0 ? 'All files' : `Resources / ${segments.join(' / ')}`}
          </h2>
        </div>
        {segments.length > 0 ? (
          <button
            type="button"
            onClick={goUp}
            className="inline-flex min-h-[38px] shrink-0 items-center gap-1.5 rounded-full border border-line bg-panel px-3 text-[12px] font-bold text-ink transition hover:border-accent/45"
          >
            <ArrowUpIcon size={14} className="rotate-[-90deg]" />
            Up
          </button>
        ) : null}
      </div>

      {currentEntries.length === 0 ? (
        <div className="rounded-[24px] border border-line bg-panel">
          <EmptyState
            icon={FolderIcon}
            title="Nothing here yet"
            body={
              resourcePath
                ? 'This folder is empty.'
                : 'No resource files have been shared on this site.'
            }
          />
        </div>
      ) : (
        <div className="space-y-2.5">
          {currentEntries.map((entry) => (
            <ResourceRow
              key={`${entry.name}-${entry.isFolder ? 'folder' : 'file'}`}
              entry={entry}
              onOpen={() => {
                if (entry.isFolder) {
                  setResourcePath(resourcePath ? `${resourcePath}/${entry.name}` : entry.name)
                } else {
                  onOpenResource(entry)
                }
              }}
            />
          ))}
        </div>
      )}
    </div>
  )
}

const FILTERS = [
  { id: 'all', label: 'All' },
  { id: 'submitted', label: 'Submitted' },
  { id: 'draft', label: 'Draft' },
  { id: 'none', label: 'Not Submitted' },
]

function filterAssignments(list, filter) {
  if (filter === 'all') return list
  return list.filter((item) => {
    if (filter === 'submitted') return item.status?.toLowerCase().startsWith('submitted')
    if (filter === 'draft') return item.status?.toLowerCase().includes('draft')
    return !item.status?.toLowerCase().startsWith('submitted') && !item.status?.toLowerCase().includes('draft')
  })
}

function AssignmentsPane({ assignments, filter, setFilter, onOpenAssignment }) {
  const visible = filterAssignments(assignments, filter)

  return (
    <div className="space-y-3">
      <div className="pt-1">
        <p className="eyebrow text-ink-variant">ASSIGNMENTS</p>
        <h2 className="mt-1 text-[15px] font-bold text-ink">All assignments</h2>
      </div>

      <div className="no-scrollbar -mx-1 flex gap-2 overflow-x-auto px-1 pb-1" role="group" aria-label="Filter assignments">
        {FILTERS.map((f) => {
          const active = filter === f.id
          return (
            <button
              key={f.id}
              type="button"
              aria-pressed={active}
              onClick={() => setFilter(f.id)}
              className={cx(
                'inline-flex min-h-[36px] shrink-0 items-center whitespace-nowrap rounded-full border px-3.5 text-[12px] font-bold transition',
                active
                  ? 'border-accent bg-accent text-accent-deep'
                  : 'border-line bg-panel text-ink-variant hover:border-accent/40 hover:text-ink',
              )}
            >
              {f.label}
            </button>
          )
        })}
      </div>

      {assignments.length === 0 ? (
        <div className="rounded-[24px] border border-line bg-panel">
          <EmptyState
            icon={ListIcon}
            title="No assignments yet"
            body="Assignments posted on this site will appear here."
          />
        </div>
      ) : visible.length === 0 ? (
        <div className="rounded-[24px] border border-line bg-panel">
          <EmptyState
            icon={ListIcon}
            title="Nothing in this filter"
            body="Try another status above to see every assignment on this site."
          />
        </div>
      ) : (
        <div className="space-y-2.5">
          {visible.map((assignment) => (
            <button
              key={assignment.detailUrl || assignment.title}
              type="button"
              onClick={() => onOpenAssignment(assignment.detailUrl)}
              className="card-interactive flex w-full items-center gap-3 px-4 py-3.5 text-left"
            >
              <span className="min-w-0 flex-1">
                <span className="block text-[14.5px] font-bold leading-snug text-ink">
                  {assignment.title}
                </span>
                <span className="mt-2 flex flex-wrap items-center gap-2">
                  <StatusChip status={assignment.status} />
                </span>
                {assignment.dueDate ? (
                  <span className="mt-2 flex items-center gap-1.5 text-[11.5px] text-ink-variant">
                    <CalendarIcon size={14} className="shrink-0" />
                    <span className="min-w-0 break-words">Due {assignment.dueDate}</span>
                  </span>
                ) : null}
              </span>
              <ChevronRightIcon size={19} className="shrink-0 text-ink-variant" />
            </button>
          ))}
        </div>
      )}
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Assignment detail                                                  */
/* ------------------------------------------------------------------ */

function SectionCard({ title, children }) {
  return (
    <section className="rounded-[24px] border border-line bg-panel p-4">
      <h3 className="eyebrow text-ink-variant">{title}</h3>
      <div className="mt-2">{children}</div>
    </section>
  )
}

function AssignmentSummaryCard({ detail }) {
  const rows = []
  if (detail.dueDate) rows.push(['Due', detail.dueDate])
  if (detail.submittedDate) rows.push(['Submitted', detail.submittedDate])
  if (detail.submittedBy) rows.push(['Student', detail.submittedBy])
  if (detail.resubmissionsAllowed != null) rows.push(['Resubmissions allowed', detail.resubmissionsAllowed])
  if (detail.acceptResubmissionUntil) rows.push(['Accept resubmission until', detail.acceptResubmissionUntil])
  if (detail.gradeScale) rows.push(['Grade scale', detail.gradeScale])
  if (rows.length === 0) return null

  return (
    <section className="rounded-[24px] border border-line bg-panel px-4 py-1">
      {rows.map(([label, value], index) => (
        <div
          key={label}
          className={cx(
            'flex items-center justify-between gap-3 py-3',
            index > 0 && 'border-t border-line-subtle',
          )}
        >
          <span className="w-[42%] shrink-0 text-[12.5px] leading-snug text-ink-variant">
            {label}
          </span>
          <span className="min-w-0 flex-1 break-words text-right text-[13px] leading-snug text-ink">
            {value}
          </span>
        </div>
      ))}
    </section>
  )
}

function AttachmentRows({ attachments, onOpen, canRemove = false, onRemove, emptyMessage = null }) {
  if (attachments.length === 0 && emptyMessage) {
    return <p className="text-[12.5px] leading-relaxed text-ink-variant">{emptyMessage}</p>
  }
  return (
    <div>
      {attachments.map((file, index) => (
        <div
          key={`${file.name}-${index}`}
          className={cx('flex items-center gap-2.5 py-2', index > 0 && 'border-t border-line-subtle')}
        >
          <button
            type="button"
            onClick={() => onOpen(file)}
            className="flex min-w-0 flex-1 items-center gap-2.5 rounded-2xl text-left"
          >
            <FileBadge name={file.name} size={28} />
            <span className="min-w-0 flex-1">
              <span className="block break-words text-[13.5px] leading-snug text-ink">
                {file.name}
              </span>
              {file.meta ? (
                <span className="mt-0.5 block text-[11px] text-ink-variant">{file.meta}</span>
              ) : null}
            </span>
            <span className="shrink-0 text-[11.5px] font-bold text-accent">Open</span>
          </button>
          {canRemove ? (
            <button
              type="button"
              onClick={() => onRemove(index)}
              aria-label={`Remove ${file.name}`}
              className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-ink-variant transition hover:bg-danger/10 hover:text-danger"
            >
              <TrashIcon size={17} />
            </button>
          ) : null}
        </div>
      ))}
    </div>
  )
}

function AssignmentDetailView({
  detailUrl,
  detail,
  submissions,
  onSaveSubmission,
  addToast,
  onBack,
  onOpenResource,
  downloadFileUrl,
}) {
  const [text, setText] = useState(detail?.submissionText || '')
  const [existingFiles, setExistingFiles] = useState(detail?.submissionAttachments || [])
  const [removedIndexes, setRemovedIndexes] = useState([])
  const [pendingFiles, setPendingFiles] = useState([])
  const [armed, setArmed] = useState(false)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState(null)
  const [error, setError] = useState(null)
  const [showConfirm, setShowConfirm] = useState(false)
  const fileInputRef = useRef(null)
  const pendingCounter = useRef(0)

  if (!detail) {
    return (
      <div className="mx-auto w-full max-w-[860px]">
        <BackButton onClick={onBack} label="Back to assignments" />
        <div className="card mt-5">
          <EmptyState
            icon={ListIcon}
            title="Couldn't load this assignment"
            body="This assignment is no longer available."
          />
        </div>
      </div>
    )
  }

  const visibleSubmitted = existingFiles.filter((_, index) => !removedIndexes.includes(index))
  const totalAttachments = Math.min(MAX_ATTACHMENTS, visibleSubmitted.length + pendingFiles.length)
  const canAddMore = visibleSubmitted.length + pendingFiles.length < MAX_ATTACHMENTS && !busy
  const canRemove = detail.canSubmit && !busy
  const allowText = detail.allowTextSubmission !== false

  const breakArm = () => {
    if (armed) {
      setArmed(false)
      setNotice(null)
    }
    if (error) setError(null)
  }

  const saveDraft = async () => {
    setBusy(true)
    setError(null)
    setNotice(null)
    await wait(450)
    const files = [
      ...visibleSubmitted.map((f) => ({ name: f.name, mimeType: f.meta || 'application/octet-stream', bytes: '' })),
      ...pendingFiles.map((f) => ({ name: f.name, mimeType: f.meta || 'application/octet-stream', bytes: '' })),
    ]
    onSaveSubmission(detailUrl, {
      kind: 'draft',
      text: allowText ? text : '',
      files,
      submittedAt: null,
    })
    setExistingFiles(files)
    setRemovedIndexes([])
    setPendingFiles([])
    setArmed(true)
    setNotice({
      title: 'Draft saved',
      body: 'Review your work, then tap Final Submit to confirm.',
    })
    setBusy(false)
  }

  const handlePrimary = async () => {
    if (busy) return
    if (armed) {
      const hasText = allowText && text.trim().length > 0
      const hasFiles = visibleSubmitted.length + pendingFiles.length > 0
      if (!hasText && !hasFiles) {
        setError('Add some text or attach a file before submitting.')
        return
      }
      setShowConfirm(true)
      return
    }
    if (detail.isSubmitted) {
      if (allowText && text.trim().length === 0 && visibleSubmitted.length + pendingFiles.length === 0) {
        setError('Add some text or attach a file before submitting.')
        return
      }
      setArmed(true)
      setNotice({
        title: 'Ready to resubmit',
        body: 'Review your changes, then tap Final Submit to confirm.',
      })
      return
    }
    await saveDraft()
  }

  const confirmSubmit = async () => {
    if (busy) return
    setShowConfirm(false)
    setBusy(true)
    setError(null)
    await wait(520)
    const files = [
      ...visibleSubmitted.map((f) => ({ name: f.name, mimeType: f.meta || 'application/octet-stream', bytes: '' })),
      ...pendingFiles.map((f) => ({ name: f.name, mimeType: f.meta || 'application/octet-stream', bytes: '' })),
    ]
    onSaveSubmission(detailUrl, {
      kind: 'submitted',
      text: allowText ? text : '',
      files,
      submittedAt: Date.now(),
    })
    setExistingFiles(files)
    setRemovedIndexes([])
    setPendingFiles([])
    setArmed(false)
    setNotice({ title: 'Submitted', body: 'Your final submission has been recorded.' })
    addToast('Assignment submitted.')
    setBusy(false)
  }

  const handleFilesPicked = (event) => {
    const picked = Array.from(event.target.files || [])
    event.target.value = ''
    if (picked.length === 0) return
    const remaining = MAX_ATTACHMENTS - (visibleSubmitted.length + pendingFiles.length)
    if (remaining <= 0) {
      addToast('Up to 5 files can be attached.', 'warning')
      return
    }
    const accepted = picked.slice(0, remaining).map((file) => {
      pendingCounter.current += 1
      return {
        id: `pending-${Date.now()}-${pendingCounter.current}`,
        name: file.name,
        meta: formatBytes(file.size),
      }
    })
    if (picked.length > remaining) {
      addToast(`Only ${remaining} more ${remaining === 1 ? 'file fits' : 'files fit'} with this submission.`, 'warning')
    }
    setPendingFiles((prev) => [...prev, ...accepted])
    breakArm()
  }

  const removeExisting = (index) => {
    const realIndex = visibleSubmitted[index] != null
      ? existingFiles.indexOf(visibleSubmitted[index])
      : index
    setRemovedIndexes((prev) => (prev.includes(realIndex) ? prev : [...prev, realIndex]))
    breakArm()
  }

  const removePending = (pendingId) => {
    setPendingFiles((prev) => prev.filter((f) => f.id !== pendingId))
    breakArm()
  }

  const formReady = detail.canSubmit
  const submitted = detail.status?.toLowerCase().startsWith('submitted')

  return (
    <div className="mx-auto w-full max-w-[860px]">
      <BackButton onClick={onBack} label="Back to assignments" disabled={busy} />

      <header className="mt-4">
        <p className="eyebrow text-accent">SITE · ASSIGNMENT</p>
        <h1 className="mt-1 break-words font-display text-[24px] font-bold leading-[1.16] tracking-[-0.025em] text-ink sm:text-[28px]">
          {detail.title}
        </h1>
        {detail.status ? (
          <div className="mt-2.5">
            <StatusChip status={detail.status} />
          </div>
        ) : null}
      </header>

      <div className="mt-5 space-y-3.5">
        <AssignmentSummaryCard detail={detail} />

        {detail.instructions ? (
          <SectionCard title="INSTRUCTIONS">
            <p className="whitespace-pre-line text-[13.5px] leading-relaxed text-ink">
              {detail.instructions}
            </p>
          </SectionCard>
        ) : null}

        {detail.additionalResources.length > 0 ? (
          <SectionCard title="ADDITIONAL RESOURCES">
            <AttachmentRows
              attachments={detail.additionalResources}
              onOpen={(file) => onOpenResource(file)}
            />
          </SectionCard>
        ) : null}

        {existingFiles.length > 0 ? (
          <SectionCard title="SUBMITTED FILES">
            <AttachmentRows
              attachments={visibleSubmitted}
              onOpen={(file) => onOpenResource(file)}
              canRemove={canRemove}
              onRemove={removeExisting}
              emptyMessage="No attachments yet. Choose a replacement file below, then tap Submit to save your draft."
            />
          </SectionCard>
        ) : null}

        {removedIndexes.length > 0 ? (
          <InlineNote tone="warning" icon={WarningIcon}>
            Removed files are hidden for now. Attach a replacement file, then tap Submit to save your
            draft.
          </InlineNote>
        ) : null}

        {allowText ? (
          <SectionCard title="SUBMISSION TEXT">
            <label htmlFor="submission-text" className="sr-only">
              Write your submission
            </label>
            <textarea
              id="submission-text"
              value={text}
              disabled={busy || !formReady}
              onChange={(event) => {
                setText(event.target.value)
                breakArm()
              }}
              rows={5}
              placeholder="Write your submission"
              className="field-textarea min-h-[132px]"
            />
          </SectionCard>
        ) : null}

        {formReady ? (
          <SectionCard title={`ATTACHMENTS (${totalAttachments}/${MAX_ATTACHMENTS})`}>
            <div className="space-y-2.5">
              {pendingFiles.length === 0 ? (
                <p className="text-[12.5px] leading-relaxed text-ink-variant">
                  Choose files to upload with your draft. Tap a chosen file to preview it before
                  submitting.
                </p>
              ) : null}

              {pendingFiles.map((file) => (
                <div
                  key={file.id}
                  className="flex items-center gap-2.5 rounded-2xl border border-line-subtle bg-surface py-1.5 pl-2.5 pr-1"
                >
                  <button
                    type="button"
                    onClick={() =>
                      onOpenResource({
                        name: file.name,
                        meta: file.meta,
                        url: '',
                      })
                    }
                    className="flex min-w-0 flex-1 items-center gap-2.5 text-left"
                  >
                    <FileBadge name={file.name} size={28} />
                    <span className="min-w-0 flex-1">
                      <span className="block break-words text-[13px] leading-snug text-ink">
                        {file.name}
                      </span>
                      <span className="block text-[11px] text-ink-variant">
                        Tap to preview · uploads with your draft
                      </span>
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={() => removePending(file.id)}
                    disabled={busy}
                    aria-label={`Remove ${file.name}`}
                    className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-ink-variant transition hover:bg-white/5 hover:text-ink"
                  >
                    <CloseIcon size={17} />
                  </button>
                </div>
              ))}

              <input
                ref={fileInputRef}
                type="file"
                multiple
                className="hidden"
                onChange={handleFilesPicked}
                tabIndex={-1}
              />
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                disabled={!canAddMore}
                className="btn-outline"
              >
                <PaperclipIcon size={16} />
                {visibleSubmitted.length + pendingFiles.length >= MAX_ATTACHMENTS
                  ? `Up to ${MAX_ATTACHMENTS} files`
                  : 'Choose file'}
              </button>
            </div>
          </SectionCard>
        ) : null}

        {notice && armed ? (
          <div className="rounded-[24px] border border-accent/35 bg-accent/10 p-4" role="status">
            <div className="flex items-start gap-2.5">
              <CheckCircleIcon size={18} className="mt-0.5 shrink-0 text-accent" />
              <div className="min-w-0">
                <p className="text-[14px] font-bold text-accent">{notice.title}</p>
                <p className="mt-0.5 text-[12.5px] leading-relaxed text-ink-variant">
                  {notice.body}
                </p>
              </div>
            </div>
          </div>
        ) : null}

        {notice && !armed && !formReady ? (
          <div className="rounded-[24px] border border-accent/35 bg-accent/10 p-4" role="status">
            <div className="flex items-start gap-2.5">
              <CheckCircleIcon size={18} className="mt-0.5 shrink-0 text-accent" />
              <div className="min-w-0">
                <p className="text-[14px] font-bold text-accent">{notice.title}</p>
                <p className="mt-0.5 text-[12.5px] leading-relaxed text-ink-variant">
                  {notice.body}
                </p>
              </div>
            </div>
          </div>
        ) : null}

        {error ? (
          <InlineNote tone="error" icon={WarningIcon}>
            {error}
          </InlineNote>
        ) : null}

        {formReady ? (
          <div className="space-y-2.5">
            {armed ? (
              <InlineNote tone="accent">
                Editing text or changing files starts a new draft step.
              </InlineNote>
            ) : null}
            <button
              type="button"
              onClick={handlePrimary}
              disabled={busy}
              className="btn-primary w-full"
            >
              {busy ? (
                <>
                  <span className="inline-block h-[18px] w-[18px] animate-spin-slow rounded-full border-2 border-current border-r-transparent" />
                  {armed ? 'Submitting…' : 'Saving draft…'}
                </>
              ) : armed ? (
                'Final Submit'
              ) : submitted ? (
                'Submit'
              ) : (
                'Submit'
              )}
            </button>
            <p className="text-center text-[11.5px] leading-relaxed text-muted">
              First tap saves your draft. You&apos;ll review it and confirm before final submission.
            </p>
          </div>
        ) : (
          <section className="rounded-[24px] border border-line bg-panel p-4">
            <h3 className="text-[14.5px] font-bold text-ink">
              {submitted ? 'Submission recorded' : 'Submission unavailable'}
            </h3>
            <p className="mt-1 text-[12.5px] leading-relaxed text-ink-variant">
              {submitted
                ? 'This assignment has been submitted and resubmissions are not allowed for it.'
                : 'Submissions are not open for this assignment right now.'}
            </p>
          </section>
        )}

        <Dialog
          open={showConfirm}
          onClose={() => !busy && setShowConfirm(false)}
          title="Confirm final submission?"
          locked={busy}
          footer={
            <>
              <button
                type="button"
                onClick={() => setShowConfirm(false)}
                disabled={busy}
                className="btn-outline sm:min-w-[110px]"
              >
                Cancel
              </button>
              <button type="button" onClick={confirmSubmit} disabled={busy} className="btn-primary sm:min-w-[160px]">
                {busy ? 'Submitting…' : 'Confirm Submit'}
              </button>
            </>
          }
        >
          <p>
            This is the final submission for &ldquo;{detail.title}&rdquo;. It will be saved to your local
            submission record.
          </p>
        </Dialog>
      </div>
    </div>
  )
}

function BackButton({ onClick, label, disabled = false }) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      aria-label={label}
      className="icon-btn h-10 w-10 shrink-0 disabled:opacity-40"
    >
      <ChevronLeftIcon size={19} />
    </button>
  )
}

/* ------------------------------------------------------------------ */
/* Screen root                                                        */
/* ------------------------------------------------------------------ */

export default function SitesScreen({
  fetchSitesTerms,
  fetchSiteTools,
  fetchResourceDirectory,
  fetchAssignments,
  fetchAssignmentDetail,
  onSaveSubmission,
  submissions,
  intent,
  addToast,
  downloadFileUrl,
  profile,
  username,
  semesterLabel,
}) {
  const [selectedTerm, setSelectedTerm] = useState('')
  const [siteId, setSiteId] = useState(null)
  const [assignmentId, setAssignmentId] = useState(null)
  const [resourcePath, setResourcePath] = useState('')
  const [previewFile, setPreviewFile] = useState(null)
  const [siteMode, setSiteMode] = useState('resources')

  const initialTermsCache = useMemo(() => readCachedResponse(cachePaths.sitesTerms()), [])
  const initialTerms = useMemo(() => orderSiteTerms(initialTermsCache?.data?.terms || []), [initialTermsCache])

  const [terms, setTerms] = useState(initialTerms)
  const [sitesLoading, setSitesLoading] = useState(initialTerms.length === 0)
  const [siteTermsError, setSitesTermsError] = useState(null)
  const [staleWarning, setStaleWarning] = useState(null)

  const [siteData, setSiteData] = useState(null) // { site, tools, resources, assignments }
  const [assignmentDetail, setAssignmentDetail] = useState(null)
  const [siteLoading, setSiteLoading] = useState(false)
  const [assignmentLoading, setAssignmentLoading] = useState(false)

  const loadTerms = useCallback(async (force = false) => {
    const cached = readCachedResponse(cachePaths.sitesTerms())
    if (cached?.data?.terms?.length && !force) {
      setTerms(cached.data.terms)
      setSelectedTerm((prev) => (prev && cached.data.terms.some((t) => t.title === prev) ? prev : orderSiteTerms(cached.data.terms)[0]?.title || ''))
      setSitesLoading(false)
      setSitesTermsError(null)
    } else if (!cached?.data?.terms?.length) {
      setSitesLoading(true)
    }
    setStaleWarning(null)
    try {
      const res = await fetchSitesTerms(force ? { force: true } : {})
      if (res.ok && res.data?.terms) {
        setTerms(res.data.terms)
        setSitesTermsError(null)
        setStaleWarning(null)
        setSelectedTerm((prev) => (prev && res.data.terms.some((t) => t.title === prev) ? prev : orderSiteTerms(res.data.terms)[0]?.title || ''))
      }
    } catch (err) {
      if (cached?.data?.terms?.length) {
        setStaleWarning("Couldn't refresh — showing last saved data")
      } else {
        setSitesTermsError(err.message || 'Failed to load sites')
      }
    } finally {
      setSitesLoading(false)
    }
  }, [fetchSitesTerms])

  /* Load terms on mount */
  useEffect(() => {
    loadTerms(false)
  }, [loadTerms])

  /* Home feed intent: jump to assignment or sites list */
  useEffect(() => {
    if (!intent) return
    if (intent.assignmentId) {
      // Find the site that contains this assignment - we need to load sites first
      // For now, set the intent and let the user navigate
      setAssignmentId(intent.assignmentId)
    }
    if (intent.view === 'list') {
      setSiteId(null)
      setAssignmentId(null)
    }
  }, [intent?.nonce])

  /* Open a site: load its tools and data */
  const openSite = useCallback(async (site) => {
    setSiteId(site.id)
    setAssignmentId(null)
    setResourcePath('')
    setSiteMode('resources')
    setSiteData(null)
    setSiteLoading(true)
    try {
      // Fetch tools
      const toolsRes = await fetchSiteTools(site.id)
      let tools = null
      if (toolsRes.ok && toolsRes.data) {
        tools = toolsRes.data
      }

      // Fetch resources and assignments in parallel.
      const [resSettled, aSettled] = await Promise.allSettled([
        tools?.resourcesUrl ? fetchResourceDirectory(tools.resourcesUrl, '') : Promise.resolve(null),
        tools?.assignmentsUrl ? fetchAssignments(tools.assignmentsUrl) : Promise.resolve(null),
      ])
      const resources =
        resSettled.status === 'fulfilled' && resSettled.value?.ok && resSettled.value.data
          ? (resSettled.value.data.entries || [])
          : []
      const assignments =
        aSettled.status === 'fulfilled' && aSettled.value?.ok && aSettled.value.data
          ? (aSettled.value.data.assignments || [])
          : []

      setSiteData({ site, tools, resources, assignments })
    } catch (err) {
      addToast(err.message || 'Failed to load site', 'danger')
    } finally {
      setSiteLoading(false)
    }
  }, [fetchSiteTools, fetchResourceDirectory, fetchAssignments, addToast])

  const goBackToList = () => {
    setAssignmentId(null)
    setSiteId(null)
  }

  const openResource = (file) => setPreviewFile(file)

  const openAssignment = (detailUrl) => {
    setAssignmentId(detailUrl)
    setResourcePath('')
    setAssignmentDetail(null)
    setAssignmentLoading(true)
    fetchAssignmentDetail(detailUrl).then((res) => {
      setAssignmentLoading(false)
      if (res.ok && res.data) {
        setAssignmentDetail(res.data)
      }
    }).catch((err) => {
      setAssignmentLoading(false)
      addToast(err.message || 'Failed to load assignment', 'danger')
    })
  }

  const closeAssignment = () => {
    setAssignmentId(null)
    setAssignmentDetail(null)
    if (siteData?.site) setResourcePath('')
  }

  const termLabels = useMemo(
    () => siteTermLabels(terms, {
      currentSemesterLabel: semesterLabel,
      rollNumber: profile?.rollNumber || username,
      programBranch: profile?.programBranch,
    }),
    [terms, semesterLabel, profile?.rollNumber, profile?.programBranch, username]
  )
  const site = siteData?.site || null
  const resources = siteData?.resources || []
  const siteAssignments = siteData?.assignments || []

  return (
    <>
      {sitesLoading ? (
        <div className="mx-auto w-full max-w-[1000px] space-y-4">
          <Skeleton className="h-9 w-48" />
          <Skeleton className="h-10 w-72 rounded-full" />
          <Skeleton className="h-[92px] rounded-[24px]" />
          <Skeleton className="h-[92px] rounded-[24px]" />
        </div>
      ) : siteTermsError ? (
        <div className="mx-auto w-full max-w-[1000px] py-10">
          <div className="card">
            <EmptyState
              icon={WarningIcon}
              title="Unable to load sites"
              body={siteTermsError}
              action={<button type="button" className="btn-primary" onClick={() => loadTerms(true)}>Retry</button>}
            />
          </div>
        </div>
      ) : assignmentId ? (
        <AssignmentDetailView
          key={assignmentId}
          detailUrl={assignmentId}
          detail={assignmentDetail}
          submissions={submissions}
          onSaveSubmission={onSaveSubmission}
          addToast={addToast}
          onBack={closeAssignment}
          onOpenResource={openResource}
          downloadFileUrl={downloadFileUrl}
        />
      ) : site ? (
        <div className="mx-auto w-full max-w-[880px]">
          <BackButton onClick={goBackToList} label="Back to sites" />

          <header className="mt-4">
            <p className="eyebrow text-accent">COURSE SITE</p>
            <h1 className="mt-1 break-words font-display text-[26px] font-bold leading-[1.1] tracking-[-0.03em] text-ink sm:text-[30px]">
              {site.title}
            </h1>
            <p className="mt-1.5 text-[11.5px] text-ink-variant">{termLabels[site.termTitle] || site.termTitle}</p>
          </header>

          <div className="sticky top-[58px] z-20 -mx-5 mt-5 bg-surface/95 px-5 py-2 backdrop-blur-sm sm:-mx-8 sm:px-8">
            <ModeSwitch
              ariaLabel="Site section"
              value={siteMode}
              onChange={setSiteMode}
              options={[
                { value: 'resources', label: 'Resources', icon: FolderIcon },
                { value: 'assignments', label: 'Assignments', icon: ListIcon },
              ]}
            />
          </div>

          <div className="mt-3">
            {siteLoading ? (
              <div className="card">
                <EmptyState icon={FolderIcon} title="Loading site…" body="" />
              </div>
            ) : siteData ? (
              <div className="space-y-3">
                {siteMode === 'resources' ? (
                  <>
                    <div className="pt-1">
                      <p className="eyebrow text-ink-variant">RESOURCES</p>
                      <h2 className="mt-1 text-[15px] font-bold text-ink">All files</h2>
                    </div>
                    <ResourcesPane
                      site={site}
                      entries={resources}
                      resourcePath={resourcePath}
                      setResourcePath={setResourcePath}
                      onOpenResource={openResource}
                    />
                  </>
                ) : (
                  <>
                    <div className="pt-1">
                      <p className="eyebrow text-ink-variant">ASSIGNMENTS</p>
                      <h2 className="mt-1 text-[15px] font-bold text-ink">
                        {siteAssignments.length === 1 ? '1 assignment' : `${siteAssignments.length} assignments`}
                      </h2>
                    </div>
                    {siteAssignments.length === 0 ? (
                      <div className="card">
                        <EmptyState icon={ListIcon} title="No assignments yet" body="Nothing has been posted for this course site." />
                      </div>
                    ) : (
                      <div className="space-y-2.5">
                        {siteAssignments.map((a, idx) => (
                          <button
                            key={a.detailUrl || a.title || idx}
                            type="button"
                            onClick={() => a.detailUrl && openAssignment(a.detailUrl)}
                            className="card-interactive flex w-full items-center gap-3 px-4 py-3.5 text-left"
                          >
                            <div className="min-w-0 flex-1">
                              <p className="truncate text-[14.5px] font-bold text-ink">{a.title || 'Assignment'}</p>
                              <div className="mt-1 flex flex-wrap items-center gap-2 text-[11.5px] text-ink-variant">
                                {a.dueDate ? <span>Due {a.dueDate}</span> : null}
                                {a.status ? <StatusChip status={a.status} /> : null}
                              </div>
                            </div>
                            <ChevronRightIcon size={18} className="shrink-0 text-ink-variant" />
                          </button>
                        ))}
                      </div>
                    )}
                  </>
                )}
              </div>
            ) : null}
          </div>
        </div>
      ) : (
        <>{staleWarning ? (<div className="mx-auto mb-3 flex w-full max-w-[1000px] flex-wrap items-center justify-between gap-2 rounded-2xl border border-warning/35 bg-warning/10 px-3.5 py-2 text-[12px] text-warning"><span>{staleWarning}</span><button type="button" onClick={() => loadTerms(true)} className="font-bold underline">Retry</button></div>) : null}<SitesListView
          terms={terms}
          selectedTerm={selectedTerm}
          setSelectedTerm={setSelectedTerm}
          onOpenSite={openSite}
          termLabels={termLabels}
        /></>
      )}

      <FilePreviewSheet
        file={previewFile}
        onClose={() => setPreviewFile(null)}
        addToast={addToast}
        downloadFileUrl={downloadFileUrl}
      />
    </>
  )
}
