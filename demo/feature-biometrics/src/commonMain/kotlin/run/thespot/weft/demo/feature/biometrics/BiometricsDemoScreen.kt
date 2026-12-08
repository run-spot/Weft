package run.thespot.weft.demo.feature.biometrics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import run.thespot.weft.biometrics.BiometricAvailability
import run.thespot.weft.biometrics.BiometricCapability
import run.thespot.weft.biometrics.BiometricException
import run.thespot.weft.biometrics.BiometricFailure
import run.thespot.weft.biometrics.BiometricPromptRequest
import run.thespot.weft.biometrics.BiometricResult
import run.thespot.weft.biometrics.BiometricsPlugin
import run.thespot.weft.biometrics.SecureStore
import run.thespot.weft.biometrics.SecureStoreState
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoDestructiveDialog
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoStatusRow
import run.thespot.weft.demo.core.DemoSwitchRow
import run.thespot.weft.demo.core.DemoTextField
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.demo.core.DemoVaultLock
import run.thespot.weft.demo.core.formatBytes

/** How many log lines the page keeps. */
private const val EventLogLimit = 10

/**
 * The biometrics tour.
 *
 * The page reports what the platform says about biometrics, runs the platform prompt with copy the
 * user typed, drives the platform secure store key by key, and unlocks [DemoVaultLock] only after a
 * successful prompt. The plugin is installed in the app runtime, so this screen reads it from
 * `LocalWeft` and treats a missing plugin as a normal state rather than an error.
 *
 * The library owns no policy: the prompt proves presence, the store protects values at rest, and
 * what an unlocked vault allows is this app's decision - which is why the demo has one.
 */
