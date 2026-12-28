package com.workshop.ledger.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.theme.LocalPrivacyMode
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.NumericTextStyle
import java.math.BigInteger
import kotlin.math.roundToInt

/**
 * Formats an integer Toman amount for display, respecting confidential ("•••") mode.
 */
fun formattedFa(amount: Long, confidential: Boolean, showPlus: Boolean = false): String =
    if (confidential) "•••" else ExactMath.formatMoneyFa(amount, showPlus = showPlus)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyInput(
    value: String,
    onChange: (String) -> Unit,
    label: String? = null,
    required: Boolean = false,
    placeholder: String = "مثلاً ۲٬۵۰۰٬۰۰۰",
    enabled: Boolean = true,
    testTag: String = "money_input",
    modifier: Modifier = Modifier,
    showKeypadToggle: Boolean = true,
    defaultKeypadOpen: Boolean = false,
    errorText: String? = null
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current

    var warnClamp by remember { mutableStateOf(false) }
    var warnDec by remember { mutableStateOf(false) }
    var keypadOpen by remember(testTag, defaultKeypadOpen) { mutableStateOf(defaultKeypadOpen) }
    var useSystemKeyboard by remember { mutableStateOf(true) }
    var peekingField by remember { mutableStateOf(false) }
    var opMode by remember(testTag) { mutableStateOf("keypad") } // "keypad" | "mul" | "sum"
    var mulHalfQty by remember(testTag) { mutableIntStateOf(2) }
    var sumItems by remember(testTag) { mutableStateOf<List<Long>>(emptyList()) }

    // Shake animation on error (skipped when reduceMotion is active)
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(errorText, a11y.reduceMotion) {
        if (!errorText.isNullOrBlank() && !a11y.reduceMotion) {
            val hops = listOf(-12f, 12f, -8f, 8f, -4f, 0f)
            hops.forEach { target ->
                shakeOffset.animateTo(target, tween(durationMillis = 45))
            }
        } else {
            shakeOffset.snapTo(0f)
        }
    }

    val parsed = remember(value) { ExactMath.parseMoneyV2(value, "live") }
    val hasValue = value.isNotBlank() && !parsed.isEmpty
    val isMasked = privacyMode && !peekingField && hasValue
    val displayText = remember(hasValue, isMasked, parsed.formattedFa) {
        when {
            !hasValue -> ""
            isMasked -> "•••"
            else -> parsed.formattedFa
        }
    }
    val magLabel = remember(parsed.amount, hasValue) {
        if (hasValue && parsed.amount > 0L) ExactMath.magLabel(parsed.amount) else null
    }

    fun commitAmount(nextAmount: Long) {
        val clamped = nextAmount.coerceIn(0L, ExactMath.MAX_MONEY)
        warnClamp = nextAmount > ExactMath.MAX_MONEY
        warnDec = false
        if (clamped == 0L && nextAmount <= 0L) {
            onChange("")
        } else {
            onChange(clamped.toString())
        }
    }

    fun appendDigits(suffix: String) {
        val curDigits = if (hasValue && parsed.amount > 0L) parsed.amount.toString() else ""
        val combined = (curDigits + suffix).trimStart('0').ifEmpty { "0" }
        val parsedNext = ExactMath.parseMoneyV2(combined, "live")
        warnClamp = parsedNext.clamped
        warnDec = false
        onChange(parsedNext.amount.toString())
    }

    fun backspaceDigit() {
        val curDigits = if (hasValue) parsed.amount.toString() else ""
        if (curDigits.length <= 1) {
            warnClamp = false
            onChange("")
        } else {
            val dropped = curDigits.dropLast(1)
            onChange(dropped)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (label != null || showKeypadToggle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (label != null) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        if (required) {
                            Text(
                                text = "*",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.danger
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = magLabel != null && !isMasked,
                        enter = StayarMotion.popEnter(a11y.reduceMotion),
                        exit = StayarMotion.popExit(a11y.reduceMotion)
                    ) {
                        magLabel?.let { mag ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.bgElev2,
                                border = BorderStroke(1.dp, c.borderStrong)
                            ) {
                                Text(
                                    text = mag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = c.text,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (showKeypadToggle && enabled) {
                        Surface(
                            onClick = { keypadOpen = !keypadOpen },
                            shape = RoundedCornerShape(999.dp),
                            color = if (keypadOpen) c.primaryBg else c.bgElev,
                            border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, if (keypadOpen) c.primaryBg else c.borderStrong),
                            modifier = Modifier.testTag("${testTag}_keypad_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Dialpad,
                                    contentDescription = "ورودی هوشمند مبلغ",
                                    tint = if (keypadOpen) c.primaryInk else c.textDim,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (keypadOpen) "بستن کیپد" else "کیپد مبلغ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (keypadOpen) c.primaryInk else c.textDim
                                )
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = TextFieldValue(
                    text = displayText,
                    selection = TextRange(displayText.length)
                ),
                onValueChange = { nextField ->
                    if (!enabled || isMasked) return@OutlinedTextField
                    val raw = nextField.text
                    if (raw.isBlank()) {
                        warnClamp = false
                        warnDec = false
                        onChange("")
                    } else if (raw.contains("هزار") || raw.contains("میلیون") || raw.contains("میلیارد")) {
                        val expr = ExactMath.parseMoneyExpr(raw)
                        if (expr.valid) {
                            warnClamp = false
                            warnDec = expr.rounded
                            onChange(expr.amount.toString())
                        }
                    } else {
                        val next = ExactMath.parseMoneyV2(raw, "live")
                        warnClamp = next.clamped
                        warnDec = next.hadDecimals
                        if (next.isEmpty) {
                            onChange("")
                        } else {
                            onChange(next.amount.toString())
                        }
                    }
                },
                enabled = enabled,
                readOnly = keypadOpen && !useSystemKeyboard,
                singleLine = true,
                isError = !errorText.isNullOrBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                placeholder = {
                    Text(
                        text = placeholder,
                        style = NumericTextStyle.copy(fontSize = 14.sp),
                        color = c.textMute,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                },
                leadingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        Text(
                            text = "تومان",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = c.textDim,
                            modifier = Modifier
                                .background(c.bg, RoundedCornerShape(6.dp))
                                .border(a11y.cardBorderWidth, c.border, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        if (privacyMode && hasValue) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = c.bgElev,
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                peekingField = true
                                                tryAwaitRelease()
                                                peekingField = false
                                            }
                                        )
                                    }
                                    .testTag("${testTag}_peek_eye")
                            ) {
                                Icon(
                                    imageVector = if (peekingField) StayarIcons.Visibility else StayarIcons.VisibilityOff,
                                    contentDescription = "نگه دارید تا مبلغ نمایش داده شود",
                                    tint = c.accent,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                },
                trailingIcon = if (enabled && hasValue && !isMasked) {
                    {
                        IconButton(
                            onClick = {
                                warnClamp = false
                                warnDec = false
                                onChange("")
                            },
                            modifier = Modifier.testTag("${testTag}_clear")
                        ) {
                            Icon(
                                imageVector = StayarIcons.Close,
                                contentDescription = "پاک کردن مبلغ",
                                tint = c.textDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                textStyle = NumericTextStyle.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.text,
                    textAlign = TextAlign.Start
                ),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.bg,
                    unfocusedContainerColor = c.bg,
                    disabledContainerColor = c.bgElev2,
                    focusedBorderColor = if (!errorText.isNullOrBlank()) c.debitAccent else c.focusRing,
                    unfocusedBorderColor = if (!errorText.isNullOrBlank()) c.debitAccent else c.borderStrong,
                    cursorColor = c.focusRing
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = a11y.minTouchTarget.coerceAtLeast(56.dp))
                    .testTag(testTag)
            )
        }

        // Custom Smart Money Keypad ("ورودی هوشمند مبلغ")
        AnimatedVisibility(visible = keypadOpen && enabled) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.bgElev,
                border = BorderStroke(a11y.cardBorderWidth, c.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTag}_keypad_panel")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ورودی هوشمند مبلغ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = c.textDim
                        )
                        Surface(
                            onClick = { useSystemKeyboard = !useSystemKeyboard },
                            shape = RoundedCornerShape(6.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Keyboard,
                                    contentDescription = null,
                                    tint = c.textDim,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (useSystemKeyboard) "فقط کیپد هوشمند" else "صفحه‌کلید سیستم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.text
                                )
                            }
                        }
                    }

                    // Quick Workshop Increment Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KeypadChip(
                            label = "+۵۰ هزار",
                            onClick = { commitAmount(parsed.amount + 50_000L) },
                            modifier = Modifier.weight(1f)
                        )
                        KeypadChip(
                            label = "+۱۰۰ هزار",
                            onClick = { commitAmount(parsed.amount + 100_000L) },
                            modifier = Modifier.weight(1f)
                        )
                        KeypadChip(
                            label = "+۱ میلیون",
                            onClick = { commitAmount(parsed.amount + 1_000_000L) },
                            modifier = Modifier.weight(1f)
                        )
                        KeypadChip(
                            label = "×۲",
                            onClick = { commitAmount(parsed.amount * 2L) },
                            modifier = Modifier.weight(0.7f)
                        )
                    }

                    // Digits Grid (1..9, 000, 0, 000000, Backspace)
                    val rows = listOf(
                        listOf("1" to "۱", "2" to "۲", "3" to "۳"),
                        listOf("4" to "۴", "5" to "۵", "6" to "۶"),
                        listOf("7" to "۷", "8" to "۸", "9" to "۹")
                    )
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { (en, fa) ->
                                KeypadKeyButton(
                                    label = fa,
                                    onClick = { appendDigits(en) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KeypadKeyButton(
                            label = "۰۰۰",
                            onClick = { appendDigits("000") },
                            accented = true,
                            modifier = Modifier.weight(1f)
                        )
                        KeypadKeyButton(
                            label = "۰",
                            onClick = { appendDigits("0") },
                            modifier = Modifier.weight(1f)
                        )
                        KeypadKeyButton(
                            label = "۰۰۰٬۰۰۰",
                            onClick = { appendDigits("000000") },
                            accented = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { backspaceDigit() },
                            shape = RoundedCornerShape(8.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = a11y.minTouchTarget)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = StayarIcons.Backspace,
                                    contentDescription = "پاک کردن یک رقم",
                                    tint = c.text,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        KeypadChip(
                            label = "پاک",
                            onClick = {
                                warnClamp = false
                                warnDec = false
                                onChange("")
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = { keypadOpen = false },
                            shape = RoundedCornerShape(10.dp),
                            color = c.primaryBg,
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = a11y.minTouchTarget.coerceAtLeast(52.dp))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تایید",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = c.primaryInk
                                )
                            }
                        }
                    }

                    // Stayar Smart Ops Bar: Keypad / Multiply ("ضرب") / Running Sum ("جمع")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabs = listOf(
                            "keypad" to "کیپد",
                            "mul" to "ضرب",
                            "sum" to if (sumItems.isEmpty()) "جمع" else "جمع (${ExactMath.toFaDigits(sumItems.size)})"
                        )
                        tabs.forEach { (key, title) ->
                            val selected = opMode == key
                            Surface(
                                onClick = { opMode = if (selected && key != "keypad") "keypad" else key },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) c.primaryBg else c.bgElev2,
                                border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, if (selected) c.primaryBg else c.borderStrong),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = a11y.minTouchTarget)
                                    .testTag("${testTag}_op_$key")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = if (selected) c.primaryInk else c.text
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = opMode == "mul") {
                        val qtyText = if (mulHalfQty % 2 == 0) {
                            ExactMath.toFaDigits(mulHalfQty / 2)
                        } else {
                            "${ExactMath.toFaDigits(mulHalfQty / 2)}٫۵"
                        }
                        val unitAmt = if (hasValue) parsed.amount else 0L
                        val mulRaw = ExactMath.roundJsDiv(
                            BigInteger.valueOf(unitAmt).multiply(BigInteger.valueOf(mulHalfQty.toLong())),
                            ExactMath.B2
                        )
                        val mulProduct = mulRaw.coerceAtMost(ExactMath.MAX_MONEY_BI).toLong()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTag}_mul_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "محاسبه مضرب / تعداد",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = c.textDim
                                    )
                                    Text(
                                        text = "$qtyText × ${ExactMath.formatMoneyFa(unitAmt)} = ${ExactMath.formatMoneyFa(mulProduct)}",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                                        color = c.accent
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    KeypadChip(
                                        label = "−۱",
                                        onClick = { mulHalfQty = (mulHalfQty - 2).coerceAtLeast(1) },
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    KeypadChip(
                                        label = "−۰٫۵",
                                        onClick = { mulHalfQty = (mulHalfQty - 1).coerceAtLeast(1) },
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    KeypadChip(
                                        label = "+۰٫۵",
                                        onClick = { mulHalfQty = (mulHalfQty + 1).coerceAtMost(200) },
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    KeypadChip(
                                        label = "+۱",
                                        onClick = { mulHalfQty = (mulHalfQty + 2).coerceAtMost(200) },
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    Surface(
                                        onClick = {
                                            commitAmount(mulProduct)
                                            mulHalfQty = 2
                                            opMode = "keypad"
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = c.primaryBg,
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .heightIn(min = a11y.minTouchTarget)
                                            .testTag("${testTag}_mul_apply")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "اعمال",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = c.primaryInk
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = opMode == "sum") {
                        val currentAmt = if (hasValue) parsed.amount else 0L
                        val sumListTotal = sumItems.fold(BigInteger.ZERO) { acc, v -> acc.add(BigInteger.valueOf(v)) }
                        val combinedTotal = sumListTotal.add(BigInteger.valueOf(currentAmt))
                            .coerceAtMost(ExactMath.MAX_MONEY_BI)
                            .toLong()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = c.bgElev2,
                            border = BorderStroke(1.dp, c.borderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTag}_sum_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (sumItems.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        sumItems.forEachIndexed { idx, itemAmt ->
                                            Surface(
                                                onClick = {
                                                    sumItems = sumItems.filterIndexed { i, _ -> i != idx }
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                color = c.bgElev,
                                                border = BorderStroke(1.dp, c.borderStrong)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = ExactMath.formatMoneyFa(itemAmt),
                                                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                        color = c.text
                                                    )
                                                    Icon(
                                                        imageVector = StayarIcons.Close,
                                                        contentDescription = "حذف از جمع",
                                                        tint = c.textDim,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "جمع کل فعلی:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = c.textDim
                                    )
                                    Text(
                                        text = "${ExactMath.formatMoneyFa(combinedTotal)} تومان",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                                        color = c.accent
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    KeypadChip(
                                        label = "افزودن به جمع",
                                        onClick = {
                                            if (currentAmt > 0L) {
                                                sumItems = sumItems + currentAmt
                                                warnClamp = false
                                                warnDec = false
                                                onChange("")
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .testTag("${testTag}_sum_add")
                                    )
                                    KeypadChip(
                                        label = "پاک کردن",
                                        onClick = { sumItems = emptyList() },
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .testTag("${testTag}_sum_clear")
                                    )
                                    Surface(
                                        onClick = {
                                            commitAmount(combinedTotal)
                                            sumItems = emptyList()
                                            opMode = "keypad"
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = c.primaryBg,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = a11y.minTouchTarget)
                                            .testTag("${testTag}_sum_apply")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "اعمال",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = c.primaryInk
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !errorText.isNullOrBlank(),
            enter = StayarMotion.sectionEnter(a11y.reduceMotion),
            exit = StayarMotion.sectionExit(a11y.reduceMotion)
        ) {
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = c.debit,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        AnimatedVisibility(
            visible = !isMasked && hasValue && parsed.amount > 0L,
            enter = StayarMotion.sectionEnter(a11y.reduceMotion),
            exit = StayarMotion.sectionExit(a11y.reduceMotion)
        ) {
            Text(
                text = "معادل حروف: ${ExactMath.numToFaWord(parsed.amount, withUnit = true)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = c.textDim,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        AnimatedVisibility(
            visible = warnClamp,
            enter = StayarMotion.sectionEnter(a11y.reduceMotion),
            exit = StayarMotion.sectionExit(a11y.reduceMotion)
        ) {
            Text(
                text = "هشدار: مبلغ به سقف مجاز (۹۹۹٬۹۹۹٬۹۹۹٬۹۹۹ تومان) محدود شد.",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = c.warn,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        AnimatedVisibility(
            visible = warnDec,
            enter = StayarMotion.sectionEnter(a11y.reduceMotion),
            exit = StayarMotion.sectionExit(a11y.reduceMotion)
        ) {
            Text(
                text = "توجه: مبالغ به تومان صحیح ثبت می‌شوند و بخش اعشاری نادیده گرفته شد.",
                style = MaterialTheme.typography.labelSmall,
                color = c.textDim,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun KeypadKeyButton(
    label: String,
    onClick: () -> Unit,
    accented: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hasLip = !c.isSunMode
    val lipHeight = if (hasLip) 2.dp else 0.dp
    val shift by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (pressed && hasLip) lipHeight else 0.dp,
        animationSpec = if (a11y.reduceMotion) androidx.compose.animation.core.snap() else tween(95),
        label = "key_shift"
    )
    val shape = RoundedCornerShape(10.dp)
    androidx.compose.foundation.layout.Box(
        propagateMinConstraints = true,
        modifier = modifier.padding(bottom = lipHeight)
    ) {
        if (hasLip) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = lipHeight)
                    .background(c.keyLip, shape)
            )
        }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = if (accented) c.bgElev2 else c.keyBg,
            border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.keyBorder),
            modifier = Modifier
                .offset(y = shift)
                .heightIn(min = a11y.minTouchTarget.coerceAtLeast(52.dp))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = NumericTextStyle.copy(
                        fontSize = if (accented) 14.sp else 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = c.text
                )
            }
        }
    }
}

@Composable
private fun KeypadChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = c.bgElev,
        border = BorderStroke(if (c.isSunMode) 2.dp else 1.dp, c.borderStrong),
        modifier = modifier.heightIn(min = a11y.minTouchTarget)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = c.text
            )
        }
    }
}

@Composable
fun MoneyText(
    amount: Long,
    signed: Boolean = false,
    colored: Boolean = false,
    withUnit: Boolean = true,
    compact: Boolean = false,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    colorOverride: Color? = null,
    allowPeek: Boolean = true,
    prefixText: String? = null,
    wrapUnitBelow: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val privacyMode = LocalPrivacyMode.current
    var peeking by remember { mutableStateOf(false) }
    val hideNow = privacyMode && !peeking

    val resolvedColor = colorOverride ?: when {
        !colored -> c.text
        amount < 0L -> c.debit
        amount > 0L -> c.credit
        else -> c.textDim
    }
    val formatted = remember(amount, signed, compact, hideNow) {
        when {
            hideNow -> "•••"
            compact -> formatCompactMoneyFa(amount, showPlus = signed)
            else -> ExactMath.formatMoneyFa(amount, showPlus = signed)
        }
    }
    val hasPersianWords = remember(formatted) {
        formatted.any { it in '\u0600'..'\u06FF' }
    }

    val peekModifier = if (privacyMode && allowPeek) {
        modifier.pointerInput(amount) {
            detectTapGestures(
                onPress = {
                    peeking = true
                    tryAwaitRelease()
                    peeking = false
                }
            )
        }
    } else {
        modifier
    }

    @Composable
    fun AmountPart() {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!prefixText.isNullOrBlank() && !hideNow) {
                Text(
                    text = prefixText,
                    style = NumericTextStyle.copy(
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        color = resolvedColor
                    ),
                    maxLines = 1
                )
            }
            CompositionLocalProvider(
                LocalLayoutDirection provides if (hasPersianWords) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                AnimatedContent(
                    targetState = hideNow,
                    transitionSpec = { StayarMotion.popEnter(a11y.reduceMotion) togetherWith StayarMotion.popExit(a11y.reduceMotion) },
                    label = "money_privacy_fade"
                ) { masked ->
                    Text(
                        text = if (masked) "•••" else formatted,
                        style = NumericTextStyle.copy(
                            fontSize = fontSize,
                            fontWeight = fontWeight,
                            color = resolvedColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    @Composable
    fun UnitPart() {
        val unitSp = if (wrapUnitBelow) (fontSize.value.toInt() * 4 / 5).coerceAtLeast(12).sp else (fontSize.value.toInt() * 3 / 4).coerceAtLeast(12).sp
        Text(
            text = "تومان",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = unitSp,
                fontWeight = if (wrapUnitBelow) fontWeight else FontWeight.SemiBold
            ),
            color = if (wrapUnitBelow) resolvedColor else resolvedColor.copy(alpha = 0.85f),
            maxLines = 1
        )
    }

    if (wrapUnitBelow) {
        Column(
            modifier = peekModifier,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            AmountPart()
            if (withUnit && !hideNow) {
                UnitPart()
            }
        }
    } else {
        Row(
            modifier = peekModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AmountPart()
            if (withUnit && !hideNow) {
                UnitPart()
            }
        }
    }
}

fun formatCompactMoneyFa(amount: Long, showPlus: Boolean = false): String =
    ExactMath.formatCompactMoneyFa(amount).let { base ->
        if (showPlus && amount > 0L) "+$base" else base
    }
