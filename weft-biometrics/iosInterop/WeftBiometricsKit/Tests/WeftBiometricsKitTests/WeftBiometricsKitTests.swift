import XCTest
@testable import WeftBiometricsKit

private final class FakeDriver: WeftBiometricsDriver {
    var capabilityValue = WeftBiometricsCapability(
        state: "available",
        kinds: ["face"],
        strength: "strong",
        deviceCredentialAvailable: true
    )
    var outcome = WeftBiometricsOutcome(succeeded: true, canceled: false, failure: nil)
    var lastReason: String?
    var lastAllowDeviceCredential: Bool?
    var storage: [String: String] = [:]
    var stateValue = "available"
    var putFailure: WeftBiometricsFailure?
    var getFailure: WeftBiometricsFailure?

    func capability(allowDeviceCredential: Bool) -> WeftBiometricsCapability {
        lastAllowDeviceCredential = allowDeviceCredential
        return capabilityValue
    }

    func authenticate(
        reason: String,
        allowDeviceCredential: Bool,
        completion: @escaping (WeftBiometricsOutcome) -> Void
    ) {
        lastReason = reason
        lastAllowDeviceCredential = allowDeviceCredential
        completion(outcome)
    }

    func storeState() -> String { stateValue }

    func storePut(key: String, hex: String) -> WeftBiometricsFailure? {
        if let putFailure { return putFailure }
        storage[key] = hex
        return nil
    }

    func storeGet(key: String) -> WeftBiometricsBytes {
        if let getFailure { return WeftBiometricsBytes(hex: nil, failure: getFailure) }
        return WeftBiometricsBytes(hex: storage[key], failure: nil)
    }

    func storeRemove(key: String) -> WeftBiometricsFailure? {
        storage.removeValue(forKey: key)
        return nil
    }

    func storeClear() -> WeftBiometricsFailure? {
        storage.removeAll()
        return nil
    }
}

final class WeftBiometricsKitTests: XCTestCase {
    func testCapabilityReportsTheDriverAnswer() {
        let driver = FakeDriver()
        let bridge = WeftBiometricsBridge(driver: driver)

        let capability = bridge.capability(allowDeviceCredential: true)

        XCTAssertEqual(capability.state, "available")
        XCTAssertEqual(capability.kinds, ["face"])
        XCTAssertEqual(capability.strength, "strong")
        XCTAssertTrue(capability.deviceCredentialAvailable)
        XCTAssertEqual(driver.lastAllowDeviceCredential, true)
    }

    func testAuthenticateForwardsTheReasonAndReportsFailure() {
        let driver = FakeDriver()
        let failure = WeftBiometricsFailure(code: "user_canceled", message: "Canceled.")
        driver.outcome = WeftBiometricsOutcome(succeeded: false, canceled: true, failure: failure)
        let bridge = WeftBiometricsBridge(driver: driver)

        var outcome: WeftBiometricsOutcome?
        bridge.authenticate(
            reason: "Unlock your vault",
            allowDeviceCredential: false
        ) { outcome = $0 }

        XCTAssertEqual(driver.lastReason, "Unlock your vault")
        XCTAssertEqual(driver.lastAllowDeviceCredential, false)
        XCTAssertEqual(outcome?.succeeded, false)
        XCTAssertEqual(outcome?.canceled, true)
        XCTAssertEqual(outcome?.failure?.code, "user_canceled")
    }

    func testStoreRoundTripsHexadecimalValues() {
        let bridge = WeftBiometricsBridge(driver: FakeDriver())

        XCTAssertNil(bridge.storePut(key: "session", hex: "00ff10"))

        let stored = bridge.storeGet(key: "session")
        XCTAssertEqual(stored.hex, "00ff10")
        XCTAssertNil(stored.failure)
        XCTAssertNil(bridge.storeRemove(key: "session"))
        XCTAssertNil(bridge.storeGet(key: "session").hex)
    }

    func testStoreClearRemovesEveryValue() {
        let bridge = WeftBiometricsBridge(driver: FakeDriver())
        XCTAssertNil(bridge.storePut(key: "one", hex: "01"))
        XCTAssertNil(bridge.storePut(key: "two", hex: "02"))

        XCTAssertNil(bridge.storeClear())

        XCTAssertNil(bridge.storeGet(key: "one").hex)
        XCTAssertNil(bridge.storeGet(key: "two").hex)
    }

    func testStoreReportsADriverFailure() {
        let driver = FakeDriver()
        driver.getFailure = WeftBiometricsFailure(code: "locked", message: "The Keychain is locked.")
        let bridge = WeftBiometricsBridge(driver: driver)

        let stored = bridge.storeGet(key: "session")

        XCTAssertNil(stored.hex)
        XCTAssertEqual(stored.failure?.code, "locked")
    }

    func testStoreStateReportsTheDriverAnswer() {
        let driver = FakeDriver()
        driver.stateValue = "locked"
        let bridge = WeftBiometricsBridge(driver: driver)

        XCTAssertEqual(bridge.storeState(), "locked")
    }

    func testHexadecimalHelpersRoundTrip() {
        let data = Data([0x00, 0x7f, 0xff])
        XCTAssertEqual(data.weftHexString, "007fff")
        XCTAssertEqual(Data(weftHex: "007fff"), data)
        XCTAssertEqual(Data(weftHex: "007FFF"), data)
        XCTAssertNil(Data(weftHex: "abc"))
        XCTAssertNil(Data(weftHex: "zz"))
    }
}
