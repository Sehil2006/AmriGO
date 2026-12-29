package dev.aums.blink.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CachedSemesterOptionEntity::class,
        CachedAttendanceReportEntity::class,
        CachedAttendanceCourseEntity::class,
        CachedMarksSemesterOptionEntity::class,
        CachedMarksReportEntity::class,
        CachedMarksCourseEntity::class,
        CachedMarksComponentEntity::class,
        CachedMarksValueEntity::class,
        CachedStudentProfileEntity::class,
        CachedStudentPhotoEntity::class,
        CachedSiteEntity::class,
        CachedSiteToolsEntity::class,
        CachedResourceDirectoryEntity::class,
        CachedResourceEntryEntity::class,
        CachedAssignmentsMetaEntity::class,
        CachedAssignmentSummaryEntity::class,
        CachedAssignmentDetailEntity::class,
        CachedAssignmentAttachmentEntity::class,
        CachedAssignmentInstructionLinkEntity::class,
        CachedGradesReportEntity::class,
        CachedGradeEntryEntity::class,
        CachedFeedSeenEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
abstract class BlinkDatabase : RoomDatabase() {

    abstract fun attendanceDao(): AttendanceDao

    abstract fun marksDao(): MarksDao

    abstract fun sitesDao(): SitesDao

    abstract fun gradesDao(): GradesDao

    abstract fun homeSeenDao(): HomeSeenDao

    companion object {
        private const val NAME = "aums_blink.db"

        /**
         * Adds the Phase 4 marks cache tables. Attendance tables are untouched,
         * so upgrading students keep their cached attendance.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_semester_options` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`label` TEXT NOT NULL, " +
                        "`order_index` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_reports` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`semester_label` TEXT NOT NULL, " +
                        "`course_count` INTEGER NOT NULL, " +
                        "`component_count` INTEGER NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_courses` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, `position`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_components` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`exam_name` TEXT NOT NULL, " +
                        "`academic_period` TEXT NOT NULL, " +
                        "`exam_type` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, `position`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_values` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`component_position` INTEGER NOT NULL, " +
                        "`course_position` INTEGER NOT NULL, " +
                        "`display` TEXT NOT NULL, " +
                        "`numeric_value` REAL, " +
                        "`status` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, " +
                        "`component_position`, `course_position`))",
                )
            }
        }

        /**
         * Adds the Phase 5 student profile cache table (name, roll number,
         * branch) parsed from the attendance page for Settings.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `student_profiles` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`roll_number` TEXT NOT NULL, " +
                        "`program_branch` TEXT NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`))",
                )
            }
        }

        /**
         * Adds the v0.2 Sites cache tables: course sites, tools, resource
         * directories, assignment lists/details, and attachments. Attendance,
         * marks, and profile tables are untouched.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sites` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`site_id` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`course_code` TEXT, " +
                        "`term_title` TEXT NOT NULL, " +
                        "`term_order` INTEGER NOT NULL, " +
                        "`site_order` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `site_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_tools` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`site_id` TEXT NOT NULL, " +
                        "`resources_url` TEXT, " +
                        "`assignments_url` TEXT, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `site_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_resource_dirs` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`site_id` TEXT NOT NULL, " +
                        "`directory_path` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `site_id`, `directory_path`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_resources` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`site_id` TEXT NOT NULL, " +
                        "`directory_path` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, " +
                        "`relative_path` TEXT NOT NULL, " +
                        "`is_folder` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `site_id`, " +
                        "`directory_path`, `position`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_assignments_meta` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`site_id` TEXT NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `site_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_assignments` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`site_id` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`open_date` TEXT NOT NULL, " +
                        "`due_date` TEXT NOT NULL, " +
                        "`detail_url` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `site_id`, `position`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_assignment_details` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`detail_url` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`due_date` TEXT, " +
                        "`submitted_date` TEXT, " +
                        "`submitted_by` TEXT, " +
                        "`resubmissions_allowed` TEXT, " +
                        "`accept_resubmission_until` TEXT, " +
                        "`grade_scale` TEXT, " +
                        "`instructions` TEXT NOT NULL, " +
                        "`submission_text` TEXT NOT NULL, " +
                        "`allow_text_submission` INTEGER NOT NULL, " +
                        "`can_submit` INTEGER NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `detail_url`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_assignment_attachments` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`detail_url` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, " +
                        "`meta` TEXT, " +
                        "PRIMARY KEY(`account_key`, `detail_url`, " +
                        "`kind`, `position`))",
                )
            }
        }

        /**
         * Adds the per-account student profile photo cache. Existing profile
         * and portal data are untouched; the photo is replaced on refresh.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `student_photos` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`photo` BLOB NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`))",
                )
            }
        }

        /**
         * Adds the per-account View Grades cache tables. Existing marks,
         * attendance, profile, photo, and Sites data are untouched.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `grades_reports` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`semester_label` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`entry_count` INTEGER NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `grades_entries` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`row_semester` TEXT NOT NULL, " +
                        "`course_code` TEXT NOT NULL, " +
                        "`course_name` TEXT NOT NULL, " +
                        "`academic_term_period` TEXT NOT NULL, " +
                        "`course_type` TEXT NOT NULL, " +
                        "`grade` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, `position`))",
                )
            }
        }

        /**
         * Adds the Home feed seen-keys table. Existing attendance, marks,
         * grades, profile, photo, and Sites data are untouched.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `home_feed_seen` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`item_key` TEXT NOT NULL, " +
                        "`seen_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `item_key`))",
                )
            }
        }

        /**
         * Adds the official CGPA/SGPA columns to cached View Grades reports.
         * Existing attendance, marks, profile, photo, Sites, and Home data are
         * untouched; older cached reports simply read null official values.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `grades_reports` ADD COLUMN `official_cgpa` REAL")
                db.execSQL("ALTER TABLE `grades_reports` ADD COLUMN `official_sgpa` REAL")
            }
        }

        /**
         * Adds the cached per-person photo token so a photo refresh only needs
         * the FileUploadServlet request instead of re-scraping the home page.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `student_photos` ADD COLUMN `person_id` TEXT")
            }
        }

        /**
         * Adds cached links found in assignment instructions (anchor label and
         * resolved URL) so "Questions here"-style links stay clickable offline.
         * Existing cached details simply have no links until their next refresh.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `site_assignment_instruction_links` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`detail_url` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`text` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `detail_url`, `position`))",
                )
            }
        }

        fun create(context: Context): BlinkDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BlinkDatabase::class.java,
                NAME,
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                )
                .build()
    }
}
