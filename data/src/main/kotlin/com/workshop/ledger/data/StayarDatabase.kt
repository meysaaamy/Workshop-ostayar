package com.workshop.ledger.data

import android.content.Context
import android.database.Cursor
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.Rational
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

@Database(
    entities = [
        ProjectEntity::class,
        UserEntity::class,
        WageEntity::class,
        AttendanceEntity::class,
        CategoryEntity::class,
        ExpenseEntity::class,
        ReceiptEntity::class,
        PayoutEntity::class,
        TransferEntity::class,
        AdjustmentEntity::class,
        AuditLogEntity::class,
        AttachmentEntity::class,
        PeriodEntity::class,
        SettlementPlanEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(StayarTypeConverters::class)
abstract class StayarDatabase : RoomDatabase() {
    abstract fun dao(): StayarDao

    companion object {
        const val DB_NAME = "stayar_ledger.db"

        @Volatile
        private var INSTANCE: StayarDatabase? = null

        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        @Volatile
        internal var pendingLegacyPrefs: Map<String, String>? = null

        fun getInstance(context: Context): StayarDatabase {
            val appCtx = context.applicationContext
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(appCtx).also { INSTANCE = it }
            }
        }

        internal fun buildDatabase(
            context: Context,
            dbName: String = DB_NAME,
            inMemory: Boolean = false,
            allowMainThread: Boolean = false
        ): StayarDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, StayarDatabase::class.java)
            } else {
                Room.databaseBuilder(context, StayarDatabase::class.java, dbName)
            }
            if (allowMainThread) {
                builder.allowMainThreadQueries()
            }
            return builder
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.setForeignKeyConstraintsEnabled(true)
                        db.execSQL("PRAGMA foreign_keys=ON")
                    }
                })
                .build()
        }

        internal fun takePendingLegacyPrefs(): Map<String, String>? {
            return synchronized(this) {
                val p = pendingLegacyPrefs
                pendingLegacyPrefs = null
                p
            }
        }

        internal fun resetInstanceForTesting() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
                pendingLegacyPrefs = null
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                // projects
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `baseHalfHours` INTEGER NOT NULL DEFAULT 16")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `employer` TEXT")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'active'")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `colorKey` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("UPDATE `projects` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")

                // users
                db.execSQL("ALTER TABLE `users` ADD COLUMN `phone` TEXT")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `notes` TEXT")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `defaultWage` INTEGER")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE `users` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")

                // wages
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `voidedAt` INTEGER")
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `voidedBy` TEXT")
                db.execSQL("ALTER TABLE `wages` ADD COLUMN `voidReason` TEXT")

                // attendance (rebuild table to move PK from (projectId,date,userId) to (projectId,id))
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attendance_new` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `halfHours` INTEGER NOT NULL, `note` TEXT, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `voidedAt` INTEGER, `voidedBy` TEXT, `voidReason` TEXT, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `attendance_new` (`projectId`, `id`, `date`, `userId`, `kind`, `halfHours`, `note`, `seq`, `createdAt`, `updatedAt`, `createdBy`, `voidedAt`, `voidedBy`, `voidReason`) SELECT `projectId`, ('att_' || `rowid`), `date`, `userId`, `kind`, `halfHours`, NULL, `rowid`, 0, 0, '', NULL, NULL, NULL FROM `attendance`"
                )
                db.execSQL("DROP TABLE `attendance`")
                db.execSQL("ALTER TABLE `attendance_new` RENAME TO `attendance`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_project_date` ON `attendance` (`projectId`, `date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_project_user_date` ON `attendance` (`projectId`, `userId`, `date`)")

                // categories
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `deletedAt` INTEGER")

                // expenses
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `attachmentId` TEXT")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `voidedBy` TEXT")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `voidReason` TEXT")

                // receipts
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `receivedDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `attachmentId` TEXT")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `voidedBy` TEXT")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `voidReason` TEXT")
                db.execSQL("UPDATE `receipts` SET `receivedDate` = `dateFrom` WHERE `receivedDate` = ''")

                // payouts
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `method` TEXT NOT NULL DEFAULT 'cash'")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `checkStatus` TEXT")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `attachmentId` TEXT")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `edgeId` TEXT")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `voidedBy` TEXT")
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `voidReason` TEXT")

                // transfers
                db.execSQL("ALTER TABLE `transfers` ADD COLUMN `edgeId` TEXT")
                db.execSQL("ALTER TABLE `transfers` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transfers` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `transfers` ADD COLUMN `voidedBy` TEXT")
                db.execSQL("ALTER TABLE `transfers` ADD COLUMN `voidReason` TEXT")

                // adjustments
                db.execSQL("ALTER TABLE `adjustments` ADD COLUMN `edgeId` TEXT")
                db.execSQL("ALTER TABLE `adjustments` ADD COLUMN `seq` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `adjustments` ADD COLUMN `createdBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `adjustments` ADD COLUMN `voidedBy` TEXT")
                db.execSQL("ALTER TABLE `adjustments` ADD COLUMN `voidReason` TEXT")

                // audit_log
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `kind` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `opId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `actorId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `actorName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `summaryJson` TEXT")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `undoable` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `revertedBy` TEXT")
                db.execSQL("ALTER TABLE `audit_log` ADD COLUMN `inverseJson` TEXT")

                // attachments
                db.execSQL("ALTER TABLE `attachments` ADD COLUMN `width` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `attachments` ADD COLUMN `height` INTEGER NOT NULL DEFAULT 0")

                // 13. periods
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `periods` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `status` TEXT NOT NULL, `paramsSnapshotJson` TEXT, `settledAt` INTEGER, `lockedAt` INTEGER, `lockedBy` TEXT, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_periods_project` ON `periods` (`projectId`)")

                // 14. plans
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `plans` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `periodId` TEXT NOT NULL, `method` TEXT NOT NULL, `paramsSnapshotJson` TEXT NOT NULL, `basisFingerprint` TEXT NOT NULL, `edgesJson` TEXT NOT NULL, `supersededBy` TEXT, `seq` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_plans_project_period` ON `plans` (`projectId`, `periodId`)")

                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_projects_created_at` ON `projects` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_categories_project_sort` ON `categories` (`projectId`, `sortOrder`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_expenses_project_date_created` ON `expenses` (`projectId`, `date`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_receipts_project_date_created` ON `receipts` (`projectId`, `dateFrom`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_payouts_project_date_created` ON `payouts` (`projectId`, `date`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_transfers_project_date_created` ON `transfers` (`projectId`, `date`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_adjustments_project_date_created` ON `adjustments` (`projectId`, `date`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_periods_project_created` ON `periods` (`projectId`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_plans_project_created` ON `plans` (`projectId`, `createdAt`)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `payoutMode` TEXT NOT NULL DEFAULT 'staff'")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `payouts` ADD COLUMN `payerId` TEXT NOT NULL DEFAULT 'shared'")
            }
        }

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL("PRAGMA foreign_keys=OFF")

                if (tableExists(db, "app_settings")) {
                    val extracted = HashMap<String, String>()
                    db.query("SELECT * FROM app_settings").use { c ->
                        val kIdx = c.getColumnIndex("key")
                        val vJsonIdx = c.getColumnIndex("valueJson").let { if (it >= 0) it else c.getColumnIndex("value_json") }
                        val vIdx = if (vJsonIdx >= 0) vJsonIdx else c.getColumnIndex("value")
                        if (kIdx >= 0 && vIdx >= 0) {
                            while (c.moveToNext()) {
                                val k = c.getString(kIdx) ?: continue
                                val v = c.getString(vIdx) ?: continue
                                extracted[k] = v
                            }
                        }
                    }
                    if (extracted.isNotEmpty()) {
                        pendingLegacyPrefs = extracted
                    }
                }

                val projects = readLegacyProjects(db, now)
                val users = readLegacyUsers(db, now)
                val wages = readLegacyWages(db)
                val attendance = readLegacyAttendance(db)
                val categories = readLegacyCategories(db)
                val expenses = readLegacyExpenses(db, now)
                val receipts = readLegacyReceipts(db, now)
                val payouts = readLegacyPayouts(db, now)
                val transfers = readLegacyTransfers(db, now)
                val adjustments = readLegacyAdjustments(db, now)
                val audits = readLegacyAuditLog(db, now)
                val attachments = readLegacyAttachments(db, now)

                val dropTargets = listOf(
                    "attachments", "audit_log", "adjustments", "transfers",
                    "payouts", "receipts", "expenses", "categories",
                    "attendance", "wages", "users", "projects",
                    "app_settings", "backup_snapshots"
                )
                for (t in dropTargets) {
                    db.execSQL("DROP TABLE IF EXISTS `$t`")
                }

                createV2Schema(db)

                val validProjectIds = projects.map { it.id }.toSet()

                for (p in projects) {
                    db.execSQL(
                        "INSERT INTO `projects` (`id`,`name`,`createdAt`,`isSandbox`,`rangeFrom`,`rangeTo`,`theme`,`overtimeFactor`,`absentPenalty`,`profitBasis`,`locked`,`enableAttachments`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            p.id, p.name, p.createdAt, if (p.isSandbox) 1 else 0,
                            p.rangeFrom, p.rangeTo, p.theme, p.overtimeFactor,
                            p.absentPenalty, p.profitBasis, if (p.locked) 1 else 0,
                            if (p.enableAttachments) 1 else 0
                        )
                    )
                }
                for (u in users) {
                    if (u.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `users` (`projectId`,`id`,`name`,`role`,`type`,`workFactor`,`active`,`main`,`createdAt`,`deletedAt`) VALUES (?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            u.projectId, u.id, u.name, u.role, u.type, u.workFactor,
                            if (u.active) 1 else 0, if (u.main) 1 else 0, u.createdAt, u.deletedAt
                        )
                    )
                }
                for (w in wages) {
                    if (w.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `wages` (`projectId`,`id`,`userId`,`rate`,`effectiveDate`) VALUES (?,?,?,?,?)",
                        arrayOf<Any?>(w.projectId, w.id, w.userId, w.rate, w.effectiveDate)
                    )
                }
                for (a in attendance) {
                    if (a.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT OR REPLACE INTO `attendance` (`projectId`,`date`,`userId`,`kind`,`halfHours`) VALUES (?,?,?,?,?)",
                        arrayOf<Any?>(a.projectId, a.date, a.userId, a.kind, a.halfHours)
                    )
                }
                for (c in categories) {
                    if (c.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `categories` (`projectId`,`id`,`name`) VALUES (?,?,?)",
                        arrayOf<Any?>(c.projectId, c.id, c.name)
                    )
                }
                for (e in expenses) {
                    if (e.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `expenses` (`projectId`,`id`,`date`,`description`,`categoryId`,`payerId`,`amount`,`active`,`createdAt`,`updatedAt`,`voidedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            e.projectId, e.id, e.date, e.description, e.categoryId,
                            e.payerId, e.amount, if (e.active) 1 else 0,
                            e.createdAt, e.updatedAt, e.voidedAt
                        )
                    )
                }
                for (r in receipts) {
                    if (r.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `receipts` (`projectId`,`id`,`dateFrom`,`dateTo`,`amount`,`description`,`active`,`createdAt`,`updatedAt`,`voidedAt`) VALUES (?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            r.projectId, r.id, r.dateFrom, r.dateTo, r.amount,
                            r.description, if (r.active) 1 else 0,
                            r.createdAt, r.updatedAt, r.voidedAt
                        )
                    )
                }
                for (p in payouts) {
                    if (p.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `payouts` (`projectId`,`id`,`date`,`userId`,`amount`,`description`,`active`,`createdAt`,`updatedAt`,`voidedAt`) VALUES (?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            p.projectId, p.id, p.date, p.userId, p.amount,
                            p.description, if (p.active) 1 else 0,
                            p.createdAt, p.updatedAt, p.voidedAt
                        )
                    )
                }
                for (t in transfers) {
                    if (t.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `transfers` (`projectId`,`id`,`date`,`fromId`,`toId`,`amount`,`description`,`kind`,`active`,`createdAt`,`updatedAt`,`voidedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            t.projectId, t.id, t.date, t.fromId, t.toId, t.amount,
                            t.description, t.kind, if (t.active) 1 else 0,
                            t.createdAt, t.updatedAt, t.voidedAt
                        )
                    )
                }
                for (adj in adjustments) {
                    if (adj.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `adjustments` (`projectId`,`id`,`date`,`userId`,`kind`,`amount`,`description`,`active`,`createdAt`,`updatedAt`,`voidedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            adj.projectId, adj.id, adj.date, adj.userId, adj.kind,
                            adj.amount, adj.description, if (adj.active) 1 else 0,
                            adj.createdAt, adj.updatedAt, adj.voidedAt
                        )
                    )
                }
                for (al in audits) {
                    if (al.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `audit_log` (`id`,`projectId`,`entity`,`entityId`,`action`,`beforeJson`,`afterJson`,`at`) VALUES (?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            al.id, al.projectId, al.entity, al.entityId,
                            al.action, al.beforeJson, al.afterJson, al.at
                        )
                    )
                }
                for (att in attachments) {
                    if (att.projectId !in validProjectIds) continue
                    db.execSQL(
                        "INSERT INTO `attachments` (`id`,`projectId`,`ownerType`,`ownerId`,`relativePath`,`sha256`,`mime`,`size`,`createdAt`) VALUES (?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(
                            att.id, att.projectId, att.ownerType, att.ownerId,
                            att.relativePath, att.sha256, att.mime, att.size, att.createdAt
                        )
                    )
                }

                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        private fun createV2Schema(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isSandbox` INTEGER NOT NULL, `rangeFrom` TEXT NOT NULL, `rangeTo` TEXT NOT NULL, `theme` TEXT NOT NULL, `overtimeFactor` TEXT NOT NULL, `absentPenalty` TEXT NOT NULL, `profitBasis` TEXT NOT NULL, `locked` INTEGER NOT NULL, `enableAttachments` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `users` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `type` TEXT NOT NULL, `workFactor` TEXT NOT NULL, `active` INTEGER NOT NULL, `main` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_users_project` ON `users` (`projectId`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `wages` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `rate` INTEGER NOT NULL, `effectiveDate` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_wages_project_user_date` ON `wages` (`projectId`, `userId`, `effectiveDate`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `attendance` (`projectId` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `halfHours` INTEGER NOT NULL, PRIMARY KEY(`projectId`, `date`, `userId`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_project_date` ON `attendance` (`projectId`, `date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_project_user_date` ON `attendance` (`projectId`, `userId`, `date`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `categories` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_categories_project` ON `categories` (`projectId`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `expenses` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `description` TEXT NOT NULL, `categoryId` TEXT, `payerId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_expenses_project_date` ON `expenses` (`projectId`, `date`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `receipts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `dateFrom` TEXT NOT NULL, `dateTo` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_receipts_project_date_from` ON `receipts` (`projectId`, `dateFrom`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_receipts_project_date_to` ON `receipts` (`projectId`, `dateTo`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `payouts` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_payouts_project_date` ON `payouts` (`projectId`, `date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_payouts_project_user_date` ON `payouts` (`projectId`, `userId`, `date`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `transfers` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `fromId` TEXT, `toId` TEXT, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `kind` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_transfers_project_date` ON `transfers` (`projectId`, `date`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `adjustments` (`projectId` TEXT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `userId` TEXT NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `description` TEXT NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `voidedAt` INTEGER, PRIMARY KEY(`projectId`, `id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_adjustments_project_date` ON `adjustments` (`projectId`, `date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_adjustments_project_user_date` ON `adjustments` (`projectId`, `userId`, `date`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `audit_log` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `action` TEXT NOT NULL, `beforeJson` TEXT, `afterJson` TEXT, `at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_audit_project_at` ON `audit_log` (`projectId`, `at`)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `attachments` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `ownerType` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `sha256` TEXT NOT NULL, `mime` TEXT NOT NULL, `size` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attachments_owner` ON `attachments` (`projectId`, `ownerType`, `ownerId`)")
        }

        private fun tableExists(db: SupportSQLiteDatabase, name: String): Boolean {
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name)).use {
                return it.moveToFirst()
            }
        }

        private fun Cursor.optStr(col: String): String? {
            val idx = getColumnIndex(col)
            if (idx < 0 || isNull(idx)) return null
            return getString(idx)
        }

        private fun Cursor.optLong(col: String): Long? {
            val idx = getColumnIndex(col)
            if (idx < 0 || isNull(idx)) return null
            return runCatching { getLong(idx) }.getOrNull()
        }

        private fun Cursor.optBool(col: String, def: Boolean): Boolean {
            val idx = getColumnIndex(col)
            if (idx < 0 || isNull(idx)) return def
            val s = optStr(col)?.trim()?.lowercase()
            return when (s) {
                "1", "true" -> true
                "0", "false" -> false
                else -> (optLong(col) ?: if (def) 1L else 0L) != 0L
            }
        }

        private fun Cursor.optMoney(col: String): Long {
            val idx = getColumnIndex(col)
            if (idx < 0 || isNull(idx)) return 0L
            return when (getType(idx)) {
                Cursor.FIELD_TYPE_INTEGER -> {
                    val v = getLong(idx)
                    v.coerceIn(0L, ExactMath.MAX_MONEY)
                }
                Cursor.FIELD_TYPE_FLOAT -> {
                    val plain = java.math.BigDecimal.valueOf(getDouble(idx)).toPlainString()
                    normalizeAmount(plain)
                }
                else -> normalizeAmount(getString(idx))
            }
        }

        private fun normalizeAmount(raw: String?): Long {
            if (raw.isNullOrBlank()) return 0L
            val trimmed = ExactMath.toEnDigits(raw.trim())
            val plain = if (trimmed.contains('e', ignoreCase = true)) {
                runCatching { java.math.BigDecimal(trimmed).toPlainString() }.getOrDefault(trimmed)
            } else {
                trimmed
            }
            val r = Rational.fromDecimalString(plain, Rational.ZERO)
            val rounded = r.roundJs()
            val clamped = rounded.min(ExactMath.MAX_MONEY_BI).max(ExactMath.B0)
            return clamped.toLong()
        }

        private fun normIso(raw: String?, fallback: String = ""): String =
            JalaliCalendar.normalizeToGregIso(raw).ifEmpty { fallback }

        private fun readLegacyProjects(db: SupportSQLiteDatabase, now: Long): List<ProjectEntity> {
            if (!tableExists(db, "projects")) return emptyList()
            val out = ArrayList<ProjectEntity>()
            db.query("SELECT * FROM projects").use { c ->
                while (c.moveToNext()) {
                    val id = c.optStr("id")?.trim().orEmpty()
                    if (id.isEmpty()) continue
                    val rawName = c.optStr("name")?.trim().orEmpty()
                    val prefixSandbox = rawName.startsWith("__sandbox__")
                    val cleanName = if (prefixSandbox) rawName.removePrefix("__sandbox__").trim().ifEmpty { "محیط تمرینی" } else rawName.ifEmpty { "پروژه" }
                    val settingsObj = c.optStr("settingsJson")?.let { s ->
                        runCatching { json.parseToJsonElement(s) as? JsonObject }.getOrNull()
                    }
                    fun settingStr(key: String): String? =
                        c.optStr(key) ?: (settingsObj?.get(key) as? JsonPrimitive)?.content

                    val otStr = settingStr("overtimeFactor") ?: "1"
                    val absStr = settingStr("absentPenalty") ?: "0.5"
                    val themeStr = settingStr("theme")?.takeIf { it in listOf("system", "light", "dark") } ?: "light"
                    val basisStr = if (settingStr("profitBasis") == "commitment") "commitment" else "cash"
                    val lockedVal = if (c.getColumnIndex("locked") >= 0) c.optBool("locked", false) else ((settingsObj?.get("locked") as? JsonPrimitive)?.content == "true")

                    out.add(
                        ProjectEntity(
                            id = id,
                            name = cleanName,
                            createdAt = c.optLong("createdAt") ?: now,
                            isSandbox = c.optBool("isSandbox", prefixSandbox) || prefixSandbox,
                            rangeFrom = normIso(settingStr("rangeFrom")),
                            rangeTo = normIso(settingStr("rangeTo")),
                            theme = themeStr,
                            overtimeFactor = Rational.fromDecimalString(otStr, Rational.ONE).toDecimalString(4),
                            absentPenalty = Rational.fromDecimalString(absStr, Rational.HALF).toDecimalString(4),
                            profitBasis = basisStr,
                            locked = lockedVal,
                            enableAttachments = c.optBool("enableAttachments", true)
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyUsers(db: SupportSQLiteDatabase, now: Long): List<UserEntity> {
            if (!tableExists(db, "users")) return emptyList()
            val out = ArrayList<UserEntity>()
            db.query("SELECT * FROM users").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val type = c.optStr("type").let { if (it in listOf("master", "apprentice", "custom")) it!! else "apprentice" }
                    val wf = Rational.fromDecimalString(c.optStr("workFactor") ?: "1", Rational.ONE).toDecimalString(4)
                    out.add(
                        UserEntity(
                            projectId = pid,
                            id = id,
                            name = (c.optStr("name") ?: "کاربر").take(60),
                            role = (c.optStr("role") ?: "").take(40),
                            type = type,
                            workFactor = wf,
                            active = c.optBool("active", true),
                            main = c.optBool("main", false),
                            createdAt = c.optLong("createdAt") ?: now,
                            deletedAt = c.optLong("deletedAt")
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyWages(db: SupportSQLiteDatabase): List<WageEntity> {
            if (!tableExists(db, "wages")) return emptyList()
            val today = JalaliCalendar.todayGregIso()
            val out = ArrayList<WageEntity>()
            db.query("SELECT * FROM wages").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val uid = c.optStr("userId") ?: continue
                    val eff = normIso(c.optStr("effectiveDate"), today)
                    out.add(
                        WageEntity(
                            projectId = pid,
                            id = id,
                            userId = uid,
                            rate = c.optMoney("rate"),
                            effectiveDate = eff
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyAttendance(db: SupportSQLiteDatabase): List<AttendanceEntity> {
            if (!tableExists(db, "attendance")) return emptyList()
            val out = ArrayList<AttendanceEntity>()
            db.query("SELECT * FROM attendance").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val date = normIso(c.optStr("date"))
                    val uid = c.optStr("userId") ?: continue
                    if (date.isEmpty()) continue

                    val kindCol = c.optStr("kind")
                    val rowId = "leg_${pid}_${date}_${uid}".replace(Regex("[^A-Za-z0-9_.-]"), "_").take(64)
                    if (kindCol in listOf("FULL", "HALF", "ABSENT", "HOURS")) {
                        val hh = (c.optLong("halfHours") ?: 16L).toInt()
                        out.add(AttendanceEntity(projectId = pid, id = rowId, date = date, userId = uid, kind = kindCol!!, halfHours = hh))
                        continue
                    }

                    val rawVal = (c.optStr("valueJson") ?: c.optStr("value"))?.trim() ?: continue
                    val unquoted = if (rawVal.startsWith("\"") && rawVal.endsWith("\"") && rawVal.length >= 2) {
                        runCatching { json.decodeFromString<String>(rawVal) }.getOrDefault(rawVal)
                    } else rawVal

                    when (unquoted.trim()) {
                        "1", "1.0", "FULL" -> out.add(AttendanceEntity(projectId = pid, id = rowId, date = date, userId = uid, kind = "FULL", halfHours = 16))
                        "0.5", "HALF" -> out.add(AttendanceEntity(projectId = pid, id = rowId, date = date, userId = uid, kind = "HALF", halfHours = 8))
                        "0", "0.0", "ABSENT" -> out.add(AttendanceEntity(projectId = pid, id = rowId, date = date, userId = uid, kind = "ABSENT", halfHours = 0))
                        else -> {
                            val obj = runCatching { json.parseToJsonElement(unquoted) as? JsonObject }.getOrNull()
                            val hStr = obj?.get("hours")?.jsonPrimitive?.content
                            if (hStr != null) {
                                val hh = Rational.fromDecimalString(hStr, Rational.fromInt(8))
                                    .mulInt(2L).roundJs().toInt()
                                out.add(AttendanceEntity(projectId = pid, id = rowId, date = date, userId = uid, kind = "HOURS", halfHours = hh))
                            }
                        }
                    }
                }
            }
            return out
        }

        private fun readLegacyCategories(db: SupportSQLiteDatabase): List<CategoryEntity> {
            if (!tableExists(db, "categories")) return emptyList()
            val out = ArrayList<CategoryEntity>()
            db.query("SELECT * FROM categories").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val name = c.optStr("name") ?: continue
                    out.add(CategoryEntity(pid, id, name))
                }
            }
            return out
        }

        private fun readLegacyExpenses(db: SupportSQLiteDatabase, now: Long): List<ExpenseEntity> {
            if (!tableExists(db, "expenses")) return emptyList()
            val today = JalaliCalendar.todayGregIso()
            val out = ArrayList<ExpenseEntity>()
            db.query("SELECT * FROM expenses").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val created = c.optLong("createdAt") ?: now
                    out.add(
                        ExpenseEntity(
                            projectId = pid,
                            id = id,
                            date = normIso(c.optStr("date"), today),
                            description = (c.optStr("description") ?: "").take(200),
                            categoryId = c.optStr("categoryId")?.takeIf { it.isNotBlank() },
                            payerId = c.optStr("payerId")?.ifBlank { "shared" } ?: "shared",
                            amount = c.optMoney("amount"),
                            active = c.optBool("active", true),
                            createdAt = created,
                            updatedAt = c.optLong("updatedAt") ?: created,
                            voidedAt = c.optLong("voidedAt")
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyReceipts(db: SupportSQLiteDatabase, now: Long): List<ReceiptEntity> {
            if (!tableExists(db, "receipts")) return emptyList()
            val today = JalaliCalendar.todayGregIso()
            val out = ArrayList<ReceiptEntity>()
            db.query("SELECT * FROM receipts").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val df = normIso(c.optStr("dateFrom") ?: c.optStr("date"), today)
                    val dt = normIso(c.optStr("dateTo") ?: c.optStr("dateFrom") ?: c.optStr("date"), df)
                    val created = c.optLong("createdAt") ?: now
                    out.add(
                        ReceiptEntity(
                            projectId = pid,
                            id = id,
                            dateFrom = df,
                            dateTo = dt,
                            amount = c.optMoney("amount"),
                            description = (c.optStr("description") ?: "").take(200),
                            active = c.optBool("active", true),
                            createdAt = created,
                            updatedAt = c.optLong("updatedAt") ?: created,
                            voidedAt = c.optLong("voidedAt")
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyPayouts(db: SupportSQLiteDatabase, now: Long): List<PayoutEntity> {
            if (!tableExists(db, "payouts")) return emptyList()
            val today = JalaliCalendar.todayGregIso()
            val out = ArrayList<PayoutEntity>()
            db.query("SELECT * FROM payouts").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val created = c.optLong("createdAt") ?: now
                    out.add(
                        PayoutEntity(
                            projectId = pid,
                            id = id,
                            date = normIso(c.optStr("date"), today),
                            userId = c.optStr("userId") ?: "",
                            payerId = c.optStr("payerId")?.ifBlank { "shared" } ?: "shared",
                            payoutMode = c.optStr("payoutMode")?.takeIf { it in listOf("staff", "master_share", "master_job") } ?: "staff",
                            amount = c.optMoney("amount"),
                            description = (c.optStr("description") ?: "").take(200),
                            active = c.optBool("active", true),
                            createdAt = created,
                            updatedAt = c.optLong("updatedAt") ?: created,
                            voidedAt = c.optLong("voidedAt")
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyTransfers(db: SupportSQLiteDatabase, now: Long): List<TransferEntity> {
            if (!tableExists(db, "transfers")) return emptyList()
            val today = JalaliCalendar.todayGregIso()
            val out = ArrayList<TransferEntity>()
            db.query("SELECT * FROM transfers").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val created = c.optLong("createdAt") ?: now
                    out.add(
                        TransferEntity(
                            projectId = pid,
                            id = id,
                            date = normIso(c.optStr("date"), today),
                            fromId = c.optStr("fromId")?.takeIf { it.isNotBlank() },
                            toId = c.optStr("toId")?.takeIf { it.isNotBlank() },
                            amount = c.optMoney("amount"),
                            description = (c.optStr("description") ?: "").take(200),
                            kind = if (c.optStr("kind") == "advance") "advance" else "peer",
                            active = c.optBool("active", true),
                            createdAt = created,
                            updatedAt = c.optLong("updatedAt") ?: created,
                            voidedAt = c.optLong("voidedAt")
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyAdjustments(db: SupportSQLiteDatabase, now: Long): List<AdjustmentEntity> {
            if (!tableExists(db, "adjustments")) return emptyList()
            val today = JalaliCalendar.todayGregIso()
            val out = ArrayList<AdjustmentEntity>()
            db.query("SELECT * FROM adjustments").use { c ->
                while (c.moveToNext()) {
                    val pid = c.optStr("projectId") ?: continue
                    val id = c.optStr("id") ?: continue
                    val k = c.optStr("kind").let { if (it in listOf("bonus", "penalty", "assistance", "settle")) it!! else "bonus" }
                    val created = c.optLong("createdAt") ?: now
                    out.add(
                        AdjustmentEntity(
                            projectId = pid,
                            id = id,
                            date = normIso(c.optStr("date"), today),
                            userId = c.optStr("userId") ?: "",
                            kind = k,
                            amount = c.optMoney("amount"),
                            description = (c.optStr("description") ?: "").take(200),
                            active = c.optBool("active", true),
                            createdAt = created,
                            updatedAt = c.optLong("updatedAt") ?: created,
                            voidedAt = c.optLong("voidedAt")
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyAuditLog(db: SupportSQLiteDatabase, now: Long): List<AuditLogEntity> {
            if (!tableExists(db, "audit_log")) return emptyList()
            val out = ArrayList<AuditLogEntity>()
            db.query("SELECT * FROM audit_log").use { c ->
                while (c.moveToNext()) {
                    val id = c.optStr("id") ?: continue
                    val pid = c.optStr("projectId") ?: continue
                    out.add(
                        AuditLogEntity(
                            id = id,
                            projectId = pid,
                            entity = c.optStr("entity") ?: "unknown",
                            entityId = c.optStr("entityId") ?: "",
                            action = c.optStr("action") ?: "CREATE",
                            beforeJson = c.optStr("beforeJson"),
                            afterJson = c.optStr("afterJson"),
                            at = c.optLong("at") ?: now
                        )
                    )
                }
            }
            return out
        }

        private fun readLegacyAttachments(db: SupportSQLiteDatabase, now: Long): List<AttachmentEntity> {
            if (!tableExists(db, "attachments")) return emptyList()
            val out = ArrayList<AttachmentEntity>()
            db.query("SELECT * FROM attachments").use { c ->
                while (c.moveToNext()) {
                    val id = c.optStr("id") ?: continue
                    val pid = c.optStr("projectId") ?: continue
                    out.add(
                        AttachmentEntity(
                            id = id,
                            projectId = pid,
                            ownerType = c.optStr("ownerType") ?: "expense",
                            ownerId = c.optStr("ownerId") ?: "",
                            relativePath = c.optStr("relativePath") ?: "",
                            sha256 = c.optStr("sha256") ?: "",
                            mime = c.optStr("mime") ?: "image/jpeg",
                            size = c.optLong("size") ?: 0L,
                            createdAt = c.optLong("createdAt") ?: now
                        )
                    )
                }
            }
            return out
        }
    }
}
