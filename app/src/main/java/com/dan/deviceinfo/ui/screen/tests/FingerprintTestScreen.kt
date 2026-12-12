@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

private enum class BiometricScanState {
    READY,
    NOT_ENROLLED,
    UNAVAILABLE,
    AUTHENTICATED,
    ERROR
}

@Composable
fun FingerprintTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val hasHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    }

    var scanState by remember {
        mutableStateOf(
            if (!hasHardware) {
                BiometricScanState.UNAVAILABLE
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(BiometricManager::class.java)
                when (bm?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricScanState.READY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricScanState.NOT_ENROLLED
                    else -> BiometricScanState.UNAVAILABLE
                }
            } else {
                BiometricScanState.READY
            }
        )
    }

    var statusMessage by remember {
        mutableStateOf(
            when (scanState) {
                BiometricScanState.READY -> context.getString(R.string.fp_scan_prompt)
                BiometricScanState.NOT_ENROLLED -> context.getString(R.string.fp_not_enrolled_desc)
                BiometricScanState.UNAVAILABLE -> context.getString(R.string.fp_no_sensor)
                else -> ""
            }
        )
    }

    var activeCancellation by remember { mutableStateOf<CancellationSignal?>(null) }

    fun triggerBiometricPrompt() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || activity == null) {
            statusMessage = context.getString(R.string.fp_prompt_unsupported)
            return
        }

        runCatching {
            activeCancellation?.cancel()
            val signal = CancellationSignal()
            activeCancellation = signal

            val executor = activity.mainExecutor
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(context.getString(R.string.test_title_fingerprint))
                .setSubtitle(context.getString(R.string.fp_prompt_subtitle))
                .setNegativeButton(context.getString(R.string.btn_cancel), executor) { _, _ ->
                    statusMessage = context.getString(R.string.fp_scan_cancelled)
                }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            }

            builder.build().authenticate(
                signal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        scanState = BiometricScanState.AUTHENTICATED
                        statusMessage = context.getString(R.string.fp_auth_ok)
                    }

                    override fun onAuthenticationFailed() {
                        statusMessage = context.getString(R.string.fp_auth_fail)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (scanState != BiometricScanState.AUTHENTICATED) {
                            statusMessage = errString?.toString() ?: context.getString(R.string.fp_scan_failed)
                        }
                    }
                }
            )
        }.onFailure { e ->
            scanState = BiometricScanState.ERROR
            statusMessage = context.getString(
                R.string.fp_prompt_open_failed,
                e.localizedMessage ?: context.getString(R.string.fp_no_permission)
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeCancellation?.cancel() }
        }
    }

    val isAuthenticated = scanState == BiometricScanState.AUTHENTICATED

    TestDetailScaffold(
        title = stringResource(R.string.test_title_fingerprint),
        isPassEnabled = isAuthenticated,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = when (scanState) {
                    BiometricScanState.AUTHENTICATED -> MaterialTheme.colorScheme.primaryContainer
                    BiometricScanState.ERROR -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(136.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = if (isAuthenticated) "check" else "fingerprint",
                        size = 56.dp,
                        tint = when (scanState) {
                            BiometricScanState.AUTHENTICATED -> MaterialTheme.colorScheme.onPrimaryContainer
                            BiometricScanState.ERROR -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = when (scanState) {
                    BiometricScanState.AUTHENTICATED -> stringResource(R.string.fp_status_working)
                    BiometricScanState.NOT_ENROLLED -> stringResource(R.string.fp_status_not_enrolled)
                    BiometricScanState.UNAVAILABLE -> stringResource(R.string.test_result_unavailable)
                    else -> stringResource(R.string.fp_status_sensor)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp)
            )

            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )

            if (scanState == BiometricScanState.READY || scanState == BiometricScanState.ERROR) {
                FilledTonalButton(
                    onClick = { triggerBiometricPrompt() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.padding(top = 20.dp)
                ) {
                    Text(stringResource(R.string.fp_scan_button))
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}