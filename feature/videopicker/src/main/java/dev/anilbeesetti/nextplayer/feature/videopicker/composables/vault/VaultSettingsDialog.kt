package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch

@Composable
internal fun VaultSettingsDialog(
    biometricEnabled: Boolean,
    onBiometricEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val available = rememberVaultBiometricAvailable()

    NextDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.vault_settings)) },
        content = {
            PreferenceSwitch(
                title = stringResource(R.string.unlock_with_biometrics),
                description = stringResource(
                    id = if (available || biometricEnabled) {
                        R.string.vault_biometric_description
                    } else {
                        R.string.vault_biometric_unavailable
                    },
                ),
                isChecked = biometricEnabled,
                enabled = biometricEnabled || available,
                isFirstItem = true,
                isLastItem = true,
                onClick = {
                    onBiometricEnabledChange(!biometricEnabled)
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.done)) }
        },
    )
}
