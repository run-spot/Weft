import XCTest
@testable import WeftBillingKit

private final class FakeDriver: WeftBillingDriver {
    var availabilityValue = "available"
    var products: [WeftBillingProductRecord] = []
    var purchaseResult: WeftBillingDriverPurchaseResult = .cancelled
    var restriction: [WeftBillingTransactionRecord] = []
    var entitlements: [WeftBillingTransactionRecord] = []
    var failure: WeftBillingDriverError?
    var finished: [String] = []

    func availability() -> String { availabilityValue }

    func loadProducts(productIds: [String]) async throws -> [WeftBillingProductRecord] {
        if let failure { throw failure }
        return products
    }

    func purchase(
        productId: String,
        appAccountToken: String?
    ) async throws -> WeftBillingDriverPurchaseResult {
        if let failure { throw failure }
        return purchaseResult
    }

    func restore() async throws -> [WeftBillingTransactionRecord] {
        if let failure { throw failure }
        return restriction
    }

    func currentEntitlements() async throws -> [WeftBillingTransactionRecord] {
        if let failure { throw failure }
        return entitlements
    }

    func finish(transactionId: String) async throws {
        if let failure { throw failure }
        finished.append(transactionId)
    }
}

final class WeftBillingStoreKitTests: XCTestCase {
    private func productRecord(id: String = "pro.year") -> WeftBillingProductRecord {
        WeftBillingProductRecord(
            productId: id,
            displayName: "One-year pass",
            productDescription: "Unlocks every feature for one year.",
            displayPrice: "₩12,000",
            currencyCode: "KRW",
            productType: "non_consumable",
            subscriptionPeriod: nil
        )
    }

    private func transactionRecord(id: String = "tx-1") -> WeftBillingTransactionRecord {
        WeftBillingTransactionRecord(
            transactionId: id,
            originalTransactionId: id,
            productId: "pro.year",
            purchaseDateMillis: 1_700_000_000_000,
            expirationDateMillis: nil,
            revocationDateMillis: nil,
            quantity: 1,
            jwsRepresentation: "header.payload.signature",
            environment: nil,
            ownershipType: "purchased",
            appAccountToken: nil
        )
    }

    func testAvailabilityFollowsDriver() {
        let driver = FakeDriver()
        driver.availabilityValue = "unsupported"
        XCTAssertEqual(WeftBillingStoreKitBridge(driver: driver).availability(), "unsupported")
    }

    func testLoadProductsAnswersRecords() {
        let driver = FakeDriver()
        driver.products = [productRecord()]
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let done = expectation(description: "products")

        bridge.loadProducts(productIds: ["pro.year"]) { records, failure in
            XCTAssertNil(failure)
            XCTAssertEqual(records.count, 1)
            XCTAssertEqual(records.first?.productId, "pro.year")
            XCTAssertEqual(records.first?.displayPrice, "₩12,000")
            done.fulfill()
        }
        wait(for: [done], timeout: 2)
    }

    func testLoadProductsReportsFailureCode() {
        let driver = FakeDriver()
        driver.failure = WeftBillingDriverError(code: "network", message: "offline")
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let done = expectation(description: "failure")

        bridge.loadProducts(productIds: ["pro.year"]) { records, failure in
            XCTAssertTrue(records.isEmpty)
            XCTAssertEqual(failure?.code, "network")
            XCTAssertEqual(failure?.message, "offline")
            done.fulfill()
        }
        wait(for: [done], timeout: 2)
    }

    func testPurchaseMapsPurchasedStatus() {
        let driver = FakeDriver()
        let record = transactionRecord()
        driver.purchaseResult = .purchased(record)
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let done = expectation(description: "purchase")

        bridge.purchase(productId: "pro.year", appAccountToken: nil) { record, status, failure in
            XCTAssertNil(failure)
            XCTAssertEqual(status, "purchased")
            XCTAssertEqual(record?.transactionId, "tx-1")
            XCTAssertEqual(record?.jwsRepresentation, "header.payload.signature")
            done.fulfill()
        }
        wait(for: [done], timeout: 2)
    }

    func testPurchaseMapsPendingAndCancelled() {
        let driver = FakeDriver()
        driver.purchaseResult = .pending
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let pending = expectation(description: "pending")

        bridge.purchase(productId: "pro.year", appAccountToken: nil) { record, status, failure in
            XCTAssertNil(record)
            XCTAssertNil(failure)
            XCTAssertEqual(status, "pending")
            pending.fulfill()
        }
        wait(for: [pending], timeout: 2)

        driver.purchaseResult = .cancelled
        let cancelled = expectation(description: "cancelled")
        bridge.purchase(productId: "pro.year", appAccountToken: nil) { record, status, failure in
            XCTAssertNil(record)
            XCTAssertNil(failure)
            XCTAssertEqual(status, "cancelled")
            cancelled.fulfill()
        }
        wait(for: [cancelled], timeout: 2)
    }

    func testRestoreAnswersEntitlements() {
        let driver = FakeDriver()
        driver.restriction = [transactionRecord(id: "tx-2")]
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let done = expectation(description: "restore")

        bridge.restore { records, failure in
            XCTAssertNil(failure)
            XCTAssertEqual(records.first?.transactionId, "tx-2")
            done.fulfill()
        }
        wait(for: [done], timeout: 2)
    }

    func testFinishPassesTheTransactionAndReportsSuccess() {
        let driver = FakeDriver()
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let done = expectation(description: "finish")

        bridge.finish(transactionId: "tx-1") { accepted, failure in
            XCTAssertTrue(accepted)
            XCTAssertNil(failure)
            XCTAssertEqual(driver.finished, ["tx-1"])
            done.fulfill()
        }
        wait(for: [done], timeout: 2)
    }

    func testFinishReportsDriverFailure() {
        let driver = FakeDriver()
        driver.failure = WeftBillingDriverError(
            code: "not_configured",
            message: "The transaction is not known to this bridge; call restore first."
        )
        let bridge = WeftBillingStoreKitBridge(driver: driver)
        let done = expectation(description: "finish failure")

        bridge.finish(transactionId: "missing") { accepted, failure in
            XCTAssertFalse(accepted)
            XCTAssertEqual(failure?.code, "not_configured")
            done.fulfill()
        }
        wait(for: [done], timeout: 2)
    }
}
