import Foundation
import LocalAuthentication
import Security

/// A normalized failure the Kotlin adapter maps to `BiometricFailureReason`.
///
/// `code` is stable and snake_case; `message` is platform diagnostic text and is not localized.
@objc(WeftBiometricsFailure)
public final class WeftBiometricsFailure: NSObject {
    @objc public let code: String
    @objc public let message: String

    init(code: String, message: String) {
        self.code = code
        self.message = message
        super.init()
    }

    public override var description: String { "\(code): \(message)" }
}

/// What the device can do with biometrics, as `LAContext` reports it.
@objc(WeftBiometricsCapability)
public final class WeftBiometricsCapability: NSObject {
    /// `available`, `not_enrolled`, `no_hardware`, `hardware_unavailable`, `locked_out`,
    /// `passcode_not_set`, `security_update_required`, `unsupported`, or `unknown`.
    @objc public let state: String
    /// `fingerprint`, `face`, `iris`, `multiple`, or `unknown`.
    @objc public let kinds: [String]
    /// `strong`, `weak`, or `none`.
    @objc public let strength: String
    @objc public let deviceCredentialAvailable: Bool

    init(state: String, kinds: [String], strength: String, deviceCredentialAvailable: Bool) {
        self.state = state
        self.kinds = kinds
        self.strength = strength
        self.deviceCredentialAvailable = deviceCredentialAvailable
        super.init()
    }
}

/// One prompt outcome.
@objc(WeftBiometricsOutcome)
public final class WeftBiometricsOutcome: NSObject {
    @objc public let succeeded: Bool
    @objc public let canceled: Bool
    @objc public let failure: WeftBiometricsFailure?

    init(succeeded: Bool, canceled: Bool, failure: WeftBiometricsFailure?) {
        self.succeeded = succeeded
        self.canceled = canceled
        self.failure = failure
        super.init()
    }
}

/// One stored value, or the failure that kept it from being read.
@objc(WeftBiometricsBytes)
public final class WeftBiometricsBytes: NSObject {
    /// Lowercase hexadecimal, or `nil` when no value is stored.
    @objc public let hex: String?
    @objc public let failure: WeftBiometricsFailure?

    init(hex: String?, failure: WeftBiometricsFailure?) {
        self.hex = hex
        self.failure = failure
        super.init()
    }
}

/// The platform operations the bridge needs, so a test can drive the bridge without a Keychain or a
/// biometric prompt.
protocol WeftBiometricsDriver: AnyObject {
    func capability(allowDeviceCredential: Bool) -> WeftBiometricsCapability
    func authenticate(
        reason: String,
        allowDeviceCredential: Bool,
        completion: @escaping (WeftBiometricsOutcome) -> Void
    )
    func storeState() -> String
    func storePut(key: String, hex: String) -> WeftBiometricsFailure?
    func storeGet(key: String) -> WeftBiometricsBytes
    func storeRemove(key: String) -> WeftBiometricsFailure?
    func storeClear() -> WeftBiometricsFailure?
}

/// The Objective-C-visible surface `iosMain` imports.
///
/// Kotlin calls these methods directly; every platform type (LAContext, SecItem) stays on this side
/// of the boundary, and stored bytes cross as hexadecimal so no Foundation data type is exported.
@objc(WeftBiometricsBridge)
public final class WeftBiometricsBridge: NSObject {
    private let driver: WeftBiometricsDriver

    /// Creates a bridge over `LAContext` and Keychain generic-password items in `service`.
    @objc public init(service: String) {
        self.driver = WeftBiometricsKeychainDriver(service: service)
        super.init()
    }

    init(driver: WeftBiometricsDriver) {
        self.driver = driver
        super.init()
    }

    @objc(capabilityWithAllowDeviceCredential:)
    public func capability(allowDeviceCredential: Bool) -> WeftBiometricsCapability {
        driver.capability(allowDeviceCredential: allowDeviceCredential)
    }

    @objc(authenticateWithReason:allowDeviceCredential:completion:)
    public func authenticate(
        reason: String,
        allowDeviceCredential: Bool,
        completion: @escaping (WeftBiometricsOutcome) -> Void
    ) {
        driver.authenticate(
            reason: reason,
            allowDeviceCredential: allowDeviceCredential,
            completion: completion
        )
    }

