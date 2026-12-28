package com.workshop.ledger.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.workshop.ledger.domain.DomainExporters
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.JalaliCalendar
import com.workshop.ledger.domain.ProjectAggregate
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.domain.StayarEngine
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.ReceiptCardPreviewDialog
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarEmblem
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.export.StayarExportShareHelper
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import com.workshop.ledger.ui.tour.RegisterTourModalOverlay
import com.workshop.ledger.ui.tour.StayarJitTip
import com.workshop.ledger.ui.tour.TourTargets
import com.workshop.ledger.ui.tour.tourTarget
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    agg: ProjectAggregate,
    R: StayarEngine.ComputeResult,
    onRequestUnlock: () -> Unit = {},
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLockConfirm by remember { mutableStateOf(false) }

    val allValidUsers = remember(agg.users) {
        agg.users.filter { it.deletedAt == null }
    }
    var selectedPersonId by rememberSaveable(agg.project.id) {
        mutableStateOf(allValidUsers.firstOrNull()?.id.orEmpty())
    }
    LaunchedEffect(allValidUsers) {
        if (allValidUsers.none { it.id == selectedPersonId }) {
            selectedPersonId = allValidUsers.firstOrNull()?.id.orEmpty()
        }
    }

    var inkSaver by rememberSaveable(agg.project.id) { mutableStateOf(false) }

    var previewTitle by remember { mutableStateOf("") }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewIsOverall by remember { mutableStateOf(true) }
    var previewPersonId by remember { mutableStateOf("") }
    var previewVisible by remember { mutableStateOf(false) }
    var previewLoading by remember { mutableStateOf(false) }

    DisposableEffect(previewPages) {
        val snapshot = previewPages
        onDispose {
            snapshot.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    fun openPreview(isOverall: Boolean, personId: String = "", title: String, useInkSaver: Boolean = inkSaver) {
        previewIsOverall = isOverall
        previewPersonId = personId
        previewTitle = title
        previewVisible = true
        previewLoading = true
        scope.launch {
            runCatching {
                if (isOverall) {
                    vm.backupOps.buildOverallReportPreviewPages(inkSaver = useInkSaver)
                } else {
                    vm.backupOps.buildIndividualStatementPreviewPages(personId, inkSaver = useInkSaver)
                }
            }.onSuccess { pages ->
                previewPages = pages
                previewLoading = false
                vm.recordTutorialSignal("exported_a4")
            }.onFailure { err ->
                previewLoading = false
                previewVisible = false
                previewPages = emptyList()
                vm.showToast(err.message ?: "خطا در آماده‌سازی پیش‌نمایش چاپ", isError = true)
            }
        }
    }

    val activePayouts = remember(agg.payouts) {
        agg.payouts
            .filter { it.voidedAt == null && it.active }
            .sortedWith(compareByDescending<DomainPayout> { it.date }.thenByDescending { it.createdAt })
    }
    var selectedPayoutId by remember(agg.project.id, activePayouts) {
        mutableStateOf(activePayouts.firstOrNull()?.id.orEmpty())
    }
    var payoutDropdownOpen by remember { mutableStateOf(false) }
    var receiptPreviewPayout by remember { mutableStateOf<DomainPayout?>(null) }

    var multiSummary by remember(agg.project.id) {
        mutableStateOf<StayarDerived.MultiProjectSummary?>(null)
    }
    LaunchedEffect(agg.project.id, R) {
        multiSummary = runCatching { vm.phase5Ops.buildMultiProjectSummary() }.getOrNull()
    }

    val statementText = remember(agg.project, R, selectedPersonId) {
        if (selectedPersonId.isNotBlank()) {
            DomainExporters.buildIndividualStatementText(agg, R, selectedPersonId)
        } else {
            ""
        }
    }

    var pendingBytesToSave by remember { mutableStateOf<ByteArray?>(null) }
    var pendingSaveSuccessMsg by remember { mutableStateOf("") }
    var pendingSaveFileName by remember { mutableStateOf("") }
    var pendingSaveMime by remember { mutableStateOf("application/octet-stream") }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val bytes = pendingBytesToSave
        val msg = pendingSaveSuccessMsg
        pendingBytesToSave = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeBytesToUri(context, uri, bytes) }
                }.onSuccess {
                    vm.showToast(msg)
                }.onFailure { err ->
                    vm.showToast(err.message ?: "خطا در ذخیره فایل CSV", isError = true)
                }
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingBytesToSave
        val msg = pendingSaveSuccessMsg
        pendingBytesToSave = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeBytesToUri(context, uri, bytes) }
                }.onSuccess {
                    vm.showToast(msg)
                }.onFailure { err ->
                    vm.showToast(err.message ?: "خطا در ذخیره فایل PDF", isError = true)
                }
            }
        }
    }

    fun launchSafSaveOrFallback(
        isPdf: Boolean,
        fileName: String,
        bytes: ByteArray,
        successMsg: String
    ) {
        pendingBytesToSave = bytes
        pendingSaveSuccessMsg = successMsg
        pendingSaveFileName = fileName
        pendingSaveMime = if (isPdf) "application/pdf" else "text/csv"
        vm.suppressNextAutoLockForPicker()
        val launched = runCatching {
            if (isPdf) savePdfLauncher.launch(fileName) else saveCsvLauncher.launch(fileName)
        }
        launched.onFailure {
            pendingBytesToSave = null
            scope.launch {
                val cached = withContext(Dispatchers.IO) {
                    StayarExportShareHelper.writeCacheFile(context, pendingSaveFileName, bytes)
                }
                StayarExportShareHelper.shareFile(context, cached, pendingSaveMime, successMsg)
                vm.showToast("فایل از طریق پنجره اشتراک‌گذاری آماده ذخیره شد")
            }
        }
    }

    var personDropdownOpen by remember { mutableStateOf(false) }
    val selectedUser = allValidUsers.find { it.id == selectedPersonId }
    val selectedMaster = remember(R, selectedPersonId) { R.masters.find { it.user.id == selectedPersonId } }
    val selectedStaff = remember(R, selectedPersonId) { R.staff.find { it.user.id == selectedPersonId } }
    val rangeDisplay = remember(R.range) {
        if (R.range.from.isNotBlank() || R.range.to.isNotBlank()) {
            "${JalaliCalendar.formatJalaliDisplay(R.range.from)} تا ${JalaliCalendar.formatJalaliDisplay(R.range.to)}"
        } else "کل دوره"
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 0: Period Lock Control (Step 12 direct access)
        item {
            StayarCard(
                borderColor = if (agg.project.locked) c.danger else c.border,
                startStripeColor = if (agg.project.locked) c.debitAccent else c.brandGold,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reports_period_lock_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SectionIconBadge(
                            icon = StayarIcons.LockFilled,
                            tone = if (agg.project.locked) SectionBadgeTone.DEBIT else SectionBadgeTone.GOLD,
                            size = 38.dp
                        )
                        Column {
                            Text(
                                text = if (agg.project.locked) "دوره مالی قفل شده است" else "قفل دوره پس از اتمام کار",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            Text(
                                text = if (agg.project.locked) {
                                    "ویرایش و ثبت رکورد جدید تا زمان بازگشایی قفل مسدود است."
                                } else {
                                    "پس از چاپ PDF و پایان تسویه، دوره را قفل کنید تا تغییرات ناخواسته ثبت نشود."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (agg.project.locked) c.danger else c.textDim
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (agg.project.locked) {
                        StayarGradientButton(
                            onClick = onRequestUnlock,
                            modifier = Modifier.testTag("reports_lock_toggle_btn")
                        ) {
                            Text("باز کردن قفل", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        StayarChipButton(
                            onClick = { showLockConfirm = true },
                            borderColor = c.danger,
                            contentColor = c.danger,
                            modifier = Modifier
                                .tourTarget(TourTargets.REPORTS_LOCK_OR_PRINT)
                                .testTag("reports_lock_toggle_btn")
                        ) {
                            Text("قفل کردن دوره", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item(key = "reports_jit_tip") {
            val tourState by vm.tourState.collectAsStateWithLifecycle()
            val chromeState by vm.chromeState.collectAsStateWithLifecycle()
            StayarJitTip(
                tipId = "reports_tip",
                text = "گزارش A4 با خطوط برداری دقیق تولید می‌شود؛ برای چاپ سیاه‌وسفید از گزینه «حالت کم‌جوهر» استفاده کنید.",
                tourActive = tourState.isTourActive,
                seenTips = chromeState.appPrefs.seenTips,
                onDismiss = { vm.markTipSeen(it) }
            )
        }

        // Card 1: Overall Vector A4 PDF (Bauhaus Print Studio Hero)
        item {
            StayarCard(
                modifier = Modifier.fillMaxWidth(),
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.PRINT,
                showBlueprintRuler = true,
                backgroundBrush = StayarGradients.heroBannerBrush(c)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SectionIconBadge(
                            icon = StayarIcons.Description,
                            tone = SectionBadgeTone.GOLD,
                            size = 40.dp
                        )
                        Column {
                            Text(
                                text = "گزارش جامع چاپی برداری (A4 PDF)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            Text(
                                text = "همراه با نمودارهای برداری، شاخص‌های کلیدی و جدول تراز افراد",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = c.bgElev2,
                        border = BorderStroke(a11y.cardBorderWidth, c.borderStrong)
                    ) {
                        Text(
                            text = rangeDisplay,
                            style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = c.textDim,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                StayarSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    startStripeColor = c.brandGold
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("دریافتی‌ها", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                            MoneyText(amount = R.totalReceipts, compact = R.totalReceipts >= 10_000_000L, fontSize = 13.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مخارج کارگاه", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                            MoneyText(amount = R.totalExpensesAll, compact = R.totalExpensesAll >= 10_000_000L, fontSize = 13.sp)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("مانده قابل تقسیم", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                            MoneyText(
                                amount = R.profit,
                                signed = true,
                                colored = true,
                                compact = R.profit >= 10_000_000L || R.profit <= -10_000_000L,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حالت کم‌جوهر (چاپ سیاه‌وسفید)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        Text(
                            text = DomainStrings.PRINT_DAILY_SUMMARY_NOTE,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMute
                        )
                    }
                    Switch(
                        checked = inkSaver,
                        onCheckedChange = { inkSaver = it },
                        modifier = Modifier.testTag("reports_ink_saver_switch")
                    )
                }

                StayarDoubleRuleDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    vm.backupOps.buildOverallReportPdfFile(inkSaver = inkSaver)
                                }.onSuccess { pdfFile ->
                                    vm.suppressNextAutoLockForPicker()
                                    vm.recordTutorialSignal("exported_a4")
                                    StayarExportShareHelper.openPdfOrShare(context, pdfFile)
                                    vm.showToast("گزارش جامع A4 PDF آماده شد")
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "خطا در ساخت PDF", isError = true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .then(if (agg.project.locked) Modifier.tourTarget(TourTargets.REPORTS_LOCK_OR_PRINT) else Modifier)
                            .testTag("reports_overall_pdf_view_button")
                    ) {
                        Icon(StayarIcons.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("چاپ مستقیم / ذخیره PDF", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }

                    StayarChipButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val file = vm.backupOps.buildOverallReportPdfFile(inkSaver = inkSaver)
                                    file.name to withContext(Dispatchers.IO) { file.readBytes() }
                                }.onSuccess { (name, bytes) ->
                                    vm.recordTutorialSignal("exported_a4")
                                    launchSafSaveOrFallback(
                                        isPdf = true,
                                        fileName = name,
                                        bytes = bytes,
                                        successMsg = "فایل PDF گزارش جامع ذخیره شد"
                                    )
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "خطا در ساخت PDF", isError = true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("reports_overall_pdf_save_button")
                    ) {
                        Icon(StayarIcons.Download, contentDescription = "ذخیره فایل PDF", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ذخیره", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                StayarChipButton(
                    onClick = {
                        openPreview(
                            isOverall = true,
                            title = "گزارش جامع مالی (A4)",
                            useInkSaver = inkSaver
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    borderColor = c.brandGold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_overall_preview_button")
                ) {
                    Icon(StayarIcons.Visibility, contentDescription = null, tint = c.brandGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("پیش‌نمایش صفحات چاپ (A4)", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                }
            }
        }

        // Card 2: Individual Statement Generator
        item {
            StayarCard(
                modifier = Modifier.fillMaxWidth(),
                showBlueprintCorner = true,
                cornerVariant = HeroCornerVariant.BLUEPRINT
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(icon = StayarIcons.Groups, tone = SectionBadgeTone.DEFAULT, size = 36.dp)
                    Column {
                        Text(
                            text = "صورت‌حساب انفرادی پرسنل (A4، تصویر و متن)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                        Text(
                            text = "شخص مورد نظر را انتخاب کنید تا کارنامه دقیق کارکرد، پرداختی‌ها، تعدیلات و مانده او آماده چاپ شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.bgElev2,
                        border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = a11y.minTouchTarget)
                            .clickable(enabled = allValidUsers.isNotEmpty()) { personDropdownOpen = true }
                            .testTag("reports_person_selector")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedUser?.let { u ->
                                    "${u.name} (${DomainStrings.USER_TYPE_LABEL[u.type] ?: "سایر"})"
                                } ?: "کاربری موجود نیست",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.text
                            )
                            Icon(StayarIcons.ArrowDropDown, contentDescription = "انتخاب شخص", tint = c.textDim)
                        }
                    }

                    DropdownMenu(
                        expanded = personDropdownOpen,
                        onDismissRequest = { personDropdownOpen = false }
                    ) {
                        allValidUsers.forEach { u ->
                            DropdownMenuItem(
                                text = {
                                    Text("${u.name} (${DomainStrings.USER_TYPE_LABEL[u.type] ?: "سایر"})")
                                },
                                onClick = {
                                    selectedPersonId = u.id
                                    personDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                if (selectedMaster != null || selectedStaff != null) {
                    val days = selectedMaster?.days ?: selectedStaff?.days
                    val balance = selectedMaster?.finalBalance ?: selectedStaff?.debt ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StayarSubCard(
                            modifier = Modifier.weight(1f),
                            startStripeColor = c.info
                        ) {
                            Text("کارکرد", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                            Text(
                                text = "${ExactMath.toFaDigits(days?.toDecimalString(2) ?: "0")} روز",
                                style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                                color = c.text
                            )
                        }
                        StayarSubCard(
                            borderColor = if (balance < 0L) c.danger else c.creditBorder,
                            startStripeColor = if (balance < 0L) c.debitAccent else c.creditBorder,
                            modifier = Modifier.weight(1.6f)
                        ) {
                            Text("مانده نهایی", style = MaterialTheme.typography.labelSmall, color = c.textDim)
                            MoneyText(amount = balance, signed = true, colored = true, fontSize = 14.sp)
                        }
                    }
                }

                StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = statementText.ifBlank { "شخصی انتخاب نشده است." },
                        style = NumericTextStyle.copy(fontSize = 12.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
                        color = c.text
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        enabled = selectedPersonId.isNotBlank(),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    vm.backupOps.buildIndividualStatementPdfFile(selectedPersonId, inkSaver = inkSaver)
                                }.onSuccess { pdfFile ->
                                    vm.suppressNextAutoLockForPicker()
                                    StayarExportShareHelper.openPdfOrShare(context, pdfFile)
                                    vm.showToast("PDF صورت‌حساب فردی آماده شد")
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "خطا در ساخت PDF فردی", isError = true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("reports_individual_pdf_button")
                    ) {
                        Icon(StayarIcons.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("چاپ مستقیم / ذخیره PDF", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }

                    StayarChipButton(
                        enabled = statementText.isNotBlank(),
                        onClick = {
                            vm.backupOps.recordExportTimestampAsync()
                            vm.suppressNextAutoLockForPicker()
                            StayarExportShareHelper.sharePlainText(context, "صورت‌حساب اوستاغلام", statementText)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("reports_individual_share_button")
                    ) {
                        Icon(StayarIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("اشتراک‌گذاری", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarChipButton(
                        enabled = selectedPersonId.isNotBlank(),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    vm.backupOps.buildIndividualStatementPngFile(selectedPersonId)
                                }.onSuccess { pngFile ->
                                    vm.suppressNextAutoLockForPicker()
                                    StayarExportShareHelper.shareFile(context, pngFile, "image/png", "ارسال تصویر صورت‌حساب")
                                    vm.showToast("تصویر صورت‌حساب آماده ارسال شد")
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "خطا در ساخت تصویر صورت‌حساب", isError = true)
                                }
                            }
                        },
                        modifier = Modifier.testTag("reports_individual_png_button")
                    ) {
                        Icon(StayarIcons.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ارسال تصویر (PNG)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }

                    StayarChipButton(
                        enabled = selectedPersonId.isNotBlank(),
                        onClick = {
                            openPreview(
                                isOverall = false,
                                personId = selectedPersonId,
                                title = "صورت‌حساب ${selectedUser?.name ?: "پرسنل"} (A4)",
                                useInkSaver = inkSaver
                            )
                        },
                        borderColor = c.brandGold,
                        modifier = Modifier.testTag("reports_individual_preview_button")
                    ) {
                        Icon(StayarIcons.Visibility, contentDescription = null, tint = c.brandGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("پیش‌نمایش چاپ (A4)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    StayarChipButton(
                        enabled = statementText.isNotBlank(),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("صورت‌حساب اوستاغلام", statementText))
                            vm.backupOps.recordExportTimestampAsync()
                            vm.showToast("متن صورت‌حساب در حافظه کپی شد")
                        },
                        modifier = Modifier.testTag("reports_individual_copy_button")
                    ) {
                        Icon(StayarIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("کپی متن صورت‌حساب", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Card 3: Payment Receipt Card Generator (RC)
        item {
            val selectedPayout = activePayouts.find { it.id == selectedPayoutId } ?: activePayouts.firstOrNull()
            val usersById = remember(agg.users) { agg.users.associateBy { it.id } }
            StayarCard(
                modifier = Modifier.fillMaxWidth(),
                startStripeColor = c.brandGold
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(icon = StayarIcons.Receipt, tone = SectionBadgeTone.GOLD, size = 36.dp)
                    Text(
                        text = "کارت رسید پرداخت (تصویر چاپی PNG)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                }
                if (activePayouts.isEmpty()) {
                    Text(
                        text = "هنوز پرداختی فعالی برای صدور کارت رسید ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.bgElev2,
                            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = a11y.minTouchTarget)
                                .clickable { payoutDropdownOpen = true }
                                .testTag("reports_payout_selector")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val uName = selectedPayout?.let { usersById[it.userId]?.name } ?: "—"
                                val dFa = selectedPayout?.let { JalaliCalendar.formatJalali(it.date, "short") } ?: ""
                                val aFa = selectedPayout?.let { ExactMath.formatMoneyFa(it.amount) } ?: "۰"
                                Text(
                                    text = "$uName • $dFa • $aFa تومان",
                                    style = NumericTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                    color = c.text
                                )
                                Icon(StayarIcons.ArrowDropDown, contentDescription = "انتخاب پرداختی", tint = c.textDim)
                            }
                        }

                        DropdownMenu(
                            expanded = payoutDropdownOpen,
                            onDismissRequest = { payoutDropdownOpen = false }
                        ) {
                            activePayouts.take(30).forEach { p ->
                                val uName = usersById[p.userId]?.name ?: p.userId
                                val dFa = JalaliCalendar.formatJalali(p.date, "short")
                                val aFa = ExactMath.formatMoneyFa(p.amount)
                                DropdownMenuItem(
                                    text = { Text("$uName — $dFa ($aFa تومان)") },
                                    onClick = {
                                        selectedPayoutId = p.id
                                        payoutDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }

                    StayarGradientButton(
                        enabled = selectedPayout != null,
                        onClick = { receiptPreviewPayout = selectedPayout },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_receipt_card_preview_button")
                    ) {
                        Icon(StayarIcons.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("پیش‌نمایش و ارسال کارت رسید پرداخت", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Card 4: Multi-Project Consolidated Summary (when > 1 active non-sandbox projects exist)
        val ms = multiSummary
        if (ms != null && ms.projectCount > 1) {
            item {
                StayarCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.info,
                    startStripeColor = c.info
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionIconBadge(icon = StayarIcons.Wallet, tone = SectionBadgeTone.CREDIT, size = 36.dp)
                            Text(
                                text = "صورت‌حساب تجمیعی کل پروژه‌ها",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.info)
                        ) {
                            Text(
                                text = "${ExactMath.toFaDigits(ms.projectCount)} پروژه فعال",
                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = c.info,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (ms.mixedBasis) {
                        StayarSubCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = c.warn,
                            startStripeColor = c.brandGold
                        ) {
                            Text(
                                text = "توجه: پروژه‌های فعال از مبنای سود متفاوت (نقدی و تعهدی) استفاده می‌کنند؛ جمع کل صرفاً تجمیع مستقیم مانده هر پروژه است.",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.warn
                            )
                        }
                    }
                    StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کل دریافتی پروژه‌ها:", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                            MoneyText(amount = ms.totalReceipts, fontSize = 13.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کل مخارج و دستمزد:", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                            MoneyText(amount = ms.sharedExpenses + ms.personalExpTotal + ms.totalWages, fontSize = 13.sp)
                        }
                        StayarDoubleRuleDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("مجموع سود قابل تقسیم:", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                            MoneyText(amount = ms.profit, signed = true, colored = true, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // Card 5: Financial Report CSV
        item {
            StayarCard(
                modifier = Modifier.fillMaxWidth(),
                startStripeColor = c.creditBorder
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(icon = StayarIcons.Assessment, tone = SectionBadgeTone.CREDIT, size = 36.dp)
                    Text(
                        text = "گزارش جامع مالی (CSV اکسل)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                }
                Text(
                    text = "مجهز به UTF-8 BOM استاندارد اکسل و اعداد خام بدون جداکننده برای فرمول‌نویسی مستقیم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
                StayarDoubleRuleDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarChipButton(
                        onClick = {
                            scope.launch {
                                runCatching { vm.backupOps.buildFinancialReportCsvBytes() }
                                    .onSuccess { (fileName, bytes) ->
                                        launchSafSaveOrFallback(
                                            isPdf = false,
                                            fileName = fileName,
                                            bytes = bytes,
                                            successMsg = "فایل CSV گزارش جامع مالی ذخیره شد"
                                        )
                                    }
                                    .onFailure { err ->
                                        vm.showToast(err.message ?: "خطا در ساخت CSV", isError = true)
                                    }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_financial_csv_save_button")
                    ) {
                        Icon(StayarIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("دانلود گزارش جامع مالی (CSV)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    StayarChipButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val (fileName, bytes) = vm.backupOps.buildFinancialReportCsvBytes()
                                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeCacheFile(context, fileName, bytes) }
                                }.onSuccess { cached ->
                                    vm.suppressNextAutoLockForPicker()
                                    StayarExportShareHelper.shareFile(context, cached, "text/csv", "ارسال گزارش جامع مالی (CSV)")
                                    vm.showToast("فایل CSV آماده اشتراک‌گذاری شد")
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "خطا در اشتراک CSV", isError = true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("reports_financial_csv_share_button")
                    ) {
                        Icon(StayarIcons.Share, contentDescription = "اشتراک CSV", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Card 6: Detailed Audit CSV
        item {
            StayarCard(
                modifier = Modifier.fillMaxWidth(),
                startStripeColor = c.info
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(icon = StayarIcons.Description, tone = SectionBadgeTone.DEFAULT, size = 36.dp)
                    Text(
                        text = "ممیزی تفصیلی تراکنش‌ها (CSV)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                }
                Text(
                    text = "ریز تمام واریزی‌ها، هزینه‌ها، پرداختی‌ها، انتقال‌ها و تعدیلات همراه با وضعیت ابطال.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
                StayarDoubleRuleDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarChipButton(
                        onClick = {
                            scope.launch {
                                runCatching { vm.backupOps.buildDetailedAuditCsvBytes() }
                                    .onSuccess { (fileName, bytes) ->
                                        launchSafSaveOrFallback(
                                            isPdf = false,
                                            fileName = fileName,
                                            bytes = bytes,
                                            successMsg = "فایل CSV ممیزی تفصیلی ذخیره شد"
                                        )
                                    }
                                    .onFailure { err ->
                                        vm.showToast(err.message ?: "خطا در ساخت CSV", isError = true)
                                    }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_audit_csv_save_button")
                    ) {
                        Icon(StayarIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("دانلود ممیزی تفصیلی (CSV)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    StayarChipButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val (fileName, bytes) = vm.backupOps.buildDetailedAuditCsvBytes()
                                    withContext(Dispatchers.IO) { StayarExportShareHelper.writeCacheFile(context, fileName, bytes) }
                                }.onSuccess { cached ->
                                    vm.suppressNextAutoLockForPicker()
                                    StayarExportShareHelper.shareFile(context, cached, "text/csv", "ارسال ممیزی تفصیلی (CSV)")
                                    vm.showToast("فایل ممیزی تفصیلی آماده اشتراک‌گذاری شد")
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "خطا در اشتراک CSV", isError = true)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("reports_audit_csv_share_button")
                    ) {
                        Icon(StayarIcons.Share, contentDescription = "اشتراک ممیزی", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Card 7: Per-Module CSV Exports
        item {
            StayarCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionIconBadge(icon = StayarIcons.Assessment, tone = SectionBadgeTone.GOLD, size = 36.dp)
                    Text(
                        text = "خروجی اکسل هر بخش (CSV)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.text
                    )
                }
                Text(
                    text = "دریافت فایل مجزای هر دفتر برای تحلیل یا بایگانی جداگانه.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim
                )
                StayarDoubleRuleDivider()
                val moduleItems = listOf(
                    "expenses" to "هزینه‌ها (CSV)",
                    "payouts" to "پرداختی‌ها (CSV)",
                    "receipts" to "دریافتی‌ها (CSV)",
                    "attendance" to "حضور و غیاب (CSV)",
                    "transfers" to "انتقال‌ها (CSV)",
                    "adjustments" to "تعدیلات (CSV)"
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moduleItems.forEach { (modKey, label) ->
                        StayarChipButton(
                            onClick = {
                                scope.launch {
                                    runCatching { vm.backupOps.buildModuleCsvBytes(modKey) }
                                        .onSuccess { (fileName, bytes) ->
                                            launchSafSaveOrFallback(
                                                isPdf = false,
                                                fileName = fileName,
                                                bytes = bytes,
                                                successMsg = "فایل $label ذخیره شد"
                                            )
                                        }
                                        .onFailure { err ->
                                            vm.showToast(err.message ?: "خطا در ساخت CSV", isError = true)
                                        }
                                }
                            },
                            modifier = Modifier.testTag("reports_module_csv_$modKey")
                        ) {
                            Icon(StayarIcons.Download, contentDescription = null, tint = c.brandGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    RegisterTourModalOverlay(active = previewVisible || showLockConfirm || receiptPreviewPayout != null)

    receiptPreviewPayout?.let { p ->
        ReceiptCardPreviewDialog(
            payout = p,
            agg = agg,
            result = R,
            onDismiss = { receiptPreviewPayout = null }
        )
    }

    if (previewVisible) {
        PdfPrintPreviewDialog(
            title = previewTitle,
            pages = previewPages,
            loading = previewLoading,
            inkSaver = inkSaver,
            onToggleInkSaver = { nextInk ->
                inkSaver = nextInk
                openPreview(
                    isOverall = previewIsOverall,
                    personId = previewPersonId,
                    title = previewTitle,
                    useInkSaver = nextInk
                )
            },
            onSharePdf = {
                scope.launch {
                    runCatching {
                        if (previewIsOverall) {
                            vm.backupOps.buildOverallReportPdfFile(inkSaver = inkSaver)
                        } else {
                            vm.backupOps.buildIndividualStatementPdfFile(previewPersonId, inkSaver = inkSaver)
                        }
                    }.onSuccess { pdfFile ->
                        vm.suppressNextAutoLockForPicker()
                        StayarExportShareHelper.openPdfOrShare(context, pdfFile)
                        vm.showToast("فایل PDF آماده چاپ و اشتراک شد")
                    }.onFailure { err ->
                        vm.showToast(err.message ?: "خطا در ساخت PDF", isError = true)
                    }
                }
            },
            onSavePdf = {
                scope.launch {
                    runCatching {
                        val file = if (previewIsOverall) {
                            vm.backupOps.buildOverallReportPdfFile(inkSaver = inkSaver)
                        } else {
                            vm.backupOps.buildIndividualStatementPdfFile(previewPersonId, inkSaver = inkSaver)
                        }
                        file.name to withContext(Dispatchers.IO) { file.readBytes() }
                    }.onSuccess { (name, bytes) ->
                        launchSafSaveOrFallback(
                            isPdf = true,
                            fileName = name,
                            bytes = bytes,
                            successMsg = "فایل PDF ذخیره شد"
                        )
                    }.onFailure { err ->
                        vm.showToast(err.message ?: "خطا در ذخیره PDF", isError = true)
                    }
                }
            },
            onDismiss = {
                previewVisible = false
                previewLoading = false
                previewPages = emptyList()
            }
        )
    }

    if (showLockConfirm) {
        ConfirmDialog(
            title = "قفل کردن دوره مالی",
            message = "پس از قفل کردن دوره، افزودن، ویرایش و حذف حضور، هزینه، واریزی و پرداختی مسدود می‌شود. ادامه می‌دهید؟",
            confirmText = "بله، دوره قفل شود",
            danger = true,
            onCancel = { showLockConfirm = false },
            onConfirm = {
                showLockConfirm = false
                vm.setProjectLocked(true)
            }
        )
    }
}

@Composable
private fun PdfPrintPreviewDialog(
    title: String,
    pages: List<Bitmap>,
    loading: Boolean,
    inkSaver: Boolean,
    onToggleInkSaver: (Boolean) -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()
    var zoomPct by remember { mutableIntStateOf(100) }
    var selectedPageIdx by remember(pages.size) { mutableIntStateOf(0) }
    val visibleFirstIdx by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    LaunchedEffect(visibleFirstIdx) {
        if (pages.isNotEmpty() && visibleFirstIdx in pages.indices) {
            selectedPageIdx = visibleFirstIdx
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.bgElev,
            border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 780.dp)
                .testTag("pdf_print_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        StayarEmblem(size = 34.dp, inkSaver = inkSaver)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "میز پیش‌نمایش چاپ و خروجی",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                            val pageNote = if (pages.isEmpty()) "" else " • ${ExactMath.toFaDigits(pages.size)} صفحه A4"
                            Text(
                                text = "$title$pageNote",
                                style = NumericTextStyle.copy(fontSize = 11.5.sp),
                                color = c.textDim
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { zoomPct = (zoomPct - 15).coerceAtLeast(65) },
                            enabled = !loading && zoomPct > 65,
                            modifier = Modifier
                                .size(a11y.minTouchTarget)
                                .testTag("preview_zoom_out")
                        ) {
                            Icon(StayarIcons.ZoomOut, contentDescription = "کوچک‌نمایی", tint = c.text)
                        }
                        StayarChipButton(
                            onClick = { zoomPct = 100 },
                            modifier = Modifier.testTag("preview_zoom_reset")
                        ) {
                            Text(
                                text = "${ExactMath.toFaDigits(zoomPct)}٪",
                                style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = c.text
                            )
                        }
                        IconButton(
                            onClick = { zoomPct = (zoomPct + 15).coerceAtMost(175) },
                            enabled = !loading && zoomPct < 175,
                            modifier = Modifier
                                .size(a11y.minTouchTarget)
                                .testTag("preview_zoom_in")
                        ) {
                            Icon(StayarIcons.ZoomIn, contentDescription = "بزرگ‌نمایی", tint = c.text)
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(a11y.minTouchTarget)
                        ) {
                            Icon(StayarIcons.Close, contentDescription = "بستن پیش‌نمایش", tint = c.textDim)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.bgElev2,
                    border = BorderStroke(1.dp, c.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "حالت کم‌جوهر (سیاه‌وسفید)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        Switch(
                            checked = inkSaver,
                            onCheckedChange = onToggleInkSaver,
                            modifier = Modifier.testTag("preview_ink_saver_switch")
                        )
                    }
                }

                if (!loading && pages.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_thumb_strip")
                    ) {
                        itemsIndexed(pages) { idx, bmp ->
                            val isSelected = idx == selectedPageIdx
                            Surface(
                                onClick = {
                                    selectedPageIdx = idx
                                    scope.launch { listState.animateScrollToItem(idx) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) c.primaryBg else c.bgElev2,
                                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) c.primaryBg else c.borderStrong),
                                modifier = Modifier.testTag("preview_thumb_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val thumbImg = remember(bmp) { bmp.asImageBitmap() }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White,
                                        border = BorderStroke(0.75.dp, c.borderStrong)
                                    ) {
                                        Image(
                                            bitmap = thumbImg,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height(34.dp)
                                        )
                                    }
                                    Text(
                                        text = "صفحه ${ExactMath.toFaDigits(idx + 1)} از ${ExactMath.toFaDigits(pages.size)}",
                                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = if (isSelected) c.primaryInk else c.text
                                    )
                                }
                            }
                        }
                    }
                }

                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 260.dp)
                            .weight(1f, fill = false),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = c.accent, strokeWidth = 3.dp)
                            Text(
                                text = "در حال آماده‌سازی صفحات چاپی...",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textDim
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.bgElev2,
                        border = BorderStroke(1.dp, c.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.bgElev)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(StayarIcons.Description, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "میز پیش‌نمایش معماری A4 (۲۱۰ × ۲۹۷ میلی‌متر)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textDim,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "بزرگ‌نمایی ${ExactMath.toFaDigits(zoomPct)}٪",
                                    style = NumericTextStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                    color = c.accent
                                )
                            }
                            HorizontalDivider(color = c.border)
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp, max = 430.dp)
                            ) {
                                val deskW = maxWidth
                                val dotColor = c.borderStrong.copy(alpha = 0.45f)
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val step = 18.dp.toPx()
                                    var x = step * 0.5f
                                    while (x < size.width) {
                                        var y = step * 0.5f
                                        while (y < size.height) {
                                            drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                                            y += step
                                        }
                                        x += step
                                    }
                                }
                                val sheetWidth = ((deskW - 24.dp) * (zoomPct / 100f)).coerceAtLeast(180.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (zoomPct > 100) Modifier.horizontalScroll(horizontalScrollState) else Modifier
                                        )
                                ) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.width(maxOf(deskW, sheetWidth + 24.dp)),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        contentPadding = PaddingValues(12.dp)
                                    ) {
                                        itemsIndexed(pages) { idx, bmp ->
                                            val isFocused = idx == selectedPageIdx
                                            val cropColor = if (isFocused) c.accent else c.borderStrong
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(modifier = Modifier.padding(6.dp)) {
                                                    Canvas(modifier = Modifier.matchParentSize()) {
                                                        val mark = 9.dp.toPx()
                                                        val off = 4.dp.toPx()
                                                        val stroke = 1.5.dp.toPx()
                                                        val l = -off
                                                        val t = -off
                                                        val r = size.width + off
                                                        val b = size.height + off
                                                        drawLine(cropColor, Offset(l, t), Offset(l + mark, t), stroke)
                                                        drawLine(cropColor, Offset(l, t), Offset(l, t + mark), stroke)
                                                        drawLine(cropColor, Offset(r, t), Offset(r - mark, t), stroke)
                                                        drawLine(cropColor, Offset(r, t), Offset(r, t + mark), stroke)
                                                        drawLine(cropColor, Offset(l, b), Offset(l + mark, b), stroke)
                                                        drawLine(cropColor, Offset(l, b), Offset(l, b - mark), stroke)
                                                        drawLine(cropColor, Offset(r, b), Offset(r - mark, b), stroke)
                                                        drawLine(cropColor, Offset(r, b), Offset(r, b - mark), stroke)
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = Color.White,
                                                        shadowElevation = if (isFocused) 4.dp else 2.dp,
                                                        border = BorderStroke(
                                                            if (isFocused) 1.5.dp else 1.dp,
                                                            if (isFocused) c.accent else c.borderStrong
                                                        ),
                                                        modifier = Modifier.width(sheetWidth)
                                                    ) {
                                                        val img = remember(bmp) { bmp.asImageBitmap() }
                                                        Image(
                                                            bitmap = img,
                                                            contentDescription = "صفحه ${idx + 1}",
                                                            contentScale = ContentScale.FillWidth,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "صفحه ${ExactMath.toFaDigits(idx + 1)} از ${ExactMath.toFaDigits(pages.size)}",
                                                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                                    color = c.textMute
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StayarDoubleRuleDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarGradientButton(
                        enabled = !loading,
                        onClick = onSharePdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_print_share_button")
                    ) {
                        Icon(StayarIcons.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("چاپ / اشتراک", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    StayarChipButton(
                        enabled = !loading,
                        onClick = onSavePdf,
                        modifier = Modifier.testTag("preview_save_pdf_button")
                    ) {
                        Icon(StayarIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ذخیره", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    StayarChipButton(
                        onClick = onDismiss
                    ) {
                        Text("بستن", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
