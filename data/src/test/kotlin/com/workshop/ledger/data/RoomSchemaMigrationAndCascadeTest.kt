package com.workshop.ledger.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.StayarEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomSchemaMigrationAndCascadeTest {
    private lateinit var context: Context
    private val openDbs = ArrayList<StayarDatabase>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        StayarDatabase.resetInstanceForTesting()
    }

    @After
    fun tearDown() {
        openDbs.forEach { runCatching { it.close() } }
        openDbs.clear()
        StayarDatabase.resetInstanceForTesting()
    }

    @Test
    fun `room v6 has strictly 14 tables foreign keys ON and required indices`() {
        val db = StayarDatabase.buildDatabase(context, inMemory = true, allowMainThread = true).also { openDbs.add(it) }
        val sqlDb = db.openHelper.writableDatabase

        // Verify PRAGMA foreign_keys = 1
        sqlDb.query("PRAGMA foreign_keys").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        // Verify strictly 14 domain tables exist and NO app_settings / backup_snapshots
        val tables = HashSet<String>()
        sqlDb.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table' AND name != 'android_metadata'"
        ).use { c ->
            while (c.moveToNext()) tables.add(c.getString(0))
        }
        val expectedTables = setOf(
            "projects", "users", "wages", "attendance", "categories",
            "expenses", "receipts", "payouts", "transfers", "adjustments",
            "audit_log", "attachments", "periods", "plans"
        )
        assertEquals(expectedTables, tables)
        assertFalse(tables.contains("app_settings"))
        assertFalse(tables.contains("backup_snapshots"))

        // Verify required indices
        val indices = HashSet<String>()
        sqlDb.query("SELECT name FROM sqlite_master WHERE type='index'").use { c ->
            while (c.moveToNext()) indices.add(c.getString(0))
        }
        val requiredIndices = listOf(
            "idx_wages_project_user_date",
            "idx_attendance_project_date",
            "idx_attendance_project_user_date",
            "idx_expenses_project_date",
            "idx_receipts_project_date_from",
            "idx_receipts_project_date_to",
            "idx_payouts_project_date",
            "idx_payouts_project_user_date",
            "idx_transfers_project_date",
            "idx_adjustments_project_date",
            "idx_adjustments_project_user_date",
            "idx_audit_project_at",
            "idx_attachments_owner",
            "idx_periods_project",
            "idx_plans_project_period",
            "idx_projects_created_at",
            "idx_categories_project_sort",
            "idx_expenses_project_date_created",
            "idx_receipts_project_date_created",
            "idx_payouts_project_date_created",
            "idx_transfers_project_date_created",
            "idx_adjustments_project_date_created",
            "idx_periods_project_created",
            "idx_plans_project_created"
        )
        requiredIndices.forEach { idx ->
            assertTrue("Missing index $idx", indices.contains(idx))
        }
    }

    @Test
    fun `on delete cascade removes all child rows across 13 child tables`() = runBlocking {
        val db = StayarDatabase.buildDatabase(context, inMemory = true, allowMainThread = true).also { openDbs.add(it) }
        val dao = db.dao()
        val sample = StayarEngine.buildSampleProjectAggregate(projectId = "prj_cascade_test")
        dao.upsertProject(sample.project.toEntity())
        dao.upsertUsers(sample.users.map { it.toEntity() })
        dao.upsertCategories(sample.categories.map { it.toEntity() })
        dao.upsertWages(sample.wages.map { it.toEntity() })
        dao.upsertAttendances(sample.attendance.map { it.toEntity() })
        dao.upsertExpenses(sample.expenses.map { it.toEntity() })
        dao.upsertReceipts(sample.receipts.map { it.toEntity() })
        dao.upsertPayouts(sample.payouts.map { it.toEntity() })
        dao.upsertTransfers(sample.transfers.map { it.toEntity() })
        dao.upsertAdjustments(sample.adjustments.map { it.toEntity() })
        dao.insertAuditLogs(sample.auditLog.map { it.toEntity() })
        dao.upsertAttachment(
            AttachmentEntity("att_1", "prj_cascade_test", "expense", "exp_1", "attachments/prj_cascade_test/a.jpg", "abc", "image/jpeg", 10L, 100L)
        )
        dao.upsertPeriod(
            PeriodEntity("prj_cascade_test", "per_1", "2025-03-01", "2025-03-20", "open")
        )
        dao.upsertPlan(
            SettlementPlanEntity("prj_cascade_test", "pln_1", "per_1", "peer")
        )

        dao.deleteProject("prj_cascade_test")

        assertNull(dao.getProject("prj_cascade_test"))
        assertTrue(dao.getUsers("prj_cascade_test").isEmpty())
        assertTrue(dao.getWages("prj_cascade_test").isEmpty())
        assertTrue(dao.getAttendance("prj_cascade_test").isEmpty())
        assertTrue(dao.getCategories("prj_cascade_test").isEmpty())
        assertTrue(dao.getExpenses("prj_cascade_test").isEmpty())
        assertTrue(dao.getReceipts("prj_cascade_test").isEmpty())
        assertTrue(dao.getPayouts("prj_cascade_test").isEmpty())
        assertTrue(dao.getTransfers("prj_cascade_test").isEmpty())
        assertTrue(dao.getAdjustments("prj_cascade_test").isEmpty())
        assertTrue(dao.getAuditLog("prj_cascade_test").isEmpty())
        assertTrue(dao.getAttachments("prj_cascade_test").isEmpty())
        assertTrue(dao.getPeriods("prj_cascade_test").isEmpty())
        assertTrue(dao.getPlans("prj_cascade_test").isEmpty())
    }

    @Test
    fun `explicit migration 1 to 2 converts legacy sqlite schema floats jalali and valueJson cleanly`() = runBlocking {
        val dbName = "legacy_mig_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create v1 SQLite database manually with legacy schema (REAL money, Jalali dates, valueJson, __sandbox__, app_settings)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE projects (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, rangeFrom TEXT, rangeTo TEXT, overtimeFactor REAL, absentPenalty REAL, profitBasis TEXT, locked INTEGER)")
                    db.execSQL("CREATE TABLE users (projectId TEXT NOT NULL, id TEXT NOT NULL, name TEXT NOT NULL, role TEXT, type TEXT, workFactor REAL, active INTEGER, main INTEGER, createdAt INTEGER, deletedAt INTEGER, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE wages (projectId TEXT NOT NULL, id TEXT NOT NULL, userId TEXT NOT NULL, rate REAL NOT NULL, effectiveDate TEXT NOT NULL, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE attendance (projectId TEXT NOT NULL, date TEXT NOT NULL, userId TEXT NOT NULL, valueJson TEXT NOT NULL, PRIMARY KEY(projectId, date, userId))")
                    db.execSQL("CREATE TABLE categories (projectId TEXT NOT NULL, id TEXT NOT NULL, name TEXT NOT NULL, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE expenses (projectId TEXT NOT NULL, id TEXT NOT NULL, date TEXT NOT NULL, description TEXT NOT NULL, categoryId TEXT, payerId TEXT, amount REAL NOT NULL, active INTEGER, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE receipts (projectId TEXT NOT NULL, id TEXT NOT NULL, date TEXT NOT NULL, amount REAL NOT NULL, description TEXT, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE payouts (projectId TEXT NOT NULL, id TEXT NOT NULL, date TEXT NOT NULL, userId TEXT NOT NULL, amount REAL NOT NULL, description TEXT, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE transfers (projectId TEXT NOT NULL, id TEXT NOT NULL, date TEXT NOT NULL, fromId TEXT, toId TEXT, amount REAL NOT NULL, description TEXT, kind TEXT, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE adjustments (projectId TEXT NOT NULL, id TEXT NOT NULL, date TEXT NOT NULL, userId TEXT NOT NULL, kind TEXT, amount REAL NOT NULL, description TEXT, PRIMARY KEY(projectId, id))")
                    db.execSQL("CREATE TABLE app_settings (key TEXT PRIMARY KEY NOT NULL, valueJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE backup_snapshots (id TEXT PRIMARY KEY NOT NULL, kind TEXT NOT NULL, label TEXT NOT NULL, stateJson TEXT NOT NULL, sha256 TEXT NOT NULL, createdAt INTEGER NOT NULL)")

                    db.execSQL("INSERT INTO projects VALUES ('prj_v1', '__sandbox__ کارگاه قدیمی', 1000, '1403/12/29', '1403/12/30', 1.25, 0.5, 'cash', 0)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v1', 'u1', 'اوستا اول', 'اوستا', 'master', 1.0, 1, 1, 1000, NULL)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v1', 'u2', 'علی', 'شاگرد', 'apprentice', 1.0, 1, 0, 1001, NULL)")
                    db.execSQL("INSERT INTO wages VALUES ('prj_v1', 'w1', 'u2', 1250000.5, '1403/12/29')")
                    db.execSQL("INSERT INTO attendance VALUES ('prj_v1', '1403/12/30', 'u1', '1')")
                    db.execSQL("""INSERT INTO attendance VALUES ('prj_v1', '1403/12/30', 'u2', '{"hours":10.5}')""")
                    db.execSQL("INSERT INTO categories VALUES ('prj_v1', 'c1', 'مصالح')")
                    db.execSQL("INSERT INTO expenses VALUES ('prj_v1', 'e1', '1403/12/30', 'سیمان', 'c1', 'shared', 99999.5, 1)")
                    db.execSQL("INSERT INTO receipts VALUES ('prj_v1', 'r1', '1403/12/29', 5000000.0, 'قسط')")
                    db.execSQL("INSERT INTO payouts VALUES ('prj_v1', 'p1', '1403/12/30', 'u2', 300000.0, 'علی‌الحساب')")
                    db.execSQL("INSERT INTO app_settings VALUES ('activeProjectId', '\"prj_v1\"', 1000)")
                    db.execSQL("INSERT INTO app_settings VALUES ('theme', '\"dark\"', 1000)")
                    db.execSQL("INSERT INTO app_settings VALUES ('sound', 'false', 1000)")
                    db.execSQL("INSERT INTO backup_snapshots VALUES ('s1', 'auto', 'old', '{}', 'abc', 1000)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { it.writableDatabase }

        // Open with Room v2 + MIGRATION_1_2 (without destructive fallback)
        val roomDb = StayarDatabase.buildDatabase(context, dbName = dbName, inMemory = false, allowMainThread = true).also { openDbs.add(it) }
        val prefsFile = File(context.filesDir, "mig_prefs_${System.nanoTime()}.preferences_pb")
        val prefsStore = AppPrefsStore.createForTestFile(prefsFile)
        val repo = StayarRepository(
            context = context,
            db = roomDb,
            prefsStore = prefsStore,
            attachmentStorage = AttachmentStorage(context.filesDir),
            snapshotStore = BackupSnapshotStore(context.filesDir)
        )

        repo.ensureBootstrapped()
        val agg = repo.getProjectAggregate("prj_v1")
        assertNotNull(agg)
        assertTrue(agg!!.project.isSandbox)
        assertEquals("کارگاه قدیمی", agg.project.name)
        assertEquals("2025-03-19", agg.project.rangeFrom)
        assertEquals("2025-03-20", agg.project.rangeTo)
        assertEquals(1_250_001L, agg.wages.single().rate) // floor(1250000.5 + 0.5)
        assertEquals("2025-03-19", agg.wages.single().effectiveDate)
        assertEquals(100_000L, agg.expenses.single().amount)
        assertEquals("2025-03-20", agg.expenses.single().date)
        assertEquals("2025-03-19", agg.receipts.single().dateFrom)
        assertEquals("2025-03-19", agg.receipts.single().dateTo)
        assertEquals(2, agg.attendance.size)
        val u2Att = agg.attendance.first { it.userId == "u2" }
        assertEquals("HOURS", u2Att.kind)
        assertEquals(21, u2Att.halfHours) // 10.5 * 2 = 21

        // Check app_settings migrated to DataStore
        val prefs = repo.getAppPrefs()
        assertEquals("prj_v1", prefs.activeProjectId)
        assertEquals("dark", prefs.theme)
        assertFalse(prefs.soundEnabled)

        // Check old extra tables dropped from SQLite
        val rawTables = HashSet<String>()
        roomDb.openHelper.writableDatabase.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
            while (c.moveToNext()) rawTables.add(c.getString(0))
        }
        assertFalse(rawTables.contains("app_settings"))
        assertFalse(rawTables.contains("backup_snapshots"))
    }

    @Test
    fun `explicit migration 2 to 3 adds payerId to payouts with shared default and preserves master payer`() = runBlocking {
        val dbName = "v2_to_v3_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isSandbox` INTEGER NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `theme` TEXT NOT NULL, `overtimeFactor` TEXT NOT NULL, `absentPenalty` TEXT NOT NULL, `profitBasis` TEXT NOT NULL, `locked` INTEGER NOT NULL, `enableAttachments` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE `users` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `type` TEXT NOT NULL, `workFactor` TEXT NOT NULL, `active` INTEGER NOT NULL, `main` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_users_project` ON `users` (`projectId`)")
                    db.execSQL("CREATE TABLE `wages` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `rate` INTEGER NOT NULL, `effectiveDate` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_wages_project_user_date` ON `wages` (`projectId`, `userId`, `effectiveDate`)")
                    db.execSQL("CREATE TABLE `attendance` (`projectId` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `halfHours` INTEGER NOT NULL, PRIMARY KEY(`projectId`, `date`, `userId`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_attendance_project_date` ON `attendance` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_attendance_project_user_date` ON `attendance` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `categories` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_categories_project` ON `categories` (`projectId`)")
                    db.execSQL("CREATE TABLE `expenses` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `description` TEXT NOT NULL, `categoryId` TEXT, `payerId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_expenses_project_date` ON `expenses` (`projectId`, `date`)")
                    db.execSQL("CREATE TABLE `receipts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `dateFrom` TEXT NOT NULL, `dateTo` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_receipts_project_date_from` ON `receipts` (`projectId`, `dateFrom`)")
                    db.execSQL("CREATE INDEX `idx_receipts_project_date_to` ON `receipts` (`projectId`, `dateTo`)")
                    db.execSQL("CREATE TABLE `payouts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_payouts_project_date` ON `payouts` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_payouts_project_user_date` ON `payouts` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `transfers` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `fromId` TEXT, `toId` TEXT, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `kind` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_transfers_project_date` ON `transfers` (`projectId`, `date`)")
                    db.execSQL("CREATE TABLE `adjustments` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_adjustments_project_date` ON `adjustments` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_adjustments_project_user_date` ON `adjustments` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `audit_log` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `action` TEXT NOT NULL, `beforeJson` TEXT, `afterJson` TEXT, `at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_audit_project_at` ON `audit_log` (`projectId`, `at`)")
                    db.execSQL("CREATE TABLE `attachments` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `ownerType` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `sha256` TEXT NOT NULL, `mime` TEXT NOT NULL, `size` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_attachments_owner` ON `attachments` (`projectId`, `ownerType`, `ownerId`)")

                    db.execSQL("INSERT INTO projects VALUES ('prj_v2', 'کارگاه نسخه دو', 1000, 0, '', '', 'system', '1', '0.5', 'cash', 0, 1)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v2', 'u_m1', 'اوستا ممد', 'اوستا', 'master', '1', 1, 1, 1000, NULL)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v2', 'u_s1', 'رضا', 'شاگرد', 'apprentice', '1', 1, 0, 1001, NULL)")
                    db.execSQL("INSERT INTO payouts VALUES ('prj_v2', 'p_legacy', '2025-05-01', 'u_s1', 500000, 'دستمزد', 1, 1000, 1000, NULL)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { it.writableDatabase }

        val roomDb = StayarDatabase.buildDatabase(context, dbName = dbName, inMemory = false, allowMainThread = true).also { openDbs.add(it) }
        val prefsFile = File(context.filesDir, "mig_v2v3_prefs_${System.nanoTime()}.preferences_pb")
        val repo = StayarRepository(
            context = context,
            db = roomDb,
            prefsStore = AppPrefsStore.createForTestFile(prefsFile),
            attachmentStorage = AttachmentStorage(context.filesDir),
            snapshotStore = BackupSnapshotStore(context.filesDir)
        )

        val migratedAgg = repo.getProjectAggregate("prj_v2")!!
        assertEquals("shared", migratedAgg.payouts.single { it.id == "p_legacy" }.payerId)

        val (newPayId, _) = repo.upsertPayout(
            projectId = "prj_v2",
            id = null,
            date = "2025-05-02",
            userId = "u_s1",
            amount = 750_000L,
            description = "پرداخت مستقیم توسط اوستا",
            active = true,
            payerId = "u_m1"
        )
        val afterAdd = repo.getProjectAggregate("prj_v2")!!
        assertEquals("u_m1", afterAdd.payouts.first { it.id == newPayId }.payerId)
        assertEquals("staff", afterAdd.payouts.first { it.id == newPayId }.payoutMode)
    }

    @Test
    fun `explicit migration 3 to 4 adds payoutMode and persists master share and job payouts`() = runBlocking {
        val dbName = "v3_to_v4_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isSandbox` INTEGER NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `theme` TEXT NOT NULL, `overtimeFactor` TEXT NOT NULL, `absentPenalty` TEXT NOT NULL, `profitBasis` TEXT NOT NULL, `locked` INTEGER NOT NULL, `enableAttachments` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE `users` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `type` TEXT NOT NULL, `workFactor` TEXT NOT NULL, `active` INTEGER NOT NULL, `main` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_users_project` ON `users` (`projectId`)")
                    db.execSQL("CREATE TABLE `wages` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `rate` INTEGER NOT NULL, `effectiveDate` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_wages_project_user_date` ON `wages` (`projectId`, `userId`, `effectiveDate`)")
                    db.execSQL("CREATE TABLE `attendance` (`projectId` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `halfHours` INTEGER NOT NULL, PRIMARY KEY(`projectId`, `date`, `userId`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_attendance_project_date` ON `attendance` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_attendance_project_user_date` ON `attendance` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `categories` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_categories_project` ON `categories` (`projectId`)")
                    db.execSQL("CREATE TABLE `expenses` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `description` TEXT NOT NULL, `categoryId` TEXT, `payerId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_expenses_project_date` ON `expenses` (`projectId`, `date`)")
                    db.execSQL("CREATE TABLE `receipts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `dateFrom` TEXT NOT NULL, `dateTo` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_receipts_project_date_from` ON `receipts` (`projectId`, `dateFrom`)")
                    db.execSQL("CREATE INDEX `idx_receipts_project_date_to` ON `receipts` (`projectId`, `dateTo`)")
                    db.execSQL("CREATE TABLE `payouts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `payerId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_payouts_project_date` ON `payouts` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_payouts_project_user_date` ON `payouts` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `transfers` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `fromId` TEXT, `toId` TEXT, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `kind` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_transfers_project_date` ON `transfers` (`projectId`, `date`)")
                    db.execSQL("CREATE TABLE `adjustments` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_adjustments_project_date` ON `adjustments` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_adjustments_project_user_date` ON `adjustments` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `audit_log` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `action` TEXT NOT NULL, `beforeJson` TEXT, `afterJson` TEXT, `at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_audit_project_at` ON `audit_log` (`projectId`, `at`)")
                    db.execSQL("CREATE TABLE `attachments` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `ownerType` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `sha256` TEXT NOT NULL, `mime` TEXT NOT NULL, `size` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_attachments_owner` ON `attachments` (`projectId`, `ownerType`, `ownerId`)")

                    db.execSQL("INSERT INTO projects VALUES ('prj_v3', 'کارگاه نسخه سه', 1000, 0, '', '', 'system', '1', '0.5', 'cash', 0, 1)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v3', 'u_m1', 'اوستا اول', 'اوستا', 'master', '1', 1, 1, 1000, NULL)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v3', 'u_m2', 'اوستا دوم', 'اوستا', 'master', '1', 1, 0, 1001, NULL)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v3', 'u_s1', 'رضا', 'شاگرد', 'apprentice', '1', 1, 0, 1002, NULL)")
                    db.execSQL("INSERT INTO payouts VALUES ('prj_v3', 'p_v3', '2025-05-01', 'u_s1', 'u_m1', 500000, 'دستمزد', 1, 1000, 1000, NULL)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { it.writableDatabase }

        val roomDb = StayarDatabase.buildDatabase(context, dbName = dbName, inMemory = false, allowMainThread = true).also { openDbs.add(it) }
        val prefsFile = File(context.filesDir, "mig_v3v4_prefs_${System.nanoTime()}.preferences_pb")
        val repo = StayarRepository(
            context = context,
            db = roomDb,
            prefsStore = AppPrefsStore.createForTestFile(prefsFile),
            attachmentStorage = AttachmentStorage(context.filesDir),
            snapshotStore = BackupSnapshotStore(context.filesDir)
        )

        val migratedAgg = repo.getProjectAggregate("prj_v3")!!
        assertEquals("staff", migratedAgg.payouts.single { it.id == "p_v3" }.payoutMode)

        val (idShare, _) = repo.upsertPayout("prj_v3", null, "2025-05-02", "u_m1", 800_000L, "سهم از اوستا دو", true, payerId = "u_m2", payoutMode = "master_share")
        val (idJob, _) = repo.upsertPayout("prj_v3", null, "2025-05-03", "u_m1", 600_000L, "از کار صندوق", true, payerId = "shared", payoutMode = "master_job")

        val selfPayErr = runCatching {
            repo.upsertPayout("prj_v3", null, "2025-05-04", "u_m1", 100_000L, "تست خطا", true, payerId = "u_m1", payoutMode = "master_share")
        }.exceptionOrNull()
        assertEquals("پرداخت‌کننده باید صندوق مشترک کارگاه یا اوستای دیگری باشد", selfPayErr?.message)

        val updated = repo.getProjectAggregate("prj_v3")!!
        assertEquals("master_share", updated.payouts.first { it.id == idShare }.payoutMode)
        assertEquals("u_m2", updated.payouts.first { it.id == idShare }.payerId)
        assertEquals("master_job", updated.payouts.first { it.id == idJob }.payoutMode)
        assertEquals("shared", updated.payouts.first { it.id == idJob }.payerId)
    }

    @Test
    fun `explicit migration 4 to 5 adds v2 columns rebuilds attendance PK and creates periods and plans`() = runBlocking {
        val dbName = "v4_to_v5_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isSandbox` INTEGER NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `theme` TEXT NOT NULL, `overtimeFactor` TEXT NOT NULL, `absentPenalty` TEXT NOT NULL, `profitBasis` TEXT NOT NULL, `locked` INTEGER NOT NULL, `enableAttachments` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE `users` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `type` TEXT NOT NULL, `workFactor` TEXT NOT NULL, `active` INTEGER NOT NULL, `main` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_users_project` ON `users` (`projectId`)")
                    db.execSQL("CREATE TABLE `wages` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `rate` INTEGER NOT NULL, `effectiveDate` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_wages_project_user_date` ON `wages` (`projectId`, `userId`, `effectiveDate`)")
                    db.execSQL("CREATE TABLE `attendance` (`projectId` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `halfHours` INTEGER NOT NULL, PRIMARY KEY(`projectId`, `date`, `userId`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_attendance_project_date` ON `attendance` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_attendance_project_user_date` ON `attendance` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `categories` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_categories_project` ON `categories` (`projectId`)")
                    db.execSQL("CREATE TABLE `expenses` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `description` TEXT NOT NULL, `categoryId` TEXT, `payerId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_expenses_project_date` ON `expenses` (`projectId`, `date`)")
                    db.execSQL("CREATE TABLE `receipts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `dateFrom` TEXT NOT NULL, `dateTo` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_receipts_project_date_from` ON `receipts` (`projectId`, `dateFrom`)")
                    db.execSQL("CREATE INDEX `idx_receipts_project_date_to` ON `receipts` (`projectId`, `dateTo`)")
                    db.execSQL("CREATE TABLE `payouts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `payerId` TEXT NOT NULL, `payoutMode` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_payouts_project_date` ON `payouts` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_payouts_project_user_date` ON `payouts` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `transfers` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `fromId` TEXT, `toId` TEXT, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `kind` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_transfers_project_date` ON `transfers` (`projectId`, `date`)")
                    db.execSQL("CREATE TABLE `adjustments` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_adjustments_project_date` ON `adjustments` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX `idx_adjustments_project_user_date` ON `adjustments` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE TABLE `audit_log` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `action` TEXT NOT NULL, `beforeJson` TEXT, `afterJson` TEXT, `at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_audit_project_at` ON `audit_log` (`projectId`, `at`)")
                    db.execSQL("CREATE TABLE `attachments` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `ownerType` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `sha256` TEXT NOT NULL, `mime` TEXT NOT NULL, `size` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `idx_attachments_owner` ON `attachments` (`projectId`, `ownerType`, `ownerId`)")

                    db.execSQL("INSERT INTO projects VALUES ('prj_v4', 'کارگاه نسخه چهار', 1000, 0, '', '', 'system', '1', '0.5', 'cash', 0, 1)")
                    db.execSQL("INSERT INTO users VALUES ('prj_v4', 'u_m1', 'اوستا ممد', 'اوستا', 'master', '1', 1, 1, 1000, NULL)")
                    db.execSQL("INSERT INTO attendance VALUES ('prj_v4', '2025-05-01', 'u_m1', 'FULL', 16)")
                    db.execSQL("INSERT INTO receipts VALUES ('prj_v4', 'r_v4', '2025-05-01', '2025-05-05', 2000000, 'قسط', 1, 1000, 1000, NULL)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { it.writableDatabase }

        val roomDb = StayarDatabase.buildDatabase(context, dbName = dbName, inMemory = false, allowMainThread = true).also { openDbs.add(it) }
        val prefsFile = File(context.filesDir, "mig_v4v5_prefs_${System.nanoTime()}.preferences_pb")
        val repo = StayarRepository(
            context = context,
            db = roomDb,
            prefsStore = AppPrefsStore.createForTestFile(prefsFile),
            attachmentStorage = AttachmentStorage(context.filesDir),
            snapshotStore = BackupSnapshotStore(context.filesDir)
        )

        val agg = repo.getProjectAggregate("prj_v4")!!
        assertEquals(16, agg.project.baseHalfHours)
        assertEquals("active", agg.project.status)
        assertEquals(1, agg.attendance.size)
        assertTrue(agg.attendance.single().id.startsWith("att_"))
        assertEquals("2025-05-01", agg.receipts.single().receivedDate)
        assertTrue(agg.periods.isEmpty())
        assertTrue(agg.plans.isEmpty())
    }
    @Test
    fun `explicit migration 5 to 6 creates sort indices, validates Room schema and preserves data`() = runBlocking {
        val dbName = "v5_to_v6_${System.nanoTime()}.db"
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isSandbox` INTEGER NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `theme` TEXT NOT NULL, `overtimeFactor` TEXT NOT NULL, `absentPenalty` TEXT NOT NULL, `profitBasis` TEXT NOT NULL, `locked` INTEGER NOT NULL, `enableAttachments` INTEGER NOT NULL, `baseHalfHours` INTEGER NOT NULL, `employer` TEXT, `status` TEXT NOT NULL, `colorKey` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `users` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `type` TEXT NOT NULL, `workFactor` TEXT NOT NULL, `active` INTEGER NOT NULL, `main` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `deletedAt` INTEGER, `phone` TEXT, `notes` TEXT, `defaultWage` INTEGER, `seq` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `wages` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `rate` INTEGER NOT NULL, `effectiveDate` TEXT NOT NULL, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedAt` INTEGER, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `attendance` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `halfHours` INTEGER NOT NULL, `note` TEXT, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedAt` INTEGER, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `description` TEXT NOT NULL, `categoryId` TEXT, `payerId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, `attachmentId` TEXT, `seq` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `receipts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `dateFrom` TEXT NOT NULL, `dateTo` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, `receivedDate` TEXT NOT NULL, `attachmentId` TEXT, `seq` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `payouts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, `payerId` TEXT NOT NULL, `payoutMode` TEXT NOT NULL, `method` TEXT NOT NULL, `checkStatus` TEXT, `attachmentId` TEXT, `edgeId` TEXT, `seq` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `transfers` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `fromId` TEXT, `toId` TEXT, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `kind` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, `edgeId` TEXT, `seq` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `adjustments` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, `edgeId` TEXT, `seq` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `audit_log` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `action` TEXT NOT NULL, `beforeJson` TEXT, `afterJson` TEXT, `at` INTEGER NOT NULL, `kind` TEXT NOT NULL, `opId` TEXT NOT NULL, `actorId` TEXT NOT NULL, `actorName` TEXT NOT NULL, `summaryJson` TEXT, `undoable` INTEGER NOT NULL, `revertedBy` TEXT, `inverseJson` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `attachments` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `ownerType` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `sha256` TEXT NOT NULL, `mime` TEXT NOT NULL, `size` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `periods` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `status` TEXT NOT NULL, `paramsSnapshotJson` TEXT, `settledAt` INTEGER, `lockedAt` INTEGER, `lockedBy` TEXT, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `plans` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `periodId` TEXT NOT NULL, `method` TEXT NOT NULL, `paramsSnapshotJson` TEXT NOT NULL, `basisFingerprint` TEXT NOT NULL, `edgesJson` TEXT NOT NULL, `supersededBy` TEXT, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_users_project` ON `users` (`projectId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_wages_project_user_date` ON `wages` (`projectId`, `userId`, `effectiveDate`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_project_date` ON `attendance` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_project_user_date` ON `attendance` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_categories_project` ON `categories` (`projectId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_expenses_project_date` ON `expenses` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_receipts_project_date_from` ON `receipts` (`projectId`, `dateFrom`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_receipts_project_date_to` ON `receipts` (`projectId`, `dateTo`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_payouts_project_date` ON `payouts` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_payouts_project_user_date` ON `payouts` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_transfers_project_date` ON `transfers` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_adjustments_project_date` ON `adjustments` (`projectId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_adjustments_project_user_date` ON `adjustments` (`projectId`, `userId`, `date`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_audit_project_at` ON `audit_log` (`projectId`, `at`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attachments_owner` ON `attachments` (`projectId`, `ownerType`, `ownerId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_periods_project` ON `periods` (`projectId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `idx_plans_project_period` ON `plans` (`projectId`, `periodId`)")
                    db.execSQL("INSERT INTO `projects` (`id`, `name`, `createdAt`, `isSandbox`, `rangeFrom`, `rangeTo`, `theme`, `overtimeFactor`, `absentPenalty`, `profitBasis`, `locked`, `enableAttachments`, `baseHalfHours`, `employer`, `status`, `colorKey`, `seq`, `updatedAt`, `createdBy`, `deletedAt`) VALUES ('prj_v5', '\u06a9\u0627\u0631\u06af\u0627\u0647 \u0646\u0633\u062e\u0647 \u067e\u0646\u062c', 1000, 0, '', '', '', '', '', '', 0, 0, 16, '', '', 0, 0, 0, '', 0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { it.writableDatabase }

        val roomDb = StayarDatabase.buildDatabase(context, dbName = dbName, inMemory = false, allowMainThread = true).also { openDbs.add(it) }
        val sqlDb = roomDb.openHelper.writableDatabase
        assertEquals(6, sqlDb.version)

        // Room schema validation runs inside onUpgrade; verify exact aggregate round-trip too
        val repo = StayarRepository(
            context = context,
            db = roomDb,
            prefsStore = AppPrefsStore.createForTestFile(File(context.filesDir, "mig_v5v6_${System.nanoTime()}.preferences_pb")),
            attachmentStorage = AttachmentStorage(context.filesDir),
            snapshotStore = BackupSnapshotStore(context.filesDir)
        )
        val agg = repo.getProjectAggregate("prj_v5")!!
        assertEquals("کارگاه نسخه پنج", agg.project.name)
        assertEquals(1000L, agg.project.createdAt)
        assertEquals(16, agg.project.baseHalfHours)

        // EXPLAIN QUERY PLAN on migrated database must not use TEMP B-TREE for sorted project ledgers
        sqlDb.query("EXPLAIN QUERY PLAN SELECT * FROM expenses WHERE projectId = 'prj_v5' ORDER BY date DESC, createdAt DESC").use { c ->
            val details = ArrayList<String>()
            while (c.moveToNext()) details.add(c.getString(c.getColumnIndexOrThrow("detail")))
            assertFalse("Expected no TEMP B-TREE, got $details", details.any { it.contains("TEMP B-TREE") })
        }
    }
}
