package com.workshop.ledger.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.workshop.ledger.ui.icons.StayarCheckbox
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.workshop.ledger.domain.DateRangeFilter
import com.workshop.ledger.domain.DomainAttendance
import com.workshop.ledger.domain.DomainConstants
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.Rational
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.FirstLaunchChooserBanner
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.JalaliCalendarDialog
import com.workshop.ledger.ui.components.PersonDetailSheet
import com.workshop.ledger.ui.components.ReceiptCardPreviewDialog
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarCounterRoll
import com.workshop.ledger.ui.components.StayarEmptyState
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.WorkshopIllustKind
import com.workshop.ledger.ui.components.rememberStayarPulseAlpha
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay
import com.workshop.ledger.ui.tour.StayarTourChecklistCard
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget
import java.math.BigInteger

private data class UnrecordedRoleGroup(
    val type: String,
    val label: String,
    val dotColor: Color,
    val icon: ImageVector,
    val users: List<DomainUser>
)

@Composable
fun TodayScreen(
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    isExpandedWidth: Boolean,
    onNavigate: (NavKey) -> Unit,
    vm: StayarViewModel,
    preResolved: StayarEngine.ResolvedAttendance? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val chromeState by vm.chromeState.collectAsStateWithLifecycle()
    val tourState by vm.tourState.collectAsStateWithLifecycle()
    val celebrateUserId by vm.celebrateUserIdState.collectAsStateWithLifecycle()
    val todayIso = remember { JalaliCalendar.todayGregIso() }
    var selectedDateIso by rememberSaveable(agg.project.id) { mutableStateOf(todayIso) }
    var dateSlideForward by remember(agg.project.id) { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    val isPastDay = selectedDateIso < todayIso
    val selectedHolidayInfo = remember(selectedDateIso, chromeState.appPrefs.customHolidays) {
        com.workshop.ledger.domain.StayarDomainHelpers.OfficialHolidays.combinedHolidayInfo(
            selectedDateIso,
            chromeState.appPrefs.customHolidays
        )
    }
    val yesterdayIso = remember(selectedDateIso) { JalaliCalendar.addDaysGregIso(selectedDateIso, -1) }
    val baseHalfHours = agg.project.baseHalfHours.coerceIn(
        DomainConstants.ParamBounds.MIN_BASE_HALF_HOURS,
        DomainConstants.ParamBounds.MAX_BASE_HALF_HOURS
    )
    val baseHoursStr = remember(baseHalfHours) {
        Rational.of(BigInteger.valueOf(baseHalfHours.toLong()), ExactMath.B2).toDecimalString(1)
    }
    val halfHoursStr = remember(baseHalfHours) {
        Rational.of(BigInteger.valueOf(baseHalfHours.toLong()), BigInteger.valueOf(4)).toDecimalString(1)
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
    val todayAttMap = remember(resolvedSource, agg.attendance, selectedDateIso) {
        if (resolvedSource != null) {
            resolvedSource.resolved.filter { it.date == selectedDateIso }.associateBy { it.userId }
        } else {
            StayarEngine.resolveAttendance(
                agg.attendance,
                DateRangeFilter(selectedDateIso, selectedDateIso),
                filterRange = true
            ).resolved.associateBy { it.userId }
        }
    }

    val yesterdayAttMap = remember(resolvedSource, agg.attendance, yesterdayIso) {
        if (resolvedSource != null) {
            resolvedSource.resolved.filter { it.date == yesterdayIso }.associateBy { it.userId }
        } else {
            StayarEngine.resolveAttendance(
                agg.attendance,
                DateRangeFilter(yesterdayIso, yesterdayIso),
                filterRange = true
            ).resolved.associateBy { it.userId }
        }
    }

    val todaySummary = remember(agg.project, agg.users, agg.expenses, agg.attendance, selectedDateIso, resolvedSource) {
        StayarDerived.todaySummary(agg, todayIso = selectedDateIso, preResolved = resolvedSource)
    }

    val overtimeRat = remember(agg.project.overtimeFactor) {
        Rational.fromDecimalString(agg.project.overtimeFactor.ifBlank { "1" }, Rational.ONE)
    }
    val absentPenRat = remember(agg.project.absentPenalty) {
        Rational.fromDecimalString(agg.project.absentPenalty.ifBlank { "0.5" }, Rational.HALF)
    }

    val cashRes = remember(agg.project, agg.users, agg.receipts, agg.expenses, agg.payouts, agg.transfers, agg.adjustments, selectedDateIso) {
        StayarDerived.cashBalance(agg, asOfIso = selectedDateIso)
    }
    val cashBalance = cashRes.balance
    val cashInRatioPct = remember(cashRes) {
        val totalIn = cashRes.inflowReceipts + cashRes.inflowMasterSettle
        val totalOut = cashRes.outflowSharedExp +
            cashRes.outflowPay +
            cashRes.outflowMasterShareShared +
            cashRes.outflowMasterJobShared +
            cashRes.outflowAdvance +
            cashRes.outflowAssistance
        val denom = totalIn + totalOut
        if (denom > 0L) ((totalIn * 100L) / denom).toInt().coerceIn(6, 94) else 50
    }
    val todayExpCount = remember(agg.expenses, selectedDateIso) {
        agg.expenses.count { it.voidedAt == null && it.active && it.date == selectedDateIso }
    }
    val unrecordedUsers = remember(activeUsers, todayAttMap) {
        activeUsers.filter { !todayAttMap.containsKey(it.id) }
    }
    val recordedUsers = remember(activeUsers, todayAttMap) {
        activeUsers.filter { todayAttMap.containsKey(it.id) }
    }
    val groupedUnrecorded = remember(unrecordedUsers, c.roleMaster, c.roleApprentice, c.roleCustom) {
        listOf(
            Triple("master", "اوستا", c.roleMaster to StayarIcons.Helmet),
            Triple("apprentice", "شاگرد", c.roleApprentice to StayarIcons.Wrench),
            Triple("custom", "سایر", c.roleCustom to StayarIcons.BadgeCustom)
        ).mapNotNull { (type, label, visual) ->
            val users = unrecordedUsers.filter { u ->
                if (type == "custom") u.type != "master" && u.type != "apprentice" else u.type == type
            }
            if (users.isEmpty()) null
            else UnrecordedRoleGroup(
                type = type,
                label = label,
                dotColor = visual.first,
                icon = visual.second,
                users = users
            )
        }
    }

    var expandedHourlyUserId by remember(agg.project.id) { mutableStateOf<String?>(null) }
    var confirmMarkAll by remember { mutableStateOf(false) }
    var copyYesterdayOpen by remember { mutableStateOf(false) }
    var inspectUser by remember { mutableStateOf<DomainUser?>(null) }
    var receiptCardTarget by remember { mutableStateOf<DomainPayout?>(null) }
    var activeKpiSheet by remember { mutableStateOf<String?>(null) } // "cashbox" | "attendance" | "expenses"
    var kpiInfoDialogOpen by remember { mutableStateOf(false) }

    val quickBtnMinHeight = a11y.minTouchTarget.coerceAtLeast(48.dp)

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(a11y.itemSpacing + 4.dp)
    ) {
        // 1. Today Date Header Card (`.today-header--card` with plumb corner & blueprint ruler)
        item(key = "today_header_card") {
            StayarCard(
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.PLUMB,
                showBlueprintRuler = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_header_card")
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
                            .testTag("today_date_button")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bgElev2,
                            border = BorderStroke(if (c.isSunMode) 1.5.dp else 1.dp, c.borderStrong),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (unrecordedUsers.isEmpty() && activeUsers.isNotEmpty()) {
                                        StayarIcons.Calendar
                                    } else {
                                        StayarIcons.CalendarBlank
                                    },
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
                                targetState = selectedDateIso,
                                transitionSpec = { StayarMotion.rtlDateSlideTransition(a11y.reduceMotion, dateSlideForward) },
                                label = "today_date_slide"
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
                                        text = "${JalaliCalendar.formatJalaliDisplay(animDate)} · ${agg.project.employer.orEmpty().ifBlank { agg.project.name }}",
                                        style = NumericTextStyle.copy(fontSize = 12.sp),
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
                                selectedDateIso = JalaliCalendar.addDaysGregIso(selectedDateIso, -1)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("today_date_prev")
                        ) {
                            Icon(
                                imageVector = StayarIcons.ChevronRight,
                                contentDescription = "روز قبل",
                                tint = c.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        AnimatedVisibility(
                            visible = selectedDateIso != todayIso,
                            enter = StayarMotion.popEnter(a11y.reduceMotion),
                            exit = StayarMotion.popExit(a11y.reduceMotion)
                        ) {
                            Surface(
                                onClick = {
                                    dateSlideForward = todayIso > selectedDateIso
                                    selectedDateIso = todayIso
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev2,
                                border = BorderStroke(1.dp, c.borderStrong),
                                modifier = Modifier
                                    .heightIn(min = 32.dp)
                                    .testTag("today_date_today")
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
                                selectedDateIso = JalaliCalendar.addDaysGregIso(selectedDateIso, 1)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("today_date_next")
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
                    visible = !selectedHolidayInfo.second.isNullOrBlank(),
                    enter = StayarMotion.sectionEnter(a11y.reduceMotion),
                    exit = StayarMotion.sectionExit(a11y.reduceMotion)
                ) {
                    val holidayText = when (selectedHolidayInfo.first) {
                        "جمعه" -> "تعطیل پایان هفته: جمعه"
                        else -> "تعطیل (${selectedHolidayInfo.first}): ${selectedHolidayInfo.second}"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = c.debitTint,
                        border = BorderStroke(1.dp, c.debit.copy(alpha = 0.38f))
                    ) {
                        Text(
                            text = holidayText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = c.debit,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // Conditional Locked / Past-day status banners
        if (agg.project.locked) {
            item(key = "today_locked_banner") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.warnTint,
                    border = BorderStroke(a11y.cardBorderWidth, c.warnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = StayarIcons.Lock,
                            contentDescription = null,
                            tint = c.warn,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "دوره قفل‌شده — برای ویرایش ابتدا دوره را از تنظیمات باز کنید.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                    }
                }
            }
        }

        if (isPastDay) {
            item(key = "today_past_banner") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.warnTint,
                    border = BorderStroke(a11y.cardBorderWidth, c.warnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(stayarAnimatedItem(a11y.reduceMotion))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = StayarIcons.Warning,
                                contentDescription = null,
                                tint = c.warn,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "در حال ویرایش روز گذشته",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.text
                            )
                        }
                        Surface(
                            onClick = {
                                dateSlideForward = todayIso > selectedDateIso
                                selectedDateIso = todayIso
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev,
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "بازگشت به امروز",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.text
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. First-Launch Welcome Banner (directly below Date Header Card)
        if (tourState.showFirstLaunchChooser && !tourState.isTourActive && !agg.project.isSandbox) {
            item(key = "today_welcome_banner") {
                FirstLaunchChooserBanner(
                    onStartSample = { vm.dismissFirstLaunchWithSample() },
                    onCreateEmpty = { vm.createEmptyFirstLaunchProject() },
                    onStartInteractiveTour = { vm.launchInteractiveTour() }
                )
            }
        }

        // 3. 1+2 Interactive KPI Grid (Cashbox Hero + Attendance & Expenses)
        item(key = "today_kpi_grid") {
            TodayKpiCards(
                R = R,
                todayIso = selectedDateIso,
                expToday = todaySummary.expToday,
                onNavigate = onNavigate,
                rowScope = isExpandedWidth,
                cashBalance = cashBalance,
                cashInRatioPct = cashInRatioPct,
                presentCount = todaySummary.present,
                totalActiveWorkers = todaySummary.people,
                unrecordedCount = unrecordedUsers.size,
                todayExpCount = todayExpCount,
                onOpenCashbox = { activeKpiSheet = "cashbox" },
                onOpenAttendance = { activeKpiSheet = "attendance" },
                onOpenExpenses = { activeKpiSheet = "expenses" },
                onInfoDialogVisibleChanged = { kpiInfoDialogOpen = it }
            )
        }

        if (!tourState.isTourActive && !tourState.showFirstLaunchChooser) {
            item(key = "today_tour_checklist") {
                StayarTourChecklistCard(
                    compactOnToday = true,
                    tourState = chromeState.appPrefs.tourState,
                    verifiedSteps = tourState.verifiedTourSteps,
                    onToggleCollapse = { vm.toggleChecklistCollapsed() },
                    onDismiss = { vm.setChecklistDismissed(true) },
                    onStartStep = { stepIdx -> vm.launchInteractiveTour(stepIdx) }
                )
            }
        }

        // 4. Bulk Actions Card (`.bulk-bar--card`)
        item(key = "today_bulk_bar") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = c.bgElev,
                border = BorderStroke(a11y.cardBorderWidth, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StayarGradientButton(
                        onClick = { confirmMarkAll = true },
                        enabled = !agg.project.locked && activeUsers.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .heightIn(min = 52.dp)
                            .tourTarget(TourTargets.BULK_MARK_ALL)
                            .testTag("today_mark_all_present")
                    ) {
                        Icon(
                            imageVector = StayarIcons.ClipboardCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "حاضر زدن همه (${ExactMath.toFaDigits(baseHoursStr)} ساعت)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (c.isDark) Color(0x290B0F19) else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                StayarCounterRoll(value = unrecordedUsers.size) { countVal ->
                                    Text(
                                        text = ExactMath.toFaDigits(countVal),
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = if (c.isSunMode) c.primaryInk else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    StayarChipButton(
                        onClick = { copyYesterdayOpen = true },
                        enabled = !agg.project.locked && yesterdayAttMap.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("today_copy_yesterday")
                    ) {
                        Icon(
                            imageVector = StayarIcons.ContentCopy,
                            contentDescription = null,
                            tint = c.text,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "کپی از دیروز",
                            color = c.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Empty Users CTA or Quick Attendance Cards
        if (activeUsers.isEmpty()) {
            item(key = "today_empty_users") {
                StayarEmptyState(
                    kind = WorkshopIllustKind.PLUMB,
                    title = "هیچ کاربر فعالی در کارگاه وجود ندارد.",
                    hint = "برای شروع حضور و غیاب روزانه، ابتدا افراد کارگاه را تعریف کنید.",
                    ctaLabel = "تعریف کاربران کارگاه",
                    onCtaClick = { onNavigate(NavKey.USERS) },
                    modifier = stayarAnimatedItem(a11y.reduceMotion)
                )
            }
        } else {
            val firstTourUserId = groupedUnrecorded.firstOrNull()?.users?.firstOrNull()?.id
                ?: recordedUsers.firstOrNull()?.id
            if (groupedUnrecorded.isEmpty()) {
                item(key = "all_recorded_banner") {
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
                                    text = "حضور همه پرسنل امروز ثبت شد",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.credit
                                )
                                Text(
                                    text = "برای ویرایش وضعیت هر نفر، دکمه روی کارت او را لمس کنید.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textDim
                                )
                            }
                        }
                    }
                }
            } else {
                groupedUnrecorded.forEach { group ->
                    item(key = "hdr_unrec_${group.type}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(stayarAnimatedItem(a11y.reduceMotion))
                                .padding(top = 6.dp, bottom = 2.dp),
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
                                        .background(if (c.isSunMode) c.text else group.dotColor)
                                )
                                Icon(
                                    imageVector = group.icon,
                                    contentDescription = null,
                                    tint = c.textDim,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "ثبت‌نشده — ${group.label}",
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
                                StayarCounterRoll(value = group.users.size) { countVal ->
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
                    items(group.users, key = { it.id }) { u ->
                        val userWages = remember(agg.wages, u.id) { agg.wages.filter { it.userId == u.id } }
                        val effWage = remember(userWages, selectedDateIso, u.type) {
                            if (u.type == "master") 0L else StayarEngine.wageRateFor(userWages, selectedDateIso)
                        }
                        val isTourTargetCard = u.id == firstTourUserId
                        Box(modifier = stayarAnimatedItem(a11y.reduceMotion)) {
                            TodayUserAttendanceCard(
                                u = u,
                                cur = todayAttMap[u.id],
                                effectiveDailyWage = effWage,
                                todayIso = selectedDateIso,
                                baseHalfHours = baseHalfHours,
                                baseHoursStr = baseHoursStr,
                                halfHoursStr = halfHoursStr,
                                absentPenaltyStr = agg.project.absentPenalty,
                                overtimeRat = overtimeRat,
                                absentPenRat = absentPenRat,
                                isHourlyExpanded = expandedHourlyUserId == u.id,
                                isCelebrating = celebrateUserId == u.id && !a11y.reduceMotion,
                                quickBtnMinHeight = quickBtnMinHeight,
                                personNameTourKey = if (isTourTargetCard) TourTargets.OPEN_PERSON else null,
                                absentCustomTourKey = if (isTourTargetCard) TourTargets.ATT_ABSENT_OR_CUSTOM else null,
                                onToggleHourly = { expand -> expandedHourlyUserId = if (expand) u.id else null },
                                onInspectUser = {
                                    vm.recordTutorialSignal("person_detail_opened")
                                    inspectUser = u
                                },
                                vm = vm
                            )
                        }
                    }
                }
            }

            if (recordedUsers.isNotEmpty()) {
                item(key = "hdr_recorded_today") {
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
                                text = "ثبت‌شده امروز",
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
                    val userWages = remember(agg.wages, u.id) { agg.wages.filter { it.userId == u.id } }
                    val effWage = remember(userWages, selectedDateIso, u.type) {
                        if (u.type == "master") 0L else StayarEngine.wageRateFor(userWages, selectedDateIso)
                    }
                    val isTourTargetCard = u.id == firstTourUserId
                    Box(modifier = stayarAnimatedItem(a11y.reduceMotion)) {
                        TodayUserAttendanceCard(
                            u = u,
                            cur = todayAttMap[u.id],
                            effectiveDailyWage = effWage,
                            todayIso = selectedDateIso,
                            baseHalfHours = baseHalfHours,
                            baseHoursStr = baseHoursStr,
                            halfHoursStr = halfHoursStr,
                            absentPenaltyStr = agg.project.absentPenalty,
                            overtimeRat = overtimeRat,
                            absentPenRat = absentPenRat,
                            isHourlyExpanded = expandedHourlyUserId == u.id,
                            isCelebrating = celebrateUserId == u.id && !a11y.reduceMotion,
                            quickBtnMinHeight = quickBtnMinHeight,
                            personNameTourKey = if (isTourTargetCard) TourTargets.OPEN_PERSON else null,
                            absentCustomTourKey = if (isTourTargetCard) TourTargets.ATT_ABSENT_OR_CUSTOM else null,
                            onToggleHourly = { expand -> expandedHourlyUserId = if (expand) u.id else null },
                            onInspectUser = {
                                vm.recordTutorialSignal("person_detail_opened")
                                inspectUser = u
                            },
                            vm = vm
                        )
                    }
                }
            }
        }

        // Thumb-zone Footer Shortcuts (`.today-footer-shortcuts`)
        item(key = "today_footer_shortcuts") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(stayarAnimatedItem(a11y.reduceMotion))
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StayarChipButton(
                    onClick = { onNavigate(NavKey.EXPENSES) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("today_add_expense")
                ) {
                    Icon(StayarIcons.ExpenseVoucher, contentDescription = null, tint = c.text, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ثبت خرج جدید", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StayarChipButton(
                    onClick = { onNavigate(NavKey.RECEIPTS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("today_add_receipt")
                ) {
                    Icon(StayarIcons.Receipt, contentDescription = null, tint = c.text, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ثبت دریافتی از کارفرما", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StayarChipButton(
                    onClick = { onNavigate(NavKey.PAYOUTS) },
                    modifier = Modifier.testTag("today_add_payout")
                ) {
                    Icon(StayarIcons.Wallet, contentDescription = "پرداختی سریع", tint = c.text, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    RegisterTourModalOverlay(
        active = showDatePicker ||
            confirmMarkAll ||
            copyYesterdayOpen ||
            inspectUser != null ||
            receiptCardTarget != null ||
            activeKpiSheet != null ||
            kpiInfoDialogOpen
    )

    if (showDatePicker) {
        JalaliCalendarDialog(
            initialValue = selectedDateIso,
            allowEmpty = false,
            customHolidays = chromeState.appPrefs.customHolidays,
            onDismiss = { showDatePicker = false },
            onSelect = { pickedIso ->
                dateSlideForward = pickedIso >= selectedDateIso
                selectedDateIso = pickedIso
                showDatePicker = false
            }
        )
    }

    if (confirmMarkAll) {
        BulkMarkAllPreviewDialog(
            dateIso = selectedDateIso,
            baseHalfHours = baseHalfHours,
            activeUsers = activeUsers,
            existingMap = todayAttMap,
            onCancel = { confirmMarkAll = false },
            onConfirm = { overwriteMarked ->
                confirmMarkAll = false
                if (overwriteMarked) {
                    vm.markAllPresent(selectedDateIso)
                } else {
                    val entries = activeUsers
                        .filter { !todayAttMap.containsKey(it.id) }
                        .map { Triple(it.id, "FULL", baseHalfHours) }
                    if (entries.isEmpty()) {
                        vm.showToast("وضعیت همه افراد از قبل ثبت شده است")
                    } else {
                        vm.applyBulkAttendanceEntries(
                            dateIso = selectedDateIso,
                            entries = entries,
                            successMsg = "حضور کامل برای ${ExactMath.toFaDigits(entries.size)} نفر ثبت‌نشده اعمال شد"
                        )
                    }
                }
            }
        )
    }

    if (copyYesterdayOpen) {
        CopyYesterdayPreviewDialog(
            yesterdayIso = yesterdayIso,
            todayIso = selectedDateIso,
            activeUsers = activeUsers,
            yesterdayMap = yesterdayAttMap,
            todayMap = todayAttMap,
            onCancel = { copyYesterdayOpen = false },
            onConfirm = { overwriteExisting ->
                copyYesterdayOpen = false
                val entries = activeUsers.mapNotNull { u ->
                    val yAtt = yesterdayAttMap[u.id] ?: return@mapNotNull null
                    if (!overwriteExisting && todayAttMap.containsKey(u.id)) return@mapNotNull null
                    Triple(u.id, yAtt.kind, yAtt.halfHours)
                }
                if (entries.isEmpty()) {
                    vm.showToast("مورد جدیدی برای کپی از دیروز وجود نداشت")
                } else {
                    vm.applyBulkAttendanceEntries(
                        dateIso = selectedDateIso,
                        entries = entries,
                        successMsg = "حضور ${ExactMath.toFaDigits(entries.size)} نفر از دیروز کپی شد"
                    )
                }
            }
        )
    }

    inspectUser?.let { u ->
        PersonDetailSheet(
            user = u,
            agg = agg,
            result = R,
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
            result = R,
            onDismiss = { receiptCardTarget = null }
        )
    }

    when (activeKpiSheet) {
        "cashbox" -> TodayCashboxSheet(
            agg = agg,
            todayIso = selectedDateIso,
            isLocked = agg.project.locked,
            onNavigate = onNavigate,
            onDismiss = { activeKpiSheet = null }
        )
        "attendance" -> TodayAttendanceSheet(
            agg = agg,
            todayIso = selectedDateIso,
            baseHalfHours = baseHalfHours,
            isLocked = agg.project.locked,
            onQuickPresent = { uid ->
                val userName = activeUsers.firstOrNull { it.id == uid }?.name ?: "کاربر"
                vm.setAttendanceEntry(
                    dateIso = selectedDateIso,
                    userId = uid,
                    kind = "FULL",
                    successMsg = "حضور «$userName» ثبت شد"
                )
            },
            onBulkMarkAll = { confirmMarkAll = true },
            onNavigateFullAttendance = { onNavigate(NavKey.ATTENDANCE) },
            onDismiss = { activeKpiSheet = null },
            preResolved = preResolved
        )
        "expenses" -> TodayExpensesSheet(
            agg = agg,
            todayIso = selectedDateIso,
            isLocked = agg.project.locked,
            onAddExpense = { onNavigate(NavKey.EXPENSES) },
            onViewAllExpenses = { onNavigate(NavKey.EXPENSES) },
            onDismiss = { activeKpiSheet = null }
        )
    }
}

@Composable
private fun TodayUserAttendanceCard(
    u: DomainUser,
    cur: DomainAttendance?,
    effectiveDailyWage: Long,
    todayIso: String,
    baseHalfHours: Int,
    baseHoursStr: String,
    halfHoursStr: String,
    absentPenaltyStr: String,
    overtimeRat: Rational,
    absentPenRat: Rational,
    isHourlyExpanded: Boolean,
    isCelebrating: Boolean,
    quickBtnMinHeight: androidx.compose.ui.unit.Dp,
    personNameTourKey: String? = null,
    absentCustomTourKey: String? = null,
    onToggleHourly: (Boolean) -> Unit,
    onInspectUser: () -> Unit,
    vm: StayarViewModel
) {
    StayarAttendancePersonCard(
        user = u,
        cur = cur,
        effectiveDailyWage = effectiveDailyWage,
        baseHalfHours = baseHalfHours,
        baseHoursStr = baseHoursStr,
        halfHoursStr = halfHoursStr,
        absentPenaltyStr = absentPenaltyStr,
        overtimeRat = overtimeRat,
        absentPenRat = absentPenRat,
        isHourlyExpanded = isHourlyExpanded,
        isCelebrating = isCelebrating,
        isDraft = false,
        quickBtnMinHeight = quickBtnMinHeight,
        cardTestTag = "today_user_card_${u.id}",
        presentBtnTestTag = "today_att_${u.id}_FULL",
        absentBtnTestTag = "today_att_${u.id}_ABSENT",
        customBtnTestTag = "today_att_${u.id}_HOURS",
        personNameTourKey = personNameTourKey,
        absentCustomTourKey = absentCustomTourKey,
        onToggleHourly = onToggleHourly,
        onSelectPresent = {
            onToggleHourly(false)
            val alreadyPresent = cur != null && (cur.kind == "FULL" || (cur.kind == "HOURS" && cur.halfHours == baseHalfHours))
            vm.setAttendanceEntry(
                dateIso = todayIso,
                userId = u.id,
                kind = if (alreadyPresent) "CLEAR" else "FULL",
                successMsg = if (alreadyPresent) "وضعیت امروز «${u.name}» به حالت اول برگشت" else "حضور «${u.name}» ثبت شد"
            )
        },
        onSelectAbsent = {
            onToggleHourly(false)
            val alreadyAbsent = cur?.kind == "ABSENT"
            vm.setAttendanceEntry(
                dateIso = todayIso,
                userId = u.id,
                kind = if (alreadyAbsent) "CLEAR" else "ABSENT",
                successMsg = if (alreadyAbsent) "وضعیت امروز «${u.name}» به حالت اول برگشت" else "غیبت «${u.name}» ثبت شد"
            )
        },
        onSaveHourly = { hh, note ->
            onToggleHourly(false)
            val saveKind = if (hh == 0) "ABSENT" else "HOURS"
            vm.setAttendanceEntry(
                dateIso = todayIso,
                userId = u.id,
                kind = saveKind,
                halfHours = hh,
                note = note.ifBlank { null },
                successMsg = if (hh == 0) "غیبت «${u.name}» ثبت شد" else "ساعت کاری «${u.name}» ثبت شد"
            )
        },
        onInspectUser = onInspectUser
    )
}

@Composable
private fun BulkMarkAllPreviewDialog(
    dateIso: String,
    baseHalfHours: Int,
    activeUsers: List<DomainUser>,
    existingMap: Map<String, DomainAttendance>,
    onCancel: () -> Unit,
    onConfirm: (overwriteExisting: Boolean) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val unmarked = remember(activeUsers, existingMap) { activeUsers.filter { !existingMap.containsKey(it.id) } }
    val alreadyMarked = remember(activeUsers, existingMap) { activeUsers.filter { existingMap.containsKey(it.id) } }
    var overwriteExisting by remember { mutableStateOf(alreadyMarked.isEmpty() || unmarked.isEmpty()) }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "پیش‌نمایش حاضر زدن همه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                Text(
                    text = "تاریخ ${JalaliCalendar.formatJalaliDisplay(dateIso)} • ${DomainStrings.presentWithHoursLabel(baseHalfHours)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textDim
                )
                HorizontalDivider(color = c.border)

                StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "افراد ثبت‌نشده: ${ExactMath.toFaDigits(unmarked.size)} نفر",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = c.accent
                    )
                    if (alreadyMarked.isNotEmpty()) {
                        Text(
                            text = "استثناها / موارد ثبت‌شده قبلی (${ExactMath.toFaDigits(alreadyMarked.size)} نفر):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.warn
                        )
                        alreadyMarked.take(8).forEach { u ->
                            val cur = existingMap[u.id]
                            Text(
                                text = "• ${u.name}: ${attBadgeText(cur)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                        if (alreadyMarked.size > 8) {
                            Text(
                                text = "و ${ExactMath.toFaDigits(alreadyMarked.size - 8)} نفر دیگر…",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMute
                            )
                        }
                    }
                }

                if (alreadyMarked.isNotEmpty() && unmarked.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { overwriteExisting = !overwriteExisting }
                    ) {
                        StayarCheckbox(
                            checked = overwriteExisting,
                            onCheckedChange = { overwriteExisting = it }
                        )
                        Text(
                            text = "بازنویسی وضعیت افراد قبلاً ثبت‌شده (در غیر این صورت فقط ثبت‌نشده‌ها کامل می‌شوند)",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.text
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onConfirm(overwriteExisting) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("تأیید و اعمال", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("انصراف", color = c.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyYesterdayPreviewDialog(
    yesterdayIso: String,
    todayIso: String,
    activeUsers: List<DomainUser>,
    yesterdayMap: Map<String, DomainAttendance>,
    todayMap: Map<String, DomainAttendance>,
    onCancel: () -> Unit,
    onConfirm: (overwriteExisting: Boolean) -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val copyable = remember(activeUsers, yesterdayMap) {
        activeUsers.filter { yesterdayMap.containsKey(it.id) }
    }
    var overwriteExisting by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "کپی حضور از دیروز به امروز",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                Text(
                    text = "از ${JalaliCalendar.formatJalaliDisplay(yesterdayIso)} به ${JalaliCalendar.formatJalaliDisplay(todayIso)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textDim
                )
                HorizontalDivider(color = c.border)

                StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                    if (copyable.isEmpty()) {
                        Text("در تاریخ دیروز حضوری ثبت نشده است.", color = c.textDim)
                    } else {
                        copyable.take(12).forEach { u ->
                            val yAtt = yesterdayMap[u.id]
                            val hasToday = todayMap.containsKey(u.id)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = u.name + if (hasToday) " (امروز ثبت‌شده)" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasToday && !overwriteExisting) c.textMute else c.text
                                )
                                Text(
                                    text = attBadgeText(yAtt),
                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = c.accent
                                )
                            }
                        }
                    }
                }

                if (copyable.any { todayMap.containsKey(it.id) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { overwriteExisting = !overwriteExisting }
                    ) {
                        StayarCheckbox(
                            checked = overwriteExisting,
                            onCheckedChange = { overwriteExisting = it }
                        )
                        Text(
                            text = "جایگزینی برای افرادی که وضعیت امروزشان قبلاً ثبت شده",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.text
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onConfirm(overwriteExisting) },
                        enabled = copyable.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("کپی و ثبت", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                    ) {
                        Text("انصراف", color = c.text)
                    }
                }
            }
        }
    }
}
