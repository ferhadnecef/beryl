package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun VaultBiometricButton(
    onAuthenticated: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissed: () -> Unit = {},
) {
    if (!rememberVaultBiometricAvailable()) {
        LaunchedEffect(Unit) { onDismissed() }
        return
    }

    var promptTrigger by rememberSaveable { mutableIntStateOf(value = 1) }
    VaultBiometricPrompt(
        title = stringResource(R.string.open_vault),
        negativeButtonText = stringResource(R.string.use_vault_pin),
        trigger = promptTrigger,
        onResult = { authenticated ->
            if (authenticated) onAuthenticated() else onDismissed()
        },
    )

    TextButton(
        modifier = modifier,
        onClick = { promptTrigger++ },
    ) {
        Icon(
            imageVector = NextIcons.Fingerprint,
            contentDescription = null,
        )
        Spacer(Modifier.size(8.dp))
        Text(text = stringResource(R.string.unlock_with_biometrics))
    }
}

@Composable
internal fun rememberVaultBiometricAvailable(): Boolean {
    val activity = LocalActivity.current as? FragmentActivity ?: return false
    val manager = remember(activity) { BiometricManager.from(activity) }
    var available by remember(manager) {
        mutableStateOf(
            value = manager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS,
        )
    }
    LifecycleResumeEffect(key1 = manager) {
        available = manager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
        onPauseOrDispose {}
    }
    return available
}

@Composable
internal fun VaultBiometricPrompt(
    title: String,
    negativeButtonText: String,
    onResult: (Boolean) -> Unit,
    trigger: Int = 1,
) {
    val activity = LocalActivity.current as? FragmentActivity ?: return

    val currentOnResult by rememberUpdatedState(newValue = onResult)
    var active by remember(activity) { mutableStateOf(value = false) }
    val prompt = remember(activity) {
        BiometricPrompt(
            activity,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    if (!active) return
                    active = false
                    currentOnResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (!active) return
                    active = false
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        Toast.makeText(
                            activity,
                            errString,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    currentOnResult(false)
                }
            },
        )
    }
    val manager = remember(activity) { BiometricManager.from(activity) }
    val allowedAuthenticators = remember(manager) {
        if (manager.canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS) {
            BIOMETRIC_STRONG
        } else {
            BIOMETRIC_WEAK
        }
    }
    val promptInfo = remember(
        title,
        negativeButtonText,
        allowedAuthenticators,
    ) {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(allowedAuthenticators)
            .setConfirmationRequired(false)
            .setNegativeButtonText(negativeButtonText)
            .build()
    }

    DisposableEffect(key1 = prompt) {
        active = true
        onDispose {
            active = false
            // AndroidX retains the prompt and reattaches its callback after rotation.
            if (!activity.isChangingConfigurations) prompt.cancelAuthentication()
        }
    }

    var lastHandledTrigger by rememberSaveable { mutableIntStateOf(value = 0) }
    LaunchedEffect(key1 = prompt, key2 = trigger) {
        if (trigger > lastHandledTrigger) {
            lastHandledTrigger = trigger
            kotlinx.coroutines.delay(250)
            active = true
            prompt.authenticate(promptInfo)
        }
    }
}
