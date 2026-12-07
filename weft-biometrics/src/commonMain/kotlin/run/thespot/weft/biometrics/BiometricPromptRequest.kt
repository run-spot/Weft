package run.thespot.weft.biometrics

/**
 * One biometric prompt a screen wants to show.
 *
 * The strings are the application's copy, in the application's language: this library ships no
 * localized text and no default title. Android uses every field; the Apple prompt takes one reason
 * string, which the adapter builds from [title], [subtitle], and [description].
 *
 * @param title the prompt title, for example "Unlock your vault".
 * @param subtitle a second line under the title, when the screen has one.
 * @param description an explanation below the title, when the screen has one.
 * @param cancelLabel the negative button label. Android shows it only with device-credential
 *   fallback; Apple draws its own cancel button.
 * @param allowDeviceCredential whether the user may fall back to the device PIN, pattern, or
 *   passcode. When `false`, only a biometric authenticator can succeed.
 * @param confirmationRequired whether the platform must ask the user to confirm after a successful
 *   biometric match. Android applies it to face and iris unlock; Apple always confirms.
 */
public data class BiometricPromptRequest(
    public val title: String,
    public val subtitle: String? = null,
    public val description: String? = null,
    public val cancelLabel: String? = null,
    public val allowDeviceCredential: Boolean = false,
    public val confirmationRequired: Boolean = false,
) {
    init {
        require(title.isNotBlank()) { "title must not be blank" }
        require(subtitle == null || subtitle.isNotBlank()) {
            "subtitle must not be blank when present"
        }
        require(description == null || description.isNotBlank()) {
            "description must not be blank when present"
        }
        require(cancelLabel == null || cancelLabel.isNotBlank()) {
            "cancelLabel must not be blank when present"
        }
    }
}

/**
 * The one reason string an Apple prompt can show, assembled from the parts a screen supplied.
 *
 * `LAContext.evaluatePolicy` takes a single localized reason, so the adapter joins the non-blank
 * parts with a space and never invents copy of its own.
 */
internal fun BiometricPromptRequest.localizedReason(): String =
    listOfNotNull(title, subtitle, description)
        .filter { it.isNotBlank() }
        .joinToString(separator = " ")