    @objc public func storeState() -> String {
        driver.storeState()
    }

    @objc(storePutWithKey:hex:)
    public func storePut(key: String, hex: String) -> WeftBiometricsFailure? {
        driver.storePut(key: key, hex: hex)
    }

    @objc(storeGetWithKey:)
    public func storeGet(key: String) -> WeftBiometricsBytes {
        driver.storeGet(key: key)
    }

    @objc(storeRemoveWithKey:)
    public func storeRemove(key: String) -> WeftBiometricsFailure? {
        driver.storeRemove(key: key)
    }

    @objc(storeClear)
    public func storeClear() -> WeftBiometricsFailure? {
        driver.storeClear()
    }
}

/// `LAContext` plus Keychain generic-password items in one service.
final class WeftBiometricsKeychainDriver: WeftBiometricsDriver {
    private let service: String

    init(service: String) {
        self.service = service
    }

    // MARK: - Capability

    func capability(allowDeviceCredential: Bool) -> WeftBiometricsCapability {
        let biometricContext = LAContext()
        var biometricError: NSError?
        let biometricsAvailable = biometricContext.canEvaluatePolicy(
            .deviceOwnerAuthenticationWithBiometrics,
            error: &biometricError
        )
        let credentialContext = LAContext()
        var credentialError: NSError?
        let credentialAvailable = credentialContext.canEvaluatePolicy(
            .deviceOwnerAuthentication,
            error: &credentialError
        )

        var state: String
        var strength = "none"
        var kinds: [String] = []
        if biometricsAvailable {
            state = "available"
            strength = "strong"
            switch biometricContext.biometryType {
            case .faceID:
                kinds = ["face"]
            case .touchID:
                kinds = ["fingerprint"]
            case .opticID:
                kinds = ["iris"]
            default:
                kinds = ["unknown"]
            }
        } else {
            state = Self.capabilityState(for: biometricError, credentialAvailable: credentialAvailable)
        }
        if state != "available" && allowDeviceCredential && credentialAvailable {
            state = "available"
        }
        return WeftBiometricsCapability(
            state: state,
            kinds: kinds,
            strength: strength,
            deviceCredentialAvailable: credentialAvailable
        )
    }

    private static func capabilityState(
        for error: NSError?,
        credentialAvailable: Bool
    ) -> String {
        guard let laError = error as? LAError else {
            return credentialAvailable ? "not_enrolled" : "unknown"
        }
        switch laError.code {
        case .biometryNotEnrolled:
            return "not_enrolled"
        case .biometryNotAvailable:
            return "no_hardware"
        case .biometryLockout:
            return "locked_out"
        case .passcodeNotSet:
            return credentialAvailable ? "not_enrolled" : "passcode_not_set"
        default:
            return credentialAvailable ? "not_enrolled" : "unknown"
        }
    }

    // MARK: - Prompt

    func authenticate(
        reason: String,
        allowDeviceCredential: Bool,
        completion: @escaping (WeftBiometricsOutcome) -> Void
    ) {
        let context = LAContext()
        let policy: LAPolicy = allowDeviceCredential
            ? .deviceOwnerAuthentication
            : .deviceOwnerAuthenticationWithBiometrics
        var policyError: NSError?
        guard context.canEvaluatePolicy(policy, error: &policyError) else {
            let failure = Self.failure(
                for: policyError,
                fallbackCode: allowDeviceCredential ? "not_enrolled" : "no_hardware"
            )
            completion(WeftBiometricsOutcome(succeeded: false, canceled: false, failure: failure))
            return
        }
        context.evaluatePolicy(policy, localizedReason: reason) { success, evaluationError in
            if success {
                completion(
                    WeftBiometricsOutcome(succeeded: true, canceled: false, failure: nil)
                )
                return
            }
            let failure = Self.failure(for: evaluationError, fallbackCode: "authentication_failed")
            let canceled = ["user_canceled", "user_fallback", "system_canceled", "app_canceled"]
                .contains(failure.code)
            completion(
                WeftBiometricsOutcome(
                    succeeded: false,
                    canceled: canceled,
                    failure: failure
                )
            )
        }
    }

