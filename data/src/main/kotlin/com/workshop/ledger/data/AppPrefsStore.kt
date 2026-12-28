package com.workshop.ledger.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.workshop.ledger.domain.AppPrefs
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainHoliday
import com.workshop.ledger.domain.DomainOperator
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.TourState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * UI Preferences store backed by Jetpack DataStore (Preferences), matching Stayar v2 §3 & §6.
 * Persists PIN PBKDF2 hash, recovery code hash, stepped lockout state, operators, tour state,
 * custom holidays, accessibility flags, and workspace UI prefs.
 */
class AppPrefsStore private constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val ACTIVE_PROJECT_ID = stringPreferencesKey("activeProjectId")
        val THEME = stringPreferencesKey("theme")
        val SOUND_ENABLED = booleanPreferencesKey("sound")
        val VIBRATE_ENABLED = booleanPreferencesKey("vibrate")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboardingSeen")
        val ONBOARDING_CHAPTER = intPreferencesKey("questChapter")
        val PRE_TOUR_INTRO_SEEN = booleanPreferencesKey("preTourIntroSeen")
        val AUTO_BACKUP_INTERVAL_MIN = intPreferencesKey("autoBackupIntervalMin")
        val LAST_EXPORT = longPreferencesKey("lastExport")
        val NAG_UNTIL = longPreferencesKey("nagUntil")
        val PIN_SHA256 = stringPreferencesKey("pinSha256")
        val PIN_SALT_HEX = stringPreferencesKey("pinSaltHex")
        val PIN_PBKDF2_HEX = stringPreferencesKey("pinPbkdf2Hex")
        val PIN_RECOVERY_SHA256 = stringPreferencesKey("pinRecoverySha256")
        val PIN_FAILED_COUNT = intPreferencesKey("pinFailedCount")
        val PIN_LOCKED_UNTIL_MS = longPreferencesKey("pinLockedUntilMs")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometricEnabled")
        val SAF_TREE_URI = stringPreferencesKey("safAutoBackupTreeUri")
        val SAF_CADENCE = stringPreferencesKey("safBackupCadence")
        val LAST_SAF_BACKUP_AT = longPreferencesKey("lastSafAutoBackupAt")
        val LAST_SAF_BACKUP_ERR = stringPreferencesKey("lastSafAutoBackupError")

        // Stayar v2 preferences
        val SUN_MODE = stringPreferencesKey("sunMode")
        val OLED_MODE = booleanPreferencesKey("oledMode")
        val TEXT_SCALE_PCT = intPreferencesKey("textScalePct")
        val GLOVE_MODE = booleanPreferencesKey("gloveMode")
        val REDUCE_MOTION_OVERRIDE = stringPreferencesKey("reduceMotionOverride") // "true" | "false" | absent
        val DENSITY = stringPreferencesKey("density")
        val SOUND_VOLUME = intPreferencesKey("soundVolume")
        val CONFIDENTIAL = booleanPreferencesKey("confidential")
        val RECENT_PROJECT_IDS_JSON = stringPreferencesKey("recentProjectIdsJson")
        val OPERATORS_JSON = stringPreferencesKey("operatorsJson")
        val LAST_OPERATOR_ID = stringPreferencesKey("lastOperatorId")
        val TOUR_STATE_JSON = stringPreferencesKey("tourStateJson")
        val SEEN_TIPS_JSON = stringPreferencesKey("seenTipsJson")
        val LAST_BACKUP_AT = longPreferencesKey("lastBackupAt")
        val CUSTOM_HOLIDAYS_JSON = stringPreferencesKey("customHolidaysJson")
        val ATTENDANCE_VIEW_MODE = stringPreferencesKey("attendanceViewMode")
        val RAIL_EXPANDED = booleanPreferencesKey("railExpanded")
        val ACTIVE_NAV_ID = stringPreferencesKey("activeNavId")
        val DEFAULT_BASE_HALF_HOURS = intPreferencesKey("defaultBaseHalfHours")
        val DEFAULT_OVERTIME_FACTOR = stringPreferencesKey("defaultOvertimeFactor")
        val DEFAULT_ABSENT_PENALTY = stringPreferencesKey("defaultAbsentPenalty")
        val DEFAULT_PROFIT_BASIS = stringPreferencesKey("defaultProfitBasis")
        val PINNED_METRIC_IDS_JSON = stringPreferencesKey("pinnedMetricIdsJson")
        val PIN_AUTO_LOCK_MINUTES = intPreferencesKey("pinAutoLockMinutes")
        val PRE_SANDBOX_PROJECT_ID = stringPreferencesKey("preSandboxProjectId")
        val PLANNED_WORK_DAYS_JSON = stringPreferencesKey("plannedWorkDaysJson")
    }

    data class PinSetResult(val recoveryCode: String)
    data class PinVerifyResult(
        val success: Boolean,
        val failedCount: Int,
        val lockedRemainingMs: Long,
        val errorMessage: String? = null
    )

    val prefsFlow: Flow<AppPrefs> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p -> toAppPrefs(p) }
        .distinctUntilChanged()

    suspend fun getPrefs(): AppPrefs = prefsFlow.first()

    suspend fun compareAndSetActiveProjectId(expected: String, next: String): Boolean {
        var updated = false
        dataStore.edit { p ->
            if (p[Keys.ACTIVE_PROJECT_ID] == expected) {
                p[Keys.ACTIVE_PROJECT_ID] = next
                val curRecent = decodeList<String>(p[Keys.RECENT_PROJECT_IDS_JSON])
                p[Keys.RECENT_PROJECT_IDS_JSON] = json.encodeToString((listOf(next) + curRecent.filter { it != next }).take(5))
                updated = true
            }
        }
        return updated
    }

    suspend fun setActiveProjectId(projectId: String?) {
        dataStore.edit { p ->
            if (projectId.isNullOrBlank()) {
                p.remove(Keys.ACTIVE_PROJECT_ID)
            } else {
                p[Keys.ACTIVE_PROJECT_ID] = projectId
                val curRecent = decodeList<String>(p[Keys.RECENT_PROJECT_IDS_JSON])
                val updated = (listOf(projectId) + curRecent.filter { it != projectId }).take(5)
                p[Keys.RECENT_PROJECT_IDS_JSON] = json.encodeToString(updated)
            }
        }
    }

    suspend fun getPreSandboxProjectId(): String? = dataStore.data.first()[Keys.PRE_SANDBOX_PROJECT_ID]

    suspend fun setPreSandboxProjectId(projectId: String?) {
        dataStore.edit { p ->
            if (projectId.isNullOrBlank()) p.remove(Keys.PRE_SANDBOX_PROJECT_ID)
            else p[Keys.PRE_SANDBOX_PROJECT_ID] = projectId
        }
    }

    suspend fun setTheme(theme: String) {
        val clean = if (theme in listOf("system", "light", "dark")) theme else "light"
        dataStore.edit { it[Keys.THEME] = clean }
    }

    suspend fun setSunMode(mode: String) {
        val clean = if (mode in listOf("off", "on", "auto")) mode else "off"
        dataStore.edit { it[Keys.SUN_MODE] = clean }
    }

    suspend fun setOledMode(enabled: Boolean) {
        dataStore.edit { it[Keys.OLED_MODE] = enabled }
    }

    suspend fun setTextScalePct(pct: Int) {
        val clean = when (pct) {
            100, 115 -> pct
            else -> 130
        }
        dataStore.edit { it[Keys.TEXT_SCALE_PCT] = clean }
    }

    suspend fun setGloveMode(enabled: Boolean) {
        dataStore.edit { it[Keys.GLOVE_MODE] = enabled }
    }

    suspend fun setReduceMotionOverride(override: Boolean?) {
        dataStore.edit { p ->
            if (override == null) p.remove(Keys.REDUCE_MOTION_OVERRIDE)
            else p[Keys.REDUCE_MOTION_OVERRIDE] = override.toString()
        }
    }

    suspend fun setDensity(density: String) {
        val clean = if (density in listOf("S", "M", "L")) density else "M"
        dataStore.edit { it[Keys.DENSITY] = clean }
    }

    suspend fun setSoundVolume(vol: Int) {
        dataStore.edit { it[Keys.SOUND_VOLUME] = vol.coerceIn(1, 3) }
    }

    suspend fun setConfidential(enabled: Boolean) {
        dataStore.edit { it[Keys.CONFIDENTIAL] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrateEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VIBRATE_ENABLED] = enabled }
    }

    suspend fun setOnboardingState(completed: Boolean, chapter: Int) {
        dataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
            it[Keys.ONBOARDING_CHAPTER] = chapter.coerceIn(0, 12)
            if (completed) {
                it[Keys.PRE_TOUR_INTRO_SEEN] = true
            }
        }
    }

    suspend fun setPreTourIntroSeen(seen: Boolean) {
        dataStore.edit { it[Keys.PRE_TOUR_INTRO_SEEN] = seen }
    }

    suspend fun setTourState(state: TourState) {
        dataStore.edit {
            it[Keys.TOUR_STATE_JSON] = json.encodeToString(state)
            if (state.status == "done") {
                it[Keys.ONBOARDING_COMPLETED] = true
            }
            it[Keys.ONBOARDING_CHAPTER] = state.step.coerceIn(1, 12)
        }
    }

    suspend fun updateTourState(transform: (TourState) -> TourState): TourState {
        lateinit var result: TourState
        dataStore.edit { p ->
            val current = p[Keys.TOUR_STATE_JSON]?.let {
                runCatching { json.decodeFromString<TourState>(it) }.getOrNull()
            } ?: TourState(
                status = "never",
                step = (p[Keys.ONBOARDING_CHAPTER] ?: 1).coerceIn(1, 12)
            )
            val rawNext = transform(current)
            val next = rawNext.copy(
                step = rawNext.step.coerceIn(1, DomainConstants.OB_STEPS.size),
                missions = rawNext.missions.filter { it in 1..DomainConstants.OB_STEPS.size }.distinct().sorted()
            )
            p[Keys.TOUR_STATE_JSON] = json.encodeToString(next)
            if (next.status == "done") {
                p[Keys.ONBOARDING_COMPLETED] = true
            }
            p[Keys.ONBOARDING_CHAPTER] = next.step
            result = next
        }
        return result
    }

    suspend fun markTipSeen(tipId: String) {
        if (tipId.isBlank()) return
        dataStore.edit { p ->
            val cur = decodeList<String>(p[Keys.SEEN_TIPS_JSON])
            if (tipId !in cur) {
                p[Keys.SEEN_TIPS_JSON] = json.encodeToString(cur + tipId)
            }
        }
    }

    suspend fun setOperators(operators: List<DomainOperator>, activeOperatorId: String? = null) {
        val clean = operators.ifEmpty { listOf(DEFAULT_OPERATOR) }
        dataStore.edit { p ->
            p[Keys.OPERATORS_JSON] = json.encodeToString(clean)
            if (!activeOperatorId.isNullOrBlank() && clean.any { it.id == activeOperatorId }) {
                p[Keys.LAST_OPERATOR_ID] = activeOperatorId
            } else {
                val curLast = p[Keys.LAST_OPERATOR_ID]
                if (curLast.isNullOrBlank() || clean.none { it.id == curLast }) {
                    p[Keys.LAST_OPERATOR_ID] = clean.first().id
                }
            }
        }
    }

    suspend fun setLastOperatorId(operatorId: String) {
        if (operatorId.isBlank()) return
        dataStore.edit { it[Keys.LAST_OPERATOR_ID] = operatorId }
    }

    suspend fun setCustomHolidays(holidays: List<DomainHoliday>) {
        dataStore.edit { p ->
            p[Keys.CUSTOM_HOLIDAYS_JSON] = json.encodeToString(holidays.sortedBy { it.date })
        }
    }

    suspend fun setAttendanceViewMode(mode: String) {
        val clean = if (mode == "matrix") "matrix" else "cards"
        dataStore.edit { it[Keys.ATTENDANCE_VIEW_MODE] = clean }
    }

    suspend fun setRailExpanded(expanded: Boolean) {
        dataStore.edit { it[Keys.RAIL_EXPANDED] = expanded }
    }

    suspend fun setActiveNavId(navId: String) {
        if (navId.isNotBlank()) {
            dataStore.edit { it[Keys.ACTIVE_NAV_ID] = navId }
        }
    }

    suspend fun setCalcDefaults(
        baseHalfHours: Int,
        overtimeFactor: String,
        absentPenalty: String,
        profitBasis: String
    ) {
        dataStore.edit { p ->
            p[Keys.DEFAULT_BASE_HALF_HOURS] = baseHalfHours.coerceIn(
                DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
                DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
            )
            p[Keys.DEFAULT_OVERTIME_FACTOR] = overtimeFactor.ifBlank { "1" }
            p[Keys.DEFAULT_ABSENT_PENALTY] = absentPenalty.ifBlank { "0.5" }
            p[Keys.DEFAULT_PROFIT_BASIS] = if (profitBasis == "commitment") "commitment" else "cash"
        }
    }

    suspend fun setPinnedMetricIds(ids: List<String>) {
        dataStore.edit { p ->
            p[Keys.PINNED_METRIC_IDS_JSON] = json.encodeToString(ids.distinct().take(6))
        }
    }

    suspend fun setProjectPlannedWorkDays(projectId: String, days: Int?) {
        if (projectId.isBlank()) return
        dataStore.edit { p ->
            val current = decodeMap<String, Int>(p[Keys.PLANNED_WORK_DAYS_JSON]).toMutableMap()
            if (days == null || days <= 0) {
                current.remove(projectId)
            } else {
                current[projectId] = days.coerceIn(1, 3650)
            }
            p[Keys.PLANNED_WORK_DAYS_JSON] = json.encodeToString(current)
        }
    }

    suspend fun setPinAutoLockMinutes(minutes: Int) {
        val clean = if (minutes in listOf(0, 1, 5, 15)) minutes else 0
        dataStore.edit { it[Keys.PIN_AUTO_LOCK_MINUTES] = clean }
    }

    suspend fun setAutoBackupIntervalMin(minutes: Int) {
        dataStore.edit { it[Keys.AUTO_BACKUP_INTERVAL_MIN] = minutes.coerceAtLeast(1) }
    }

    suspend fun setLastExport(epochMillis: Long?) {
        dataStore.edit { p ->
            if (epochMillis == null) p.remove(Keys.LAST_EXPORT)
            else p[Keys.LAST_EXPORT] = epochMillis
        }
    }

    suspend fun setLastBackupAt(epochMillis: Long?) {
        dataStore.edit { p ->
            if (epochMillis == null) {
                p.remove(Keys.LAST_BACKUP_AT)
            } else {
                p[Keys.LAST_BACKUP_AT] = epochMillis
                p[Keys.LAST_EXPORT] = epochMillis
            }
        }
    }

    suspend fun setNagUntil(epochMillis: Long?) {
        dataStore.edit { p ->
            if (epochMillis == null) p.remove(Keys.NAG_UNTIL)
            else p[Keys.NAG_UNTIL] = epochMillis
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setPin(pin: String): PinSetResult? {
        if (pin.isBlank()) {
            clearPin()
            return null
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        val pbkdf = "v2$$PIN_PBKDF2_ITERATIONS$${hashPinPbkdf2(pin, salt, PIN_PBKDF2_ITERATIONS)}"
        val recovery = generateRecoveryCode()
        val recHash = hashRecoveryCode(recovery)
        dataStore.edit { p ->
            p.remove(Keys.PIN_SHA256)
            p[Keys.PIN_SALT_HEX] = salt
            p[Keys.PIN_PBKDF2_HEX] = pbkdf
            p[Keys.PIN_RECOVERY_SHA256] = recHash
            p[Keys.PIN_FAILED_COUNT] = 0
            p.remove(Keys.PIN_LOCKED_UNTIL_MS)
        }
        return PinSetResult(recovery)
    }

    suspend fun clearPin() {
        dataStore.edit { p ->
            p.remove(Keys.PIN_SHA256)
            p.remove(Keys.PIN_SALT_HEX)
            p.remove(Keys.PIN_PBKDF2_HEX)
            p.remove(Keys.PIN_RECOVERY_SHA256)
            p[Keys.PIN_FAILED_COUNT] = 0
            p.remove(Keys.PIN_LOCKED_UNTIL_MS)
        }
    }

    suspend fun verifyPin(pin: String): Boolean = verifyPinWithLockout(pin).success

    suspend fun verifyPinWithLockout(
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinVerifyResult {
        val prefs = dataStore.data.first()
        val pbkdf = prefs[Keys.PIN_PBKDF2_HEX]
        val salt = prefs[Keys.PIN_SALT_HEX]
        val legacySha = prefs[Keys.PIN_SHA256]
        if (pbkdf.isNullOrBlank() && legacySha.isNullOrBlank()) {
            return PinVerifyResult(success = true, failedCount = 0, lockedRemainingMs = 0L)
        }

        val lockedUntil = prefs[Keys.PIN_LOCKED_UNTIL_MS] ?: 0L
        if (lockedUntil > nowMillis) {
            val rem = lockedUntil - nowMillis
            return PinVerifyResult(
                success = false,
                failedCount = prefs[Keys.PIN_FAILED_COUNT] ?: 0,
                lockedRemainingMs = rem,
                errorMessage = DomainStrings.pinLocked(formatRemainingFa(rem))
            )
        }

        var needsUpgradeTo600k = false
        val matched = when {
            !pbkdf.isNullOrBlank() && !salt.isNullOrBlank() -> {
                if (pbkdf.startsWith("v2$")) {
                    val parts = pbkdf.split('$')
                    val iters = parts.getOrNull(1)?.toIntOrNull() ?: PIN_PBKDF2_ITERATIONS
                    val digest = parts.getOrNull(2).orEmpty()
                    hashPinPbkdf2(pin, salt, iters) == digest
                } else {
                    val ok = hashPinPbkdf2(pin, salt, LEGACY_PBKDF2_ITERATIONS) == pbkdf
                    if (ok) needsUpgradeTo600k = true
                    ok
                }
            }
            !legacySha.isNullOrBlank() -> {
                val ok = hashPinLegacy(pin) == legacySha
                if (ok) needsUpgradeTo600k = true
                ok
            }
            else -> false
        }

        if (matched) {
            val upgradedSalt = if (needsUpgradeTo600k) ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex() else null
            val upgradedHash = if (upgradedSalt != null) "v2$$PIN_PBKDF2_ITERATIONS$${hashPinPbkdf2(pin, upgradedSalt, PIN_PBKDF2_ITERATIONS)}" else null
            dataStore.edit { p ->
                p[Keys.PIN_FAILED_COUNT] = 0
                p.remove(Keys.PIN_LOCKED_UNTIL_MS)
                if (upgradedSalt != null && upgradedHash != null) {
                    p.remove(Keys.PIN_SHA256)
                    p[Keys.PIN_SALT_HEX] = upgradedSalt
                    p[Keys.PIN_PBKDF2_HEX] = upgradedHash
                }
            }
            return PinVerifyResult(success = true, failedCount = 0, lockedRemainingMs = 0L)
        }

        val nextFail = (prefs[Keys.PIN_FAILED_COUNT] ?: 0) + 1
        val lockoutMs = when {
            nextFail < 5 -> 0L
            nextFail == 5 -> 30_000L
            nextFail == 6 -> 60_000L
            nextFail == 7 -> 300_000L
            else -> 900_000L
        }
        val nextLockedUntil = if (lockoutMs > 0L) nowMillis + lockoutMs else 0L
        dataStore.edit { p ->
            p[Keys.PIN_FAILED_COUNT] = nextFail
            if (nextLockedUntil > 0L) p[Keys.PIN_LOCKED_UNTIL_MS] = nextLockedUntil
            else p.remove(Keys.PIN_LOCKED_UNTIL_MS)
        }
        val errMsg = if (lockoutMs > 0L) {
            DomainStrings.pinLocked(formatRemainingFa(lockoutMs))
        } else {
            "رمز نادرست است"
        }
        return PinVerifyResult(
            success = false,
            failedCount = nextFail,
            lockedRemainingMs = lockoutMs,
            errorMessage = errMsg
        )
    }

    suspend fun resetPinWithRecoveryCode(recoveryCode: String, newPin: String): Boolean {
        val prefs = dataStore.data.first()
        val storedHash = prefs[Keys.PIN_RECOVERY_SHA256] ?: return false
        val normalized = ExactMath.toEnDigits(recoveryCode).trim().uppercase().replace("-", "").replace(" ", "")
        if (hashRecoveryCode(normalized) != storedHash) return false
        if (newPin.isBlank()) {
            clearPin()
        } else {
            setPin(newPin)
        }
        return true
    }

    suspend fun setSafBackupConfig(treeUri: String?, cadence: String) {
        val cleanCadence = if (cadence in listOf("off", "daily", "weekly")) cadence else "off"
        dataStore.edit { p ->
            if (treeUri.isNullOrBlank()) p.remove(Keys.SAF_TREE_URI)
            else p[Keys.SAF_TREE_URI] = treeUri
            p[Keys.SAF_CADENCE] = cleanCadence
        }
    }

    suspend fun recordSafBackupResult(atMillis: Long, errorMsg: String?) {
        dataStore.edit { p ->
            p[Keys.LAST_SAF_BACKUP_AT] = atMillis
            if (errorMsg == null) p[Keys.LAST_BACKUP_AT] = atMillis
            if (errorMsg.isNullOrBlank()) p.remove(Keys.LAST_SAF_BACKUP_ERR)
            else p[Keys.LAST_SAF_BACKUP_ERR] = errorMsg
        }
    }

    suspend fun importLegacyJsonPrefs(rawKeyValues: Map<String, String>) {
        if (rawKeyValues.isEmpty()) return
        val parser = Json { ignoreUnknownKeys = true; isLenient = true }
        fun parsePrim(raw: String) = runCatching { parser.parseToJsonElement(raw).jsonPrimitive }.getOrNull()

        dataStore.edit { p ->
            rawKeyValues["activeProjectId"]?.let { v ->
                val s = parsePrim(v)?.content ?: v
                if (s.isNotBlank() && s != "null") p[Keys.ACTIVE_PROJECT_ID] = s
            }
            rawKeyValues["theme"]?.let { v ->
                val s = parsePrim(v)?.content ?: v
                if (s in listOf("system", "light", "dark")) p[Keys.THEME] = s
            }
            rawKeyValues["sound"]?.let { v ->
                parsePrim(v)?.booleanOrNull?.let { p[Keys.SOUND_ENABLED] = it }
            }
            rawKeyValues["vibrate"]?.let { v ->
                parsePrim(v)?.booleanOrNull?.let { p[Keys.VIBRATE_ENABLED] = it }
            }
            rawKeyValues["onboardingSeen"]?.let { v ->
                parsePrim(v)?.booleanOrNull?.let { p[Keys.ONBOARDING_COMPLETED] = it }
            }
            rawKeyValues["questChapter"]?.let { v ->
                parsePrim(v)?.intOrNull?.let { p[Keys.ONBOARDING_CHAPTER] = it.coerceIn(0, 12) }
            }
            rawKeyValues["autoBackupIntervalMin"]?.let { v ->
                parsePrim(v)?.intOrNull?.let { p[Keys.AUTO_BACKUP_INTERVAL_MIN] = it.coerceAtLeast(1) }
            }
            rawKeyValues["lastExport"]?.let { v ->
                parsePrim(v)?.longOrNull?.let {
                    p[Keys.LAST_EXPORT] = it
                    p[Keys.LAST_BACKUP_AT] = it
                }
            }
            rawKeyValues["nagUntil"]?.let { v ->
                parsePrim(v)?.longOrNull?.let { p[Keys.NAG_UNTIL] = it }
            }
            rawKeyValues["pinSha256"]?.let { v ->
                val s = parsePrim(v)?.content
                if (!s.isNullOrBlank() && s != "null") p[Keys.PIN_SHA256] = s
            }
            rawKeyValues["biometricEnabled"]?.let { v ->
                parsePrim(v)?.booleanOrNull?.let { p[Keys.BIOMETRIC_ENABLED] = it }
            }
        }
    }

    private inline fun <reified T> decodeList(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrElse { emptyList() }
    }

    private inline fun <reified K, reified V> decodeMap(raw: String?): Map<K, V> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<K, V>>(raw) }.getOrElse { emptyMap() }
    }

    private fun toAppPrefs(p: Preferences): AppPrefs {
        val operators = decodeList<DomainOperator>(p[Keys.OPERATORS_JSON]).ifEmpty { listOf(DEFAULT_OPERATOR) }
        val lastOp = p[Keys.LAST_OPERATOR_ID]?.takeIf { id -> operators.any { it.id == id } } ?: operators.first().id
        val tour = p[Keys.TOUR_STATE_JSON]?.let {
            runCatching { json.decodeFromString<TourState>(it) }.getOrNull()
        } ?: TourState(
            status = "never",
            step = (p[Keys.ONBOARDING_CHAPTER] ?: 1).coerceIn(1, 12)
        )
        val hasPin = !p[Keys.PIN_PBKDF2_HEX].isNullOrBlank() || !p[Keys.PIN_SHA256].isNullOrBlank()

        return AppPrefs(
            activeProjectId = p[Keys.ACTIVE_PROJECT_ID],
            theme = p[Keys.THEME] ?: "light",
            soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
            vibrateEnabled = p[Keys.VIBRATE_ENABLED] ?: true,
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: (tour.status == "done"),
            onboardingChapter = p[Keys.ONBOARDING_CHAPTER] ?: tour.step,
            preTourIntroSeen = p[Keys.PRE_TOUR_INTRO_SEEN] ?: (p[Keys.ONBOARDING_COMPLETED] ?: (tour.status == "done")),
            lastExport = p[Keys.LAST_EXPORT],
            nagUntil = p[Keys.NAG_UNTIL],
            autoBackupIntervalMin = p[Keys.AUTO_BACKUP_INTERVAL_MIN] ?: 15,
            hasPin = hasPin,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
            safAutoBackupTreeUri = p[Keys.SAF_TREE_URI],
            safBackupCadence = p[Keys.SAF_CADENCE] ?: "off",
            lastSafAutoBackupAt = p[Keys.LAST_SAF_BACKUP_AT],
            lastSafAutoBackupError = p[Keys.LAST_SAF_BACKUP_ERR],
            sunMode = p[Keys.SUN_MODE] ?: "off",
            oledMode = p[Keys.OLED_MODE] ?: false,
            textScalePct = p[Keys.TEXT_SCALE_PCT] ?: 130,
            gloveMode = p[Keys.GLOVE_MODE] ?: false,
            reduceMotionOverride = when (p[Keys.REDUCE_MOTION_OVERRIDE]) {
                "true" -> true
                "false" -> false
                else -> null
            },
            density = p[Keys.DENSITY] ?: "M",
            soundVolume = p[Keys.SOUND_VOLUME] ?: 1,
            confidential = p[Keys.CONFIDENTIAL] ?: false,
            recentProjectIds = decodeList(p[Keys.RECENT_PROJECT_IDS_JSON]),
            operators = operators,
            lastOperatorId = lastOp,
            tourState = tour,
            seenTips = decodeList(p[Keys.SEEN_TIPS_JSON]),
            lastBackupAt = p[Keys.LAST_BACKUP_AT] ?: p[Keys.LAST_EXPORT],
            pinFailedCount = p[Keys.PIN_FAILED_COUNT] ?: 0,
            pinLockedUntilMs = p[Keys.PIN_LOCKED_UNTIL_MS],
            customHolidays = decodeList(p[Keys.CUSTOM_HOLIDAYS_JSON]),
            attendanceViewMode = p[Keys.ATTENDANCE_VIEW_MODE] ?: "cards",
            railExpanded = p[Keys.RAIL_EXPANDED] ?: true,
            activeNavId = p[Keys.ACTIVE_NAV_ID] ?: "today",
            defaultBaseHalfHours = p[Keys.DEFAULT_BASE_HALF_HOURS] ?: DomainConstants.DEFAULT_BASE_HALF_HOURS,
            defaultOvertimeFactor = p[Keys.DEFAULT_OVERTIME_FACTOR] ?: "1",
            defaultAbsentPenalty = p[Keys.DEFAULT_ABSENT_PENALTY] ?: "0.5",
            defaultProfitBasis = p[Keys.DEFAULT_PROFIT_BASIS] ?: "cash",
            pinnedMetricIds = decodeList(p[Keys.PINNED_METRIC_IDS_JSON]),
            pinAutoLockMinutes = p[Keys.PIN_AUTO_LOCK_MINUTES] ?: 0,
            plannedWorkDaysByProject = decodeMap(p[Keys.PLANNED_WORK_DAYS_JSON])
        )
    }

    companion object {
        private const val DATASTORE_FILE_NAME = "stayar_prefs"
        private const val LEGACY_PBKDF2_ITERATIONS = 100_000
        private const val PIN_PBKDF2_ITERATIONS = 600_000
        private val DEFAULT_OPERATOR = DomainOperator("op_1", "شریک ۱", active = true, createdAt = 0L)
        private val registry = ConcurrentHashMap<String, AppPrefsStore>()

        fun getInstance(context: Context): AppPrefsStore {
            val file = context.applicationContext.preferencesDataStoreFile(DATASTORE_FILE_NAME)
            val key = file.canonicalPath
            return registry.getOrPut(key) {
                val ds = PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                    produceFile = { file }
                )
                AppPrefsStore(ds)
            }
        }

        internal fun createForTestFile(file: File): AppPrefsStore {
            val key = file.canonicalPath
            return registry.getOrPut(key) {
                val ds = PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                    produceFile = { file }
                )
                AppPrefsStore(ds)
            }
        }

        internal fun hashPinLegacy(pin: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest("stayar_pin:$pin".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        internal fun hashPinPbkdf2(
            pin: String,
            saltHex: String,
            iterations: Int = PIN_PBKDF2_ITERATIONS
        ): String {
            val salt = ByteArray(saltHex.length / 2) { i ->
                saltHex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
            val encoded = factory.generateSecret(spec).encoded
            spec.clearPassword()
            return encoded.toHex()
        }

        private fun generateRecoveryCode(): String {
            val chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
            val rng = SecureRandom()
            return buildString {
                repeat(12) {
                    append(chars[rng.nextInt(chars.length)])
                }
            }
        }

        internal fun hashRecoveryCode(cleanUpperCode: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest("stayar_rec:$cleanUpperCode".toByteArray(Charsets.UTF_8))
            return bytes.toHex()
        }

        private fun formatRemainingFa(ms: Long): String {
            val sec = ((ms + 999L) / 1000L).coerceAtLeast(1L)
            return if (sec < 60L) {
                "${ExactMath.toFaDigits(sec)} ثانیه"
            } else {
                val mins = (sec + 59L) / 60L
                "${ExactMath.toFaDigits(mins)} دقیقه"
            }
        }

        private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    }
}
