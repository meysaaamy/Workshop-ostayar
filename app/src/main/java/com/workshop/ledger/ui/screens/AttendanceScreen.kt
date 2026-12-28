package com.workshop.ledger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.JalaliCalendarDialog
import com.workshop.ledger.ui.components.PersonDetailSheet
import com.workshop.ledger.ui.components.ReceiptCardPreviewDialog
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarProgressRing
import com.workshop.ledger.ui.components.dashedBorder
import com.workshop.ledger.ui.components.rememberStayarPulseAlpha
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.export.StayarExportShareHelper
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarMotionEasing
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay
import com.workshop.ledger.ui.tour.StayarJitTip
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget
import java.math.BigInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun AttendanceScreen(
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    onNavigate: (NavKey) -> Unit,
    vm: StayarViewModel,
    preResolved: StayarEngine.ResolvedAttendance? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chromeState by vm.chromeState.collectAsStateWithLifecycle()
    val draftsState by vm.attendanceDraftsState.collectAsStateWithLifecycle()
    val celebrateUserId by vm.celebrateUserIdState.collectAsStateWithLifecycle()
    val customHolidays = chromeState.appPrefs.customHolidays
    val todayIso = remember { JalaliCalendar.todayGregIso() }
    val baseHalfHours = agg.project.baseHalfHours.coerceIn(
        DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
        DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
    )
    val computedResult = R

    var selectedDate by rememberSaveable(agg.project.id) { mutableStateOf(todayIso) }
    var dateSlideForward by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(chromeState.pendingAttendanceDateIso) {
        val pending = chromeState.pendingAttendanceDateIso
        if (!pending.isNullOrBlank() && JalaliCalendar.isValidGregIso(pending)) {
            dateSlideForward = pending >= selectedDate
            selectedDate = pending
            vm.consumePendingAttendanceDate()
        }
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val viewMode = chromeState.appPrefs.attendanceViewMode
    val draftChanges = draftsState.changes
    val draftNotes = draftsState.notes

    var expandedHourlyUserId by remember(agg.project.id, selectedDate) { mutableStateOf<String?>(null) }
    var matrixHourlyTarget by remember(agg.project.id) { mutableStateOf<Triple<String, String, Pair<String, Int>>?>(null) }
    var futurePendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var inspectUser by remember { mutableStateOf<DomainUser?>(null) }
    var receiptCardTarget by remember { mutableStateOf<DomainPayout?>(null) }

    var pendingCsvBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingCsvName by remember { mutableStateOf("stayar-attendance.csv") }
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val bytes = pendingCsvBytes
        pendingCsvBytes = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }.onSuccess {
                vm.showToast("خروجی اکسل / CSV حضور و غیاب ذخیره شد")
            }.onFailure {
                vm.showToast("ذخیره فایل ناموفق بود")
            }
        }
    }

    val overtimeRat = remember(agg.project.overtimeFactor) {
        Rational.fromDecimalString(agg.project.overtimeFactor.ifBlank { "1" }, Rational.ONE)
    }
    val absentPenRat = remember(agg.project.absentPenalty) {
        Rational.fromDecimalString(agg.project.absentPenalty.ifBlank { "0.5" }, Rational.HALF)
    }

    val activeUsers = remember(agg.users) {
        agg.users
            .filter { it.deletedAt == null && it.active }
            .sortedWith(
                compareBy<DomainUser> { DomainConstants.TYPE_ORDER[it.type] ?: 9 }
                    .thenBy { it.createdAt }
                    .thenBy { it.id }
            )
    }

    val resolvedSource = preResolved?.takeIf { !it.isRangeFiltered }
    val attLookup = remember(resolvedSource, agg.attendance) {
        val source = resolvedSource?.resolved
            ?: StayarEngine.resolveAttendance(agg.attendance, filterRange = false).resolved
        source.associateBy { "${it.date}|${it.userId}" }
    }

    fun effectiveEntryFor(dateIso: String, userId: String): Pair<String, Int>? {
        val draft = draftChanges[dateIso to userId]
        if (draft != null) {
            return if (draft.first == "CLEAR") null else draft
        }
        val saved = attLookup["$dateIso|$userId"] ?: return null
        return saved.kind to saved.halfHours
    }

    fun stageDraft(
        dateIso: String,
        userId: String,
        kind: String,
        halfHours: Int = baseHalfHours,
        note: String? = null
    ) {
        vm.stageAttendanceDraft(
            dateIso = dateIso,
            userId = userId,
            kind = kind,
            halfHours = halfHours,
            note = note,
            saved = attLookup["$dateIso|$userId"],
            baseHalfHours = baseHalfHours
        )
    }

    fun saveAllDrafts() {
        vm.commitAttendanceDrafts()
    }

    val matrixDates = remember(selectedDate) {
        (-6..0).map { offset -> JalaliCalendar.addDaysGregIso(selectedDate, offset) }
    }

    fun guardedWrite(dateIso: String, action: () -> Unit) {
        if (dateIso > todayIso) {
            futurePendingAction = action
        } else {
            action()
        }
    }

    fun cycleMatrixCell(dateIso: String, userId: String, userName: String) {
        val cur = effectiveEntryFor(dateIso, userId)
        val nextKind = when (cur?.first) {
            null -> "FULL"
            "FULL" -> "HALF"
            "HALF" -> "ABSENT"
            else -> "CLEAR"
        }
        guardedWrite(dateIso) {
            stageDraft(dateIso, userId, nextKind)
        }
    }

    val holidayInfo = remember(selectedDate, customHolidays) {
        com.workshop.ledger.domain.StayarDomainHelpers.OfficialHolidays.combinedHolidayInfo(
            selectedDate,
            customHolidays
        )
    }

    val baseHoursStr = remember(baseHalfHours) {
        Rational.of(BigInteger.valueOf(baseHalfHours.toLong()), ExactMath.B2).toDecimalString(1)
    }
    val halfHoursStr = remember(baseHalfHours) {
        Rational.of(BigInteger.valueOf(baseHalfHours.toLong()), BigInteger.valueOf(4)).toDecimalString(1)
    }
    val touchMin = a11y.minTouchTarget.coerceAtLeast(48.dp)

    var recordedTodayCount = 0
    var otTodayCount = 0
    for (u in activeUsers) {
        val eff = effectiveEntryFor(selectedDate, u.id)
        if (eff != null) {
            recordedTodayCount++
            if (eff.first == "HOURS" && eff.second > baseHalfHours) {
                otTodayCount++
            }
        }
    }
    val recordedPct = if (activeUsers.isNotEmpty()) {
        ((recordedTodayCount * 100f) / activeUsers.size).roundToInt().coerceIn(0, 100)
    } else {
        0
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Date Header Card (`.today-header--card` with level corner & blueprint ruler)
        item(key = "att_header_card") {
            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.LEVEL,
                showBlueprintRuler = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showDatePicker = true }
                            .padding(vertical = 2.dp)
                            .testTag("att_date_picker")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bgElev2,
                            border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.borderStrong),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = StayarIcons.CalendarBlank,
                                    contentDescription = null,
                                    tint = c.text,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            AnimatedContent(
                                targetState = selectedDate,
                                transitionSpec = { StayarMotion.rtlDateSlideTransition(a11y.reduceMotion, dateSlideForward) },
                                label = "att_date_slide"
                            ) { animDate ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = JalaliCalendar.formatJalaliVerbose(animDate),
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "ویرایش‌ها بین نمای کارت و ماتریس حفظ می‌شوند",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                        fontWeight = FontWeight.Medium,
                                        color = c.textDim,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                dateSlideForward = false
                                selectedDate = JalaliCalendar.addDaysGregIso(selectedDate, -1)
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = StayarIcons.ChevronRight,
                                contentDescription = "روز قبل",
                                tint = c.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        AnimatedVisibility(
                            visible = selectedDate != todayIso,
                            enter = StayarMotion.popEnter(a11y.reduceMotion),
                            exit = StayarMotion.popExit(a11y.reduceMotion)
                        ) {
                            Surface(
                                onClick = {
                                    dateSlideForward = todayIso > selectedDate
                                    selectedDate = todayIso
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev2,
                                border = BorderStroke(1.dp, c.borderStrong),
                                modifier = Modifier.heightIn(min = 32.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "امروز",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = c.text
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                dateSlideForward = true
                                selectedDate = JalaliCalendar.addDaysGregIso(selectedDate, 1)
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = StayarIcons.ChevronLeft,
                                contentDescription = "روز بعد",
                                tint = c.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !holidayInfo.second.isNullOrBlank(),
                    enter = StayarMotion.sectionEnter(a11y.reduceMotion),
                    exit = StayarMotion.sectionExit(a11y.reduceMotion)
                ) {
                    val bannerText = when (holidayInfo.first) {
                        "جمعه" -> "تعطیل پایان هفته: جمعه"
                        else -> "تعطیل (${holidayInfo.first}): ${holidayInfo.second}"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = c.debitTint,
                        border = BorderStroke(1.dp, c.debit.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.debit,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 2. Attendance Summary Strip (`.att-summary-strip`)
        item(key = "att_summary_strip") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = c.bgElev,
                border = BorderStroke(a11y.cardBorderWidth, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        StayarProgressRing(
                            progress = recordedPct / 100f,
                            size = 42.dp,
                            strokeWidth = 4.dp,
                            centerLabel = "${ExactMath.toFaDigits(recordedPct)}٪"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            StayarCounterRoll(value = recordedTodayCount) { countVal ->
                                Text(
                                    text = "${ExactMath.toFaDigits(countVal)} از ${ExactMath.toFaDigits(activeUsers.size)} نفر ثبت شده",
                                    style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    color = c.text
                                )
                            }
                            Text(
                                text = "بازه ۷ روزه · ${if (otTodayCount > 0) "${ExactMath.toFaDigits(otTodayCount)} اضافه‌کاری" else "بدون اضافه‌کاری"}",
                                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = c.textDim
                            )
                        }
                    }

                    Spacer(Modifier.size(8.dp))

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    runCatching { vm.backupOps.buildModuleCsvBytes("attendance") }
                                        .onSuccess { (fileName, bytes) ->
                                            pendingCsvBytes = bytes
                                            pendingCsvName = fileName
                                            runCatching { saveCsvLauncher.launch(fileName) }
                                                .onFailure {
                                                    pendingCsvBytes = null
                                                    runCatching {
                                                        val cached = StayarExportShareHelper.writeCacheFile(context, fileName, bytes)
                                                        StayarExportShareHelper.shareFile(context, cached, "text/csv", "خروجی حضور و غیاب (CSV)")
                                                    }.onFailure {
                                                        vm.showToast("خطا در آماده‌سازی خروجی CSV")
                                                    }
                                                }
                                        }
                                        .onFailure {
                                            vm.showToast("خطا در تولید خروجی حضور و غیاب")
                                        }
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev,
                            border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.borderStrong),
                            modifier = Modifier.heightIn(min = 34.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Download,
                                    contentDescription = null,
                                    tint = c.text,
                                    modifier = Modifier.size(13.5.dp)
                                )
                                Text(
                                    text = "خروجی اکسل / CSV",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.text,
                                    maxLines = 1
                                )
                            }
                        }

                        if (agg.project.locked) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.warnTint,
                                border = BorderStroke(1.dp, c.warnBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = StayarIcons.Lock,
                                        contentDescription = null,
                                        tint = c.warn,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "قفل",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = c.warn
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.creditTint,
                                border = BorderStroke(1.dp, c.creditBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = StayarIcons.SpiritLevel,
                                        contentDescription = null,
                                        tint = c.credit,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "تراز روزانه",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = c.credit
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Sliding 2-Tab Segmented Control (`.seg-2.seg-sliding`)
        item(key = "att_view_tabs") {
            val cardsActive = viewMode == "cards"
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = c.bgElev2,
                border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .tourTarget(TourTargets.ATT_VIEW_SWITCH)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val cardsBg by animateColorAsState(
                        targetValue = if (cardsActive) c.primaryBg else Color.Transparent,
                        animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                        label = "att_tab_cards_bg"
                    )
                    val matrixBg by animateColorAsState(
                        targetValue = if (!cardsActive) c.primaryBg else Color.Transparent,
                        animationSpec = if (a11y.reduceMotion) snap() else tween(200, easing = StayarMotionEasing),
                        label = "att_tab_matrix_bg"
                    )

                    Surface(
                        onClick = { vm.setAttendanceViewMode("cards") },
                        shape = RoundedCornerShape(8.dp),
                        color = cardsBg,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("att_mode_cards")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = StayarIcons.Cards,
                                contentDescription = null,
                                tint = if (cardsActive) c.primaryInk else c.text,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = "نمای کارت‌های افراد",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (cardsActive) c.primaryInk else c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { vm.setAttendanceViewMode("matrix") },
                        shape = RoundedCornerShape(8.dp),
                        color = matrixBg,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                            .testTag("att_mode_matrix")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = StayarIcons.Grid,
                                contentDescription = null,
                                tint = if (!cardsActive) c.primaryInk else c.text,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = "نمای ماتریس روز × فرد",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (!cardsActive) c.primaryInk else c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 4. Unsaved Shared Drafts Bar (`.draft-sticky-bar`)
        if (draftChanges.isNotEmpty()) {
            item(key = "att_draft_bar") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.warnTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                        .dashedBorder(1.dp, c.lineDraft, 10.dp, dashLength = 4.dp, gapLength = 3.dp)
                        .testTag("att_draft_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Edit,
                                contentDescription = null,
                                tint = c.text,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ویرایش‌های ذخیره‌نشده: ${ExactMath.toFaDigits(draftChanges.size)}",
                                style = NumericTextStyle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { vm.clearAttendanceDrafts() },
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev,
                                border = BorderStroke(1.dp, c.borderStrong),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "لغو",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = c.text
                                    )
                                }
                            }
                            Surface(
                                onClick = { saveAllDrafts() },
                                shape = RoundedCornerShape(10.dp),
                                color = c.primaryBg,
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("att_save_drafts_btn")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "ذخیره",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = c.primaryInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Cards or Matrix Body
        if (viewMode == "cards") {
            if (activeUsers.isEmpty()) {
                item(key = "att_empty_users") {
                    StayarCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(stayarAnimatedItem(a11y.reduceMotion))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("کاربر فعالی برای ثبت حضور وجود ندارد.", color = c.textDim)
                            Button(
                                onClick = { onNavigate(NavKey.USERS) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                                modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                            ) {
                                Text("افزودن کاربر", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                val unrecordedUsers = activeUsers.filter { effectiveEntryFor(selectedDate, it.id) == null }
                val recordedUsers = activeUsers.filter { effectiveEntryFor(selectedDate, it.id) != null }
                val firstTourAttUserId = unrecordedUsers.firstOrNull()?.id ?: recordedUsers.firstOrNull()?.id

                if (unrecordedUsers.isEmpty()) {
                    item(key = "att_all_recorded_banner") {
                        val pulseAlpha = rememberStayarPulseAlpha(enabled = true, minAlpha = 0.58f, maxAlpha = 1f, durationMs = 1700)
                        StayarCard(
                            borderColor = c.creditBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(stayarAnimatedItem(a11y.reduceMotion))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = c.credit,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .graphicsLayer { alpha = pulseAlpha }
                                )
                                Column {
                                    Text(
                                        text = "حضور همه پرسنل این روز ثبت شد",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = c.credit
                                    )
                                    Text(
                                        text = "برای ویرایش وضعیت هر نفر، گزینه روی کارت او را لمس کنید.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textDim
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (recordedUsers.isNotEmpty()) {
                        item(key = "hdr_unrecorded_att") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(stayarAnimatedItem(a11y.reduceMotion))
                                    .padding(top = 4.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(c.warn)
                                    )
                                    Icon(
                                        imageVector = StayarIcons.AccessTime,
                                        contentDescription = null,
                                        tint = c.textDim,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "ثبت‌نشده",
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = c.textDim
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.bgElev2,
                                    border = BorderStroke(1.dp, c.border)
                                ) {
                                    StayarCounterRoll(value = unrecordedUsers.size) { countVal ->
                                        Text(
                                            text = "${ExactMath.toFaDigits(countVal)} نفر",
                                            style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            color = c.text,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(unrecordedUsers, key = { it.id }) { u ->
                        val eff = effectiveEntryFor(selectedDate, u.id)
                        val isDraft = draftChanges.containsKey(selectedDate to u.id)
                        val isHourlyExpanded = expandedHourlyUserId == u.id
                        val savedNote = attLookup["$selectedDate|${u.id}"]?.note.orEmpty()
                        val curNote = draftNotes[selectedDate to u.id] ?: savedNote
                        val curAtt = eff?.let {
                            DomainAttendance(
                                projectId = agg.project.id,
                                date = selectedDate,
                                userId = u.id,
                                kind = it.first,
                                halfHours = it.second,
                                note = curNote.ifBlank { null }
                            )
                        }
                        val userWages = remember(agg.wages, u.id) { agg.wages.filter { it.userId == u.id } }
                        val curRate = if (u.type != "master") StayarEngine.wageRateFor(userWages, selectedDate) else 0L
                        Box(modifier = stayarAnimatedItem(a11y.reduceMotion)) {
                            StayarAttendancePersonCard(
                                user = u,
                                cur = curAtt,
                                effectiveDailyWage = curRate,
                                baseHalfHours = baseHalfHours,
                                baseHoursStr = baseHoursStr,
                                halfHoursStr = halfHoursStr,
                                absentPenaltyStr = agg.project.absentPenalty,
                                overtimeRat = overtimeRat,
                                absentPenRat = absentPenRat,
                                isHourlyExpanded = isHourlyExpanded,
                                isCelebrating = celebrateUserId == u.id && !a11y.reduceMotion,
                                isDraft = isDraft,
                                useDraftMode = true,
                                quickBtnMinHeight = touchMin,
                                personNameTourKey = if (u.id == firstTourAttUserId) TourTargets.OPEN_PERSON else null,
                                absentCustomTourKey = if (u.id == firstTourAttUserId) TourTargets.ATT_ABSENT_OR_CUSTOM else null,
                                onToggleHourly = { expand -> expandedHourlyUserId = if (expand) u.id else null },
                                onSelectPresent = {
                                    expandedHourlyUserId = null
                                    val alreadyPresent = eff != null && (eff.first == "FULL" || (eff.first == "HOURS" && eff.second == baseHalfHours))
                                    guardedWrite(selectedDate) {
                                        stageDraft(selectedDate, u.id, if (alreadyPresent) "CLEAR" else "FULL")
                                    }
                                },
                                onSelectAbsent = {
                                    expandedHourlyUserId = null
                                    val alreadyAbsent = eff?.first == "ABSENT"
                                    guardedWrite(selectedDate) {
                                        stageDraft(selectedDate, u.id, if (alreadyAbsent) "CLEAR" else "ABSENT")
                                    }
                                },
                                onSaveHourly = { hh, note ->
                                    expandedHourlyUserId = null
                                    val saveKind = if (hh == 0) "ABSENT" else "HOURS"
                                    guardedWrite(selectedDate) {
                                        stageDraft(selectedDate, u.id, saveKind, hh, note = note)
                                    }
                                },
                                onInspectUser = {
                                    vm.recordTutorialSignal("person_detail_opened")
                                    inspectUser = u
                                }
                            )
                        }
                    }
                }

                if (recordedUsers.isNotEmpty()) {
                    item(key = "hdr_recorded_att") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(stayarAnimatedItem(a11y.reduceMotion))
                                .padding(top = 8.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.CalendarCheck,
                                    contentDescription = null,
                                    tint = c.textDim,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "ثبت‌شده",
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = c.textDim
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.creditTint,
                                border = BorderStroke(1.dp, c.creditBorder)
                            ) {
                                StayarCounterRoll(value = recordedUsers.size) { countVal ->
                                    Text(
                                        text = "${ExactMath.toFaDigits(countVal)} نفر",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = c.credit,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    items(recordedUsers, key = { it.id }) { u ->
                        val eff = effectiveEntryFor(selectedDate, u.id)
                        val isDraft = draftChanges.containsKey(selectedDate to u.id)
                        val isHourlyExpanded = expandedHourlyUserId == u.id
                        val savedNote = attLookup["$selectedDate|${u.id}"]?.note.orEmpty()
                        val curNote = draftNotes[selectedDate to u.id] ?: savedNote
                        val curAtt = eff?.let {
                            DomainAttendance(
                                projectId = agg.project.id,
                                date = selectedDate,
                                userId = u.id,
                                kind = it.first,
                                halfHours = it.second,
                                note = curNote.ifBlank { null }
                            )
                        }
                        val userWages = remember(agg.wages, u.id) { agg.wages.filter { it.userId == u.id } }
                        val curRate = if (u.type != "master") StayarEngine.wageRateFor(userWages, selectedDate) else 0L
                        Box(modifier = stayarAnimatedItem(a11y.reduceMotion)) {
                            StayarAttendancePersonCard(
                                user = u,
                                cur = curAtt,
                                effectiveDailyWage = curRate,
                                baseHalfHours = baseHalfHours,
                                baseHoursStr = baseHoursStr,
                                halfHoursStr = halfHoursStr,
                                absentPenaltyStr = agg.project.absentPenalty,
                                overtimeRat = overtimeRat,
                                absentPenRat = absentPenRat,
                                isHourlyExpanded = isHourlyExpanded,
                                isCelebrating = celebrateUserId == u.id && !a11y.reduceMotion,
                                isDraft = isDraft,
                                useDraftMode = true,
                                quickBtnMinHeight = touchMin,
                                personNameTourKey = if (u.id == firstTourAttUserId) TourTargets.OPEN_PERSON else null,
                                absentCustomTourKey = if (u.id == firstTourAttUserId) TourTargets.ATT_ABSENT_OR_CUSTOM else null,
                                onToggleHourly = { expand -> expandedHourlyUserId = if (expand) u.id else null },
                                onSelectPresent = {
                                    expandedHourlyUserId = null
                                    val alreadyPresent = eff != null && (eff.first == "FULL" || (eff.first == "HOURS" && eff.second == baseHalfHours))
                                    guardedWrite(selectedDate) {
                                        stageDraft(selectedDate, u.id, if (alreadyPresent) "CLEAR" else "FULL")
                                    }
                                },
                                onSelectAbsent = {
                                    expandedHourlyUserId = null
                                    val alreadyAbsent = eff?.first == "ABSENT"
                                    guardedWrite(selectedDate) {
                                        stageDraft(selectedDate, u.id, if (alreadyAbsent) "CLEAR" else "ABSENT")
                                    }
                                },
                                onSaveHourly = { hh, note ->
                                    expandedHourlyUserId = null
                                    val saveKind = if (hh == 0) "ABSENT" else "HOURS"
                                    guardedWrite(selectedDate) {
                                        stageDraft(selectedDate, u.id, saveKind, hh, note = note)
                                    }
                                },
                                onInspectUser = {
                                    vm.recordTutorialSignal("person_detail_opened")
                                    inspectUser = u
                                }
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "att_matrix_jit_tip") {
                val tourState by vm.tourState.collectAsStateWithLifecycle()
                StayarJitTip(
                    tipId = "att_matrix_tip",
                    text = "در نمای ماتریس، هر خانه را برای تغییر سریع لمس کنید یا نگه دارید؛ ویرایش‌های ذخیره‌نشده بین کارت‌ها و ماتریس حفظ می‌شوند.",
                    tourActive = tourState.isTourActive,
                    seenTips = chromeState.appPrefs.seenTips,
                    onDismiss = { vm.markTipSeen(it) }
                )
            }
            item(key = "att_matrix_card") {
                Box(
                    modifier = stayarAnimatedItem(a11y.reduceMotion)
                        .stayarStaggerAppear(key = "att_matrix_view", index = 0)
                ) {
                    AttendanceMatrixCard(
                        activeUsers = activeUsers,
                        matrixDates = matrixDates,
                        effectiveEntryFor = ::effectiveEntryFor,
                        draftKeys = draftChanges.keys,
                        customHolidays = customHolidays,
                        hourlyTarget = matrixHourlyTarget,
                        initialHourlyNote = matrixHourlyTarget?.let { (uid, _, pair) ->
                            draftNotes[pair.first to uid] ?: attLookup["${pair.first}|$uid"]?.note.orEmpty()
                        }.orEmpty(),
                        overtimeFactor = overtimeRat,
                        absentPenalty = absentPenRat,
                        baseHalfHours = baseHalfHours,
                        onCycleCell = { d, uid, uname -> cycleMatrixCell(d, uid, uname) },
                        onOpenHourlyInline = { uid, uname, d, hh ->
                            val next = Triple(uid, uname, d to hh)
                            matrixHourlyTarget = if (matrixHourlyTarget?.first == uid && matrixHourlyTarget?.third?.first == d) null else next
                        },
                        onDismissHourlyInline = { matrixHourlyTarget = null },
                        onSaveHourlyInline = { uid, dateIso, hh, note ->
                            matrixHourlyTarget = null
                            val saveKind = if (hh == 0) "ABSENT" else "HOURS"
                            guardedWrite(dateIso) {
                                stageDraft(dateIso, uid, saveKind, hh, note = note)
                            }
                        },
                        onInspectUser = { u ->
                            vm.recordTutorialSignal("person_detail_opened")
                            inspectUser = u
                        }
                    )
                }
            }
        }
    }

    RegisterTourModalOverlay(
        active = showDatePicker ||
            futurePendingAction != null ||
            inspectUser != null ||
            receiptCardTarget != null
    )

    if (showDatePicker) {
        JalaliCalendarDialog(
            initialValue = selectedDate,
            allowEmpty = false,
            customHolidays = customHolidays,
            onDismiss = { showDatePicker = false },
            onSelect = { pickedIso ->
                dateSlideForward = pickedIso >= selectedDate
                selectedDate = pickedIso
                showDatePicker = false
            }
        )
    }

    futurePendingAction?.let { pending ->
        ConfirmDialog(
            title = "ثبت حضور در تاریخ آینده",
            message = "تاریخ انتخابی بعد از امروز است. آیا از ثبت حضور برای تاریخ آینده اطمینان دارید؟",
            confirmText = "بله، ثبت شود",
            onCancel = { futurePendingAction = null },
            onConfirm = {
                futurePendingAction = null
                pending()
            }
        )
    }

    inspectUser?.let { u ->
        PersonDetailSheet(
            user = u,
            agg = agg,
            result = computedResult,
            onDismiss = { inspectUser = null },
            onQuickPayout = {
                inspectUser = null
                onNavigate(NavKey.PAYOUTS)
            },
            onQuickAdvance = {
                inspectUser = null
                onNavigate(NavKey.PAYOUTS)
            },
            onPrintReceiptCard = { payout ->
                inspectUser = null
                vm.recordTutorialSignal("receipt_card_opened")
                receiptCardTarget = payout
            },
            onExportStatement = {
                inspectUser = null
                onNavigate(NavKey.REPORTS)
            }
        )
    }

    receiptCardTarget?.let { p ->
        ReceiptCardPreviewDialog(
            payout = p,
            agg = agg,
            result = computedResult,
            onDismiss = { receiptCardTarget = null }
        )
    }
}
