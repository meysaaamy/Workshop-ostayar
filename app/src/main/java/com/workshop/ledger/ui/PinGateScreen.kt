package com.workshop.ledger.ui

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.workshop.ledger.ui.icons.StayarIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.ExactMath
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarChipButton
import com.workshop.ledger.ui.components.StayarDoubleRuleDivider
import com.workshop.ledger.ui.components.StayarEmblem
import com.workshop.ledger.ui.components.StayarGradientButton
import com.workshop.ledger.ui.components.StayarSubCard
import com.workshop.ledger.ui.theme.LocalStayarColors
import com.workshop.ledger.ui.theme.MonoCodeTextStyle
import com.workshop.ledger.ui.theme.NumericTextStyle
import com.workshop.ledger.ui.theme.StayarGradients
import kotlinx.coroutines.delay

object StayarBiometricHelper {
    fun allowedAuthenticators(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            @Suppress("DEPRECATION")
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }

    fun checkCapability(context: Context): Int =
        runCatching { BiometricManager.from(context).canAuthenticate(allowedAuthenticators()) }
            .getOrDefault(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)

    tailrec fun findFragmentActivity(context: Context): FragmentActivity? = when (context) {
        is FragmentActivity -> context
        is ContextWrapper -> findFragmentActivity(context.baseContext)
        else -> null
    }

    fun launchPrompt(
        context: Context,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = findFragmentActivity(context)
        if (activity == null) {
            onError("پنجره احراز هویت بیومتریک در دسترس نیست")
            return
        }
        val capability = checkCapability(context)
        if (capability != BiometricManager.BIOMETRIC_SUCCESS) {
            val msg = when (capability) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "اثر انگشت یا قفل صفحه روی دستگاه تنظیم نشده است"
                else -> "احراز هویت بیومتریک روی این دستگاه در دسترس نیست"
            }
            onError(msg)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onError(errString.toString().ifBlank { "احراز هویت بیومتریک لغو شد" })
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("تأیید هویت ناموفق بود؛ دوباره تلاش کنید")
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ورود امن به اوستاغلام")
            .setSubtitle("برای دسترسی به دفتر حساب کارگاه احراز هویت کنید")
            .setAllowedAuthenticators(allowedAuthenticators())
            .build()
        prompt.authenticate(info)
    }
}

