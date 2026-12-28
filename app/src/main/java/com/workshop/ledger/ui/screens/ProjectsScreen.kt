package com.workshop.ledger.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.DomainProject
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.domain.StayarDerived
import com.workshop.ledger.ui.StableList
import com.workshop.ledger.ui.StayarViewModel
import com.workshop.ledger.ui.components.ConfirmDialog
import com.workshop.ledger.ui.components.HeroCornerVariant
import com.workshop.ledger.ui.components.MoneyText
import com.workshop.ledger.ui.components.SectionBadgeTone
import com.workshop.ledger.ui.components.SectionIconBadge
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarExpandableSection
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.components.rememberStayarPulseAlpha
import com.workshop.ledger.ui.components.stayarAnimatedItem
import com.workshop.ledger.ui.components.stayarStaggerAppear
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsScreen(
    projects: StableList<DomainProject>,
    activeProjectId: String,
    vm: StayarViewModel
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    var newProjName by rememberSaveable { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editEmployer by remember { mutableStateOf("") }
    var editStatus by remember { mutableStateOf("active") }
    var editColorKey by remember { mutableIntStateOf(0) }
    var editBaseHalfHours by remember { mutableIntStateOf(16) }
    var deleteTarget by remember { mutableStateOf<DomainProject?>(null) }

    var multiSummary by remember(projects.size) { mutableStateOf<StayarDerived.MultiProjectSummary?>(null) }
    LaunchedEffect(projects) {
        if (projects.count { !it.isSandbox && it.deletedAt == null && it.status != "archived" } > 1) {
            multiSummary = runCatching { vm.phase5Ops.buildMultiProjectSummary() }.getOrNull()
        } else {
            multiSummary = null
        }
    }

    val colorSwatches = remember(c) {
        listOf(
            c.accent,
            c.accent2,
            c.info,
            c.success,
            c.warn,
            c.danger,
            c.textDim,
            c.borderStrong
        )
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val ms = multiSummary
        if (ms != null && ms.projectCount > 1) {
            item {
                StayarCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.info,
                    startStripeColor = c.info,
                    showBlueprintCorner = true,
                    cornerVariant = HeroCornerVariant.WALLET
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionIconBadge(icon = StayarIcons.Wallet, tone = SectionBadgeTone.CREDIT)
                            Text("خلاصه تجمیعی پروژه‌های فعال", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = c.text)
                        }
                        ProjectBadgeChip("${ExactMath.toFaDigits(ms.projectCount)} پروژه", c.bgElev2, c.info)
                    }
                    StayarDoubleRuleDivider()
                    StayarSubCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کل دریافتی:", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                            MoneyText(amount = ms.totalReceipts, fontSize = 13.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("سود قابل تقسیم کل:", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                            MoneyText(amount = ms.profit, signed = true, colored = true, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        // Create & Templates Card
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
                    SectionIconBadge(icon = StayarIcons.Folder, tone = SectionBadgeTone.GOLD)
                    Column {
                        Text(
                            text = "ساخت پروژه جدید یا کارگاه تمرینی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.text
                        )
                        Text(
                            text = "مدیریت و جابه‌جایی بین کارگاه‌های ساختمانی",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textDim
                        )
                    }
                }
                OutlinedTextField(
                    value = newProjName,
                    onValueChange = { newProjName = it },
                    label = { Text("نام پروژه جدید (مثلاً ساختمان الهیه)...") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.bgElev2,
                        unfocusedContainerColor = c.bgElev2,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.borderStrong
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("projects_new_name_input")
                )
                StayarGradientButton(
                    onClick = {
                        val nameToCreate = newProjName.trim().ifEmpty { "پروژه جدید" }
                        vm.createProject(mode = "empty", name = nameToCreate) {
                            newProjName = ""
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("projects_create_empty_button")
                ) {
                    Icon(StayarIcons.Folder, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.primaryInk)
                    Spacer(Modifier.width(6.dp))
                    Text("ایجاد پروژه خالی", fontWeight = FontWeight.Bold, color = c.primaryInk)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StayarChipButton(
                        onClick = { vm.createProject(mode = "sample", name = null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("projects_create_sample_button")
                    ) {
                        Icon(StayarIcons.AutoAwesome, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ساخت پروژه نمونه", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    StayarChipButton(
                        onClick = { vm.createProject(mode = "sandbox", name = null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("projects_create_sandbox_button")
                    ) {
                        Icon(StayarIcons.Explore, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("محیط تمرینی", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Projects List
        itemsIndexed(projects, key = { _, p -> p.id }) { idx, p ->
            val isActive = p.id == activeProjectId
            val accentSwatch = colorSwatches[p.colorKey.coerceIn(0, colorSwatches.lastIndex)]
            val activeDotPulse = rememberStayarPulseAlpha(
                enabled = isActive,
                minAlpha = 0.4f,
                maxAlpha = 1f,
                durationMs = 1500
            )
            val cardBorder by animateColorAsState(
                targetValue = if (isActive) c.accent else c.border,
                animationSpec = StayarMotion.snappyTween(a11y.reduceMotion),
                label = "proj_card_border_${p.id}"
            )
            StayarCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(stayarAnimatedItem(a11y.reduceMotion))
                    .stayarStaggerAppear(key = "projects_list_${projects.size}", index = idx)
                    .testTag("project_card_${p.id}"),
                borderColor = if (isActive) cardBorder else null,
                startStripeColor = if (p.isSandbox) c.warn else accentSwatch
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .graphicsLayer { alpha = activeDotPulse }
                                    .clip(CircleShape)
                                    .background(accentSwatch)
                            )
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = c.text
                            )
                        }
                        if (!p.employer.isNullOrBlank()) {
                            Text(
                                text = "کارفرما: ${p.employer}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textDim
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isActive) {
                                ProjectBadgeChip(label = "فعال", bg = c.accent, fg = c.onAccent)
                            }
                            if (p.status == "archived") {
                                ProjectBadgeChip(label = DomainStrings.PROJECT_STATUS_LABEL["archived"] ?: "بایگانی", bg = c.bgElev2, fg = c.textDim)
                            }
                            if (p.isSandbox) {
                                ProjectBadgeChip(label = "آزمایشی (Sandbox)", bg = c.warn, fg = Color.White)
                            }
                            if (p.locked) {
                                ProjectBadgeChip(label = "قفل‌شده", bg = c.bgElev2, fg = c.danger)
                            }
                        }
                        Text(
                            text = "مبنای سود: ${if (p.profitBasis == "commitment") "تعهدی" else "نقدی"} • پایه: ${ExactMath.toFaDigits(p.baseHalfHours / 2)} ساعت • اضافه‌کار: ×${ExactMath.toFaDigits(p.overtimeFactor)}",
                            style = NumericTextStyle.copy(fontSize = 11.sp),
                            color = c.textDim
                        )
                    }
                    if (projects.size > 1) {
                        IconButton(
                            onClick = { deleteTarget = p },
                            modifier = Modifier
                                .size(a11y.minTouchTarget)
                                .testTag("project_delete_${p.id}")
                        ) {
                            Icon(StayarIcons.Delete, contentDescription = "حذف پروژه", tint = c.danger)
                        }
                    }
                }

                StayarExpandableSection(visible = editingId == p.id) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = c.border)
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("نام پروژه") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editEmployer,
                            onValueChange = { editEmployer = it },
                            label = { Text("نام کارفرما (اختیاری)") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("active" to "فعال", "archived" to "بایگانی").forEach { (st, lbl) ->
                                val selected = editStatus == st
                                OutlinedButton(
                                    onClick = { editStatus = st },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.borderStrong),
                                    modifier = Modifier.weight(1f).heightIn(min = a11y.minTouchTarget)
                                ) {
                                    Text(lbl, fontWeight = FontWeight.Bold, color = if (selected) c.accent else c.text)
                                }
                            }
                        }
                        Text("ساعت پایه روزانه", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(12 to "۶س", 16 to "۸س", 18 to "۹س", 20 to "۱۰س", 24 to "۱۲س").forEach { (hh, lbl) ->
                                val selected = editBaseHalfHours == hh
                                OutlinedButton(
                                    onClick = { editBaseHalfHours = hh },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.borderStrong),
                                    modifier = Modifier.heightIn(min = a11y.minTouchTarget)
                                ) {
                                    Text(lbl, fontWeight = FontWeight.Bold, color = if (selected) c.accent else c.text, fontSize = 11.sp)
                                }
                            }
                        }
                        Text("برچسب رنگی پروژه", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            colorSwatches.forEachIndexed { idx, swColor ->
                                val selected = editColorKey == idx
                                Surface(
                                    shape = CircleShape,
                                    color = swColor,
                                    border = if (selected) BorderStroke(3.dp, c.text) else BorderStroke(1.dp, c.border),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clickable { editColorKey = idx }
                                ) {
                                    if (selected) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(StayarIcons.Check, contentDescription = "انتخاب‌شده", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        StayarGradientButton(
                            onClick = {
                                vm.updateProjectMetadata(
                                    projectId = p.id,
                                    name = editName,
                                    employer = editEmployer,
                                    status = editStatus,
                                    colorKey = editColorKey,
                                    baseHalfHours = editBaseHalfHours
                                ) {
                                    editingId = null
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("ذخیره مشخصات پروژه", fontWeight = FontWeight.Bold, color = c.primaryInk)
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isActive) {
                        StayarGradientButton(
                            onClick = { vm.switchProject(p.id, p.name) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("project_switch_${p.id}")
                        ) {
                            Text("ورود به پروژه", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.primaryInk)
                        }
                    }

                    StayarChipButton(
                        onClick = {
                            if (editingId == p.id) {
                                editingId = null
                            } else {
                                editingId = p.id
                                editName = p.name
                                editEmployer = p.employer.orEmpty()
                                editStatus = p.status
                                editColorKey = p.colorKey
                                editBaseHalfHours = p.baseHalfHours
                            }
                        }
                    ) {
                        Icon(StayarIcons.Edit, contentDescription = null, tint = c.text, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ویرایش مشخصات", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    StayarChipButton(
                        onClick = {
                            vm.cloneProjectStructure(p.id, "${p.name} (تکثیر ساختار)")
                        },
                        modifier = Modifier.testTag("project_clone_${p.id}")
                    ) {
                        Text("تکثیر ساختار", color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    if (p.isSandbox) {
                        StayarChipButton(
                            onClick = {
                                val cleanRealName = p.name.replace("(محیط تمرینی)", "").trim()
                                vm.graduateSandbox(p.id, cleanRealName)
                            },
                            borderColor = c.success,
                            contentColor = c.success,
                            modifier = Modifier.testTag("project_graduate_${p.id}")
                        ) {
                            Icon(StayarIcons.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تبدیل به پروژه واقعی", color = c.success, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        var deleteImpact by remember(target.id) {
            mutableStateOf<com.workshop.ledger.domain.StayarDomainHelpers.EntityDeleteImpact?>(null)
        }
        LaunchedEffect(target.id) {
            deleteImpact = vm.getProjectDeleteImpact(target.id)
        }
        val impactLine = deleteImpact?.takeIf { it.totalAffected > 0 }?.let { imp ->
            "\n\nسوابق داخل پروژه که حذف می‌شوند: ${imp.details.joinToString(" • ")}"
        }.orEmpty()
        ConfirmDialog(
            title = "حذف پروژه «${target.name}»",
            message = "آیا از حذف کامل این پروژه و تمام تراکنش‌های داخل آن اطمینان دارید؟$impactLine",
            confirmText = "بله، پروژه حذف شود",
            danger = true,
            onCancel = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                vm.deleteProjectById(target.id, target.name)
            }
        )
    }
}

@Composable
private fun ProjectBadgeChip(label: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