    private static func failure(for error: Error?, fallbackCode: String) -> WeftBiometricsFailure {
        guard let laError = error as? LAError else {
            return WeftBiometricsFailure(
                code: fallbackCode,
                message: error?.localizedDescription
                    ?? "The biometric prompt ended without a platform error."
            )
        }
        let code: String
        switch laError.code {
        case .userCancel:
            code = "user_canceled"
        case .userFallback:
            code = "user_fallback"
        case .systemCancel:
            code = "system_canceled"
        case .appCancel:
            code = "app_canceled"
        case .authenticationFailed:
            code = "authentication_failed"
        case .passcodeNotSet:
            code = "passcode_not_set"
        case .biometryNotAvailable:
            code = "no_hardware"
        case .biometryNotEnrolled:
            code = "not_enrolled"
        case .biometryLockout:
            code = "locked_out"
        case .notInteractive:
            code = "system_canceled"
        case .invalidContext:
            code = "app_canceled"
        @unknown default:
            code = "unknown"
        }
        return WeftBiometricsFailure(code: code, message: laError.localizedDescription)
    }

    // MARK: - Keychain

    func storeState() -> String {
        var query = baseQuery(account: Self.probeAccount)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        switch status {
        case errSecSuccess, errSecItemNotFound:
            return "available"
        case errSecInteractionNotAllowed:
            return "locked"
        default:
            return "not_configured"
        }
    }

    func storePut(key: String, hex: String) -> WeftBiometricsFailure? {
        guard let data = Data(weftHex: hex) else {
            return WeftBiometricsFailure(
                code: "storage_failure",
                message: "The value is not valid hexadecimal."
            )
        }
        var query = baseQuery(account: key)
        let attributes: [String: Any] = [kSecValueData as String: data]
        let updateStatus = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
        if updateStatus == errSecSuccess {
            return nil
        }
        if updateStatus != errSecItemNotFound {
            return Self.keychainFailure(status: updateStatus)
        }
        query[kSecValueData as String] = data
        query[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        let addStatus = SecItemAdd(query as CFDictionary, nil)
        return addStatus == errSecSuccess ? nil : Self.keychainFailure(status: addStatus)
    }

    func storeGet(key: String) -> WeftBiometricsBytes {
        var query = baseQuery(account: key)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        if status == errSecItemNotFound {
            return WeftBiometricsBytes(hex: nil, failure: nil)
        }
        guard status == errSecSuccess, let data = result as? Data else {
            return WeftBiometricsBytes(hex: nil, failure: Self.keychainFailure(status: status))
        }
        return WeftBiometricsBytes(hex: data.weftHexString, failure: nil)
    }

    func storeRemove(key: String) -> WeftBiometricsFailure? {
        let status = SecItemDelete(baseQuery(account: key) as CFDictionary)
        if status == errSecSuccess || status == errSecItemNotFound {
            return nil
        }
        return Self.keychainFailure(status: status)
    }

    func storeClear() -> WeftBiometricsFailure? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
        ]
        let status = SecItemDelete(query as CFDictionary)
        if status == errSecSuccess || status == errSecItemNotFound {
            return nil
        }
        return Self.keychainFailure(status: status)
    }

    private func baseQuery(account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
    }

    private static func keychainFailure(status: OSStatus) -> WeftBiometricsFailure {
        let code = status == errSecInteractionNotAllowed ? "locked" : "storage_failure"
        let message = SecCopyErrorMessageString(status, nil) as String?
            ?? "The Keychain returned status \(status)."
        return WeftBiometricsFailure(code: code, message: message)
    }

    private static let probeAccount = "__weft_biometrics_probe__"
}

extension Data {
    /// Decodes lowercase or uppercase hexadecimal, or returns `nil` when the text is malformed.
    init?(weftHex hex: String) {
        guard hex.count % 2 == 0 else { return nil }
        var bytes = [UInt8]()
        bytes.reserveCapacity(hex.count / 2)
        var index = hex.startIndex
        while index < hex.endIndex {
            let next = hex.index(index, offsetBy: 2)
            guard let byte = UInt8(hex[index..<next], radix: 16) else { return nil }
            bytes.append(byte)
            index = next
        }
        self = Data(bytes)
    }

    var weftHexString: String {
        map { String(format: "%02x", $0) }.joined()
    }
}