@Composable
fun PinGateScreen(
    vm: StayarViewModel,
    hasPin: Boolean = true,
    biometricEnabled: Boolean = false,
    initialLockedUntilMs: Long? = null
) {
    val c = LocalStayarColors.current
    val context = LocalContext.current
    var pinEntry by remember { mutableStateOf("") }
    var authErr by remember { mutableStateOf("") }
    var lockedRemainingMs by remember {
        mutableLongStateOf(
            ((initialLockedUntilMs ?: 0L) - System.currentTimeMillis()).coerceAtLeast(0L)
        )
    }
    var recoveryMode by remember { mutableStateOf(false) }
    var recoveryCodeInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }

    LaunchedEffect(lockedRemainingMs) {
        if (lockedRemainingMs > 0L) {
            delay(1000L)
            lockedRemainingMs = (lockedRemainingMs - 1000L).coerceAtLeast(0L)
            if (lockedRemainingMs == 0L) {
                authErr = ""
            }
        }
    }

    fun triggerBiometric() {
        authErr = ""
        StayarBiometricHelper.launchPrompt(
            context = context,
            onSuccess = { vm.unlockWithBiometricSuccess() },
            onError = { msg -> authErr = msg }
        )
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) {
            if (StayarBiometricHelper.checkCapability(context) == BiometricManager.BIOMETRIC_SUCCESS) {
                triggerBiometric()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StayarGradients.pinBackdropBrush(c))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        StayarCard(
            startStripeColor = c.brandGold,
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(StayarGradients.pinHaloBrush(c))
                ) {
                    if (recoveryMode) {
                        Icon(
                            imageVector = StayarIcons.VpnKey,
                            contentDescription = "بازیابی رمز عبور",
                            tint = c.accent,
                            modifier = Modifier.size(40.dp)
                        )
                    } else {
                        StayarEmblem(size = 64.dp)
                        if (biometricEnabled) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(c.bgElev)
                            ) {
                                Icon(
                                    imageVector = StayarIcons.LottieFingerprint,
                                    contentDescription = "قفل بیومتریک فعال",
                                    tint = c.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (recoveryMode) "بازیابی رمز عبور اوستاغلام" else "قفل امنیتی اوستاغلام",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.text
                )
                StayarDoubleRuleDivider()

                if (!recoveryMode) {
                    Text(
                        text = when {
                            hasPin && biometricEnabled -> "برای مشاهده اطلاعات مالی، رمز ورود را وارد کنید یا با اثر انگشت / قفل دستگاه وارد شوید."
                            biometricEnabled -> "برای مشاهده اطلاعات مالی، با اثر انگشت یا قفل دستگاه احراز هویت کنید."
                            else -> "برای مشاهده اطلاعات مالی کارگاه، رمز عبور را وارد کنید."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textDim,
                        textAlign = TextAlign.Center
                    )

                    if (hasPin) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = pinEntry,
                                onValueChange = {
                                    pinEntry = it
                                    authErr = ""
                                },
                                placeholder = {
                                    Text(
                                        text = "رمز ورود...",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center
                                    )
                                },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                enabled = lockedRemainingMs <= 0L,
                                textStyle = NumericTextStyle.copy(
                                    fontSize = 18.sp,
                                    color = c.text,
                                    textAlign = TextAlign.Center
                                ),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = c.bgElev2,
                                    unfocusedContainerColor = c.bgElev2,
                                    focusedBorderColor = c.accent,
                                    unfocusedBorderColor = c.borderStrong
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pin_gate_input")
                            )
                        }
                    }

                    if (lockedRemainingMs > 0L) {
                        val sec = ((lockedRemainingMs + 999L) / 1000L).coerceAtLeast(1L)
                        val timeText = if (sec < 60L) {
                            "${ExactMath.toFaDigits(sec)} ثانیه"
                        } else {
                            val min = sec / 60L
                            val remS = sec % 60L
                            "${ExactMath.toFaDigits(min)} دقیقه و ${ExactMath.toFaDigits(remS)} ثانیه"
                        }
                        StayarSubCard(
                            borderColor = c.danger,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = DomainStrings.pinLocked(timeText),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = c.danger,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (authErr.isNotEmpty()) {
                        Text(
                            text = authErr,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.danger,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (hasPin) {
                        StayarGradientButton(
                            onClick = {
                                vm.verifyPinWithLockout(pinEntry) { res ->
                                    if (!res.success) {
                                        lockedRemainingMs = res.lockedRemainingMs
                                        authErr = res.errorMessage ?: "رمز واردشده صحیح نیست"
                                    }
                                }
                            },
                            enabled = lockedRemainingMs <= 0L && pinEntry.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pin_gate_unlock")
                        ) {
                            Text("بازگشایی برنامه", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (biometricEnabled) {
                        StayarChipButton(
                            onClick = { triggerBiometric() },
                            shape = RoundedCornerShape(10.dp),
                            borderColor = c.accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("biometric_gate_unlock")
                        ) {
                            Icon(
                                imageVector = StayarIcons.LottieFingerprint,
                                contentDescription = "تأیید بیومتریک",
                                tint = c.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("تأیید با اثر انگشت / قفل دستگاه", color = c.accent, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (hasPin) {
                        TextButton(
                            onClick = {
                                authErr = ""
                                recoveryMode = true
                            },
                            modifier = Modifier.testTag("pin_forgot_button")
                        ) {
                            Text("PIN را فراموش کرده‌ام", color = c.textDim, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = "کد بازیابی ۱۲ کاراکتری را که هنگام تنظیم PIN ذخیره کرده‌اید وارد کنید و در صورت تمایل رمز جدید تعیین نمایید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textDim,
                        textAlign = TextAlign.Center
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = recoveryCodeInput,
                            onValueChange = {
                                recoveryCodeInput = it
                                authErr = ""
                            },
                            placeholder = {
                                Text("کد بازیابی ۱۲ کاراکتری...", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            },
                            singleLine = true,
                            textStyle = MonoCodeTextStyle.copy(fontSize = 15.sp, color = c.text, textAlign = TextAlign.Center),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("pin_recovery_code_input")
                        )
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = newPinInput,
                            onValueChange = { newPinInput = it },
                            placeholder = {
                                Text("رمز جدید (خالی = حذف قفل)", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            textStyle = NumericTextStyle.copy(fontSize = 16.sp, color = c.text, textAlign = TextAlign.Center),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("pin_recovery_new_pin_input")
                        )
                    }
                    if (authErr.isNotEmpty()) {
                        Text(authErr, color = c.danger, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    StayarGradientButton(
                        onClick = {
                            vm.resetPinWithRecoveryCode(recoveryCodeInput, newPinInput) { ok ->
                                if (!ok) authErr = "کد بازیابی نادرست است"
                            }
                        },
                        enabled = recoveryCodeInput.trim().length >= 8,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تأیید کد بازیابی و ورود", fontWeight = FontWeight.Bold)
                    }
                    StayarChipButton(
                        onClick = {
                            authErr = ""
                            recoveryMode = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("بازگشت", color = c.text, fontWeight = FontWeight.Bold)
                    }
                }

                StayarDoubleRuleDivider()
                Text(
                    text = DomainStrings.PIN_SCOPE,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMute,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