@Composable
internal fun BiometricsDemoScreen(
    vault: DemoVaultLock,
    onBack: () -> Unit,
) {
    val weft = LocalWeft.current
    val biometrics: BiometricsPlugin? = weft.getOrNull<BiometricsPlugin>()
    val store: SecureStore? = biometrics?.secureStore

    val events = remember { mutableStateListOf<String>() }
    val record: (String) -> Unit = { line ->
        events.add(0, line)
        while (events.size > EventLogLimit) events.removeAt(events.lastIndex)
    }
    val scope = rememberCoroutineScope()

    var allowDeviceCredential by remember { mutableStateOf(true) }
    var confirmationRequired by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Unlock the demo vault") }
    var subtitle by remember { mutableStateOf("Confirm it is you") }
    var description by remember {
        mutableStateOf("The demo prompts the platform and unlocks the vault only on a confirmed match.")
    }
    var cancelLabel by remember { mutableStateOf("Use device PIN") }

    var capability by remember { mutableStateOf<BiometricCapability?>(null) }
    var capabilityError by remember { mutableStateOf<String?>(null) }
    var prompting by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<BiometricResult?>(null) }

    var storeState by remember { mutableStateOf<SecureStoreState?>(null) }
    var storeKey by remember { mutableStateOf("demo-key") }
    var storeValue by remember { mutableStateOf("hello from the demo") }
    var storeRead by remember { mutableStateOf<String?>(null) }
    var storeError by remember { mutableStateOf<String?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }
    var confirmingClear by remember { mutableStateOf(false) }

    fun promptRequest(): BiometricPromptRequest = BiometricPromptRequest(
        title = title.trim().ifBlank { "Confirm it is you" },
        subtitle = subtitle.trim().takeIf { it.isNotEmpty() },
        description = description.trim().takeIf { it.isNotEmpty() },
        cancelLabel = cancelLabel.trim().takeIf { it.isNotEmpty() },
        allowDeviceCredential = allowDeviceCredential,
        confirmationRequired = confirmationRequired,
    )

    fun runPrompt(onSucceeded: () -> Unit) {
        val plugin = biometrics ?: return
        if (prompting) return
        scope.launch {
            prompting = true
            val result = try {
                plugin.authenticate(promptRequest())
            } catch (error: BiometricException) {
                BiometricResult.Failed(BiometricFailure(reason = error.reason, message = error.message))
            }
            prompting = false
            lastResult = result
            record("prompt · ${result.describe()}")
            if (result is BiometricResult.Succeeded) onSucceeded()
        }
    }

    fun runStoreAction(
        label: String,
        keyScoped: Boolean = true,
        block: suspend (SecureStore) -> String,
    ) {
        val target = store ?: return
        scope.launch {
            keyError = null
            storeError = null
            try {
                record("store · $label · ${block(target)}")
            } catch (error: BiometricException) {
                val message = "${error.reason} · ${error.message ?: "-"}"
                if (keyScoped) keyError = message else storeError = message
                record("store · $label · failed · ${error.reason}")
            } catch (error: Throwable) {
                val message = error.message ?: error::class.simpleName ?: "store failure"
                if (keyScoped) keyError = message else storeError = message
                record("store · $label · failed")
            }
        }
    }

    LaunchedEffect(biometrics, allowDeviceCredential) {
        val plugin = biometrics ?: return@LaunchedEffect
        try {
            capability = plugin.capability(allowDeviceCredential)
            capabilityError = null
        } catch (error: BiometricException) {
            capabilityError = "${error.reason} · ${error.message ?: "-"}"
        } catch (error: Throwable) {
            capabilityError = error.message ?: error::class.simpleName ?: "capability read failed"
        }
    }

    LaunchedEffect(store) {
        val target = store ?: return@LaunchedEffect
        try {
            storeState = target.state()
        } catch (error: BiometricException) {
            storeError = "${error.reason} · ${error.message ?: "-"}"
        } catch (error: Throwable) {
            storeError = error.message ?: error::class.simpleName ?: "store state failed"
        }
    }

    DemoPage(
        title = "Biometrics",
        subtitle = "weft-biometrics: the platform prompt, the platform secure store, and one app-owned vault.",
        onBack = onBack,
    ) {
        DemoCard(
            title = "Capability",
            caption = "What this device and this build report right now.",
            details = "An emulator or simulator usually reports NoHardware or NotEnrolled, and the page " +
                "shows that as it is.",
        ) {
            DemoValueRow("plugin", if (biometrics == null) "not installed" else "installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("store", store?.name ?: "-")
            Spacer(Modifier.height(6.dp))
            val current = capability
            if (current == null) {
                WeftText("No capability read yet.", role = WeftTextRole.Caption)
            } else {
                DemoStatusRow("availability", current.availability.name, current.tone())
                Spacer(Modifier.height(6.dp))
                DemoValueRow(
                    label = "kinds",
                    value = if (current.kinds.isEmpty()) "-" else current.kinds.joinToString { it.name },
                )
                Spacer(Modifier.height(6.dp))
                DemoValueRow("strength", current.strength.name)
                Spacer(Modifier.height(6.dp))
                DemoValueRow(
                    label = "device credential",
                    value = if (current.deviceCredentialAvailable) "available" else "not available",
                )
                Spacer(Modifier.height(6.dp))
                DemoValueRow("isAvailable", current.isAvailable.toString())
            }
            capabilityError?.let { message ->
                Spacer(Modifier.height(8.dp))
                WeftText(message, role = WeftTextRole.Caption)
            }
            Spacer(Modifier.height(10.dp))
            DemoSwitchRow(
                label = "allow device credential",
                checked = allowDeviceCredential,
                onCheckedChange = { allowDeviceCredential = it },
            )
        }

        DemoCard(
            title = "Prompt",
            caption = "The library ships no copy: the strings below are the app's, in the app's " +
                "language.",
            details = "iOS builds one reason string from title, subtitle and description.",
        ) {
            DemoTextField(
                label = "Title",
                value = title,
                onValueChange = { title = it },
                placeholder = "Unlock the demo vault",
            )
            Spacer(Modifier.height(8.dp))
            DemoTextField(
                label = "Subtitle",
                value = subtitle,
                onValueChange = { subtitle = it },
                placeholder = "Confirm it is you",
            )
            Spacer(Modifier.height(8.dp))
            DemoTextField(
                label = "Description",
                value = description,
                onValueChange = { description = it },
                placeholder = "Why the prompt appears",
            )
            Spacer(Modifier.height(8.dp))
            DemoTextField(
                label = "Cancel label (Android, with the fallback)",
                value = cancelLabel,
                onValueChange = { cancelLabel = it },
                placeholder = "Use device PIN",
            )
            Spacer(Modifier.height(10.dp))
            DemoSwitchRow(
                label = "confirmation required",
                checked = confirmationRequired,
                onCheckedChange = { confirmationRequired = it },
            )
            Spacer(Modifier.height(10.dp))
            WeftButton(
                text = if (prompting) "Prompt open" else "Authenticate",
                onClick = { runPrompt(onSucceeded = {}) },
                modifier = Modifier.fillMaxWidth(),
                enabled = biometrics != null && !prompting,
            )
            Spacer(Modifier.height(10.dp))
            val result = lastResult
            DemoStatusRow(
                label = "last result",
                status = result?.describe() ?: "none",
                tone = result.tone(),
            )
            Spacer(Modifier.height(8.dp))
            WeftText(
                text = "A structural failure is a Failed result, never a crash: with no attached " +
                    "Activity on Android the prompt reports NotConfigured.",
                role = WeftTextRole.Caption,
            )
        }

        DemoCard(
            title = "Secure store",
            caption = "Android keeps AES-GCM values under a key in the Keystore; iOS writes Keychain " +
                "items.",
            details = "Values are not bound to a prompt in this version: a prompt proves presence, and the " +
                "store protects values at rest behind the device unlock.",
        ) {
            DemoValueRow("name", store?.name ?: "-")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("persistent", if (store?.isPersistent == true) "yes" else "no")
            Spacer(Modifier.height(6.dp))
            DemoStatusRow(
                label = "state",
                status = storeState?.name ?: "unknown",
                tone = if (storeState == SecureStoreState.Available) DemoTone.Success else DemoTone.Notice,
            )
            Spacer(Modifier.height(10.dp))
            DemoTextField(
                label = "Key",
                value = storeKey,
                onValueChange = {
                    storeKey = it
                    keyError = null
                },
                placeholder = "demo-key",
                error = keyError,
            )
            Spacer(Modifier.height(8.dp))
            DemoTextField(
                label = "Value",
                value = storeValue,
                onValueChange = { storeValue = it },
                placeholder = "hello from the demo",
            )
            Spacer(Modifier.height(10.dp))
            val key = storeKey.trim()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeftButton(
                    text = "Put",
                    onClick = {
                        runStoreAction("put") { target ->
                            val bytes = storeValue.encodeToByteArray()
                            target.put(key, bytes)
                            "${formatBytes(bytes.size.toLong())} written"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = store != null && key.isNotEmpty(),
                )
                WeftButton(
                    text = "Get",
                    onClick = {
                        runStoreAction("get") { target ->
                            val bytes = target.get(key)
                            storeRead = bytes?.decodeToString() ?: ""
                            if (bytes == null) "no value stored" else "${formatBytes(bytes.size.toLong())} read"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = store != null && key.isNotEmpty(),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeftButton(
                    text = "Remove",
                    onClick = {
                        runStoreAction("remove") { target ->
                            target.remove(key)
                            "removed"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = store != null && key.isNotEmpty(),
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "Clear all",
                    onClick = { confirmingClear = true },
                    modifier = Modifier.weight(1f),
                    enabled = store != null,
                    variant = WeftButtonVariant.Secondary,
                )
            }
            // A key-scoped failure stays under the key field; clearing is the store's own failure,
            // so it reports here where the button is.
            storeError?.let { message ->
                Spacer(Modifier.height(8.dp))
                WeftText(
                    text = message,
                    role = WeftTextRole.Caption,
                    color = LocalWeftTheme.current.colors.error,
                )
            }
            Spacer(Modifier.height(10.dp))
            DemoValueRow("last read", storeRead?.let { it.ifEmpty { "(no value)" } } ?: "-")
        }

        DemoCard(
            title = "Vault lock",
            caption = "The app's own policy: only a confirmed match unlocks DemoVaultLock, and every " +
                "other outcome leaves it locked.",
        ) {
            DemoStatusRow(
                label = "DemoVaultLock",
                status = if (vault.isLocked) "locked" else "unlocked",
                tone = if (vault.isLocked) DemoTone.Notice else DemoTone.Success,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeftButton(
                    text = "Unlock the vault",
                    onClick = { runPrompt(onSucceeded = vault::unlock) },
                    modifier = Modifier.weight(1f),
                    enabled = biometrics != null && !prompting,
                )
                WeftButton(
                    text = "Lock",
                    onClick = vault::lock,
                    modifier = Modifier.weight(1f),
                    enabled = !vault.isLocked,
                    variant = WeftButtonVariant.Secondary,
                )
            }
        }

        DemoCard(
            title = "Event log",
            caption = "Prompt outcomes and store calls, newest first.",
        ) {
            if (events.isEmpty()) {
                WeftText("No biometric event yet.", role = WeftTextRole.Caption)
            } else {
                events.forEach { line ->
                    WeftText(line, role = WeftTextRole.Caption)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    // Clearing the store removes every key it holds, in the Keystore or the Keychain, and no key
    // can be recovered from the app afterwards.
    DemoDestructiveDialog(
        visible = confirmingClear,
        title = "Clear every stored value?",
        text = "Every key in ${store?.name ?: "the secure store"} is removed. The values were " +
            "written by this app and cannot be read back afterwards, so this cannot be undone.",
        confirmLabel = "Clear all",
        onConfirm = {
            confirmingClear = false
            runStoreAction("clear", keyScoped = false) { target ->
                target.clear()
                "cleared"
            }
        },
        onDismissRequest = { confirmingClear = false },
    )
}

/** A capability the demo can prompt with right now is the only success tone. */
private fun BiometricCapability.tone(): DemoTone = when {
    isAvailable -> DemoTone.Success
    availability == BiometricAvailability.NotEnrolled -> DemoTone.Notice
    availability == BiometricAvailability.PasscodeNotSet -> DemoTone.Error
    availability == BiometricAvailability.LockedOut -> DemoTone.Error
    else -> DemoTone.Neutral
}

/** One line describing a prompt outcome. */
private fun BiometricResult.describe(): String = when (this) {
    BiometricResult.Succeeded -> "succeeded"
    is BiometricResult.Canceled -> "canceled · ${failure.reason}"
    is BiometricResult.Failed -> "failed · ${failure.reason}"
}

/** A matched prompt is a success, a dismissal is a decision, and the rest is a failure. */
private fun BiometricResult?.tone(): DemoTone = when (this) {
    BiometricResult.Succeeded -> DemoTone.Success
    is BiometricResult.Canceled -> DemoTone.Notice
    is BiometricResult.Failed -> DemoTone.Error
    null -> DemoTone.Neutral
}

@Preview
@Composable
private fun BiometricsDemoScreenPreview() {
    DemoPreview {
        BiometricsDemoScreen(vault = DemoVaultLock(), onBack = {})
    }
}
