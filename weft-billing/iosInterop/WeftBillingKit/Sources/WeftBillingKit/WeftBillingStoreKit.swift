import Foundation

#if canImport(StoreKit)
import StoreKit
#endif

/// A failure that every Objective-C-compatible bridge operation can report.
@objc(WeftBillingBridgeFailure)
public final class WeftBillingBridgeFailure: NSObject {
    /// A stable, snake_case code Kotlin maps to its own failure reason.
    @objc public let code: String
    /// An operator-facing explanation. It is not localized.
    @objc public let message: String

    init(code: String, message: String) {
        self.code = code
        self.message = message
        super.init()
    }

    public override var description: String { "\(code): \(message)" }
}

/// One store product as StoreKit 2 describes it.
@objc(WeftBillingProductRecord)
public final class WeftBillingProductRecord: NSObject {
    @objc public let productId: String
    @objc public let displayName: String
    @objc public let productDescription: String
    @objc public let displayPrice: String
    @objc public let currencyCode: String?
    /// `consumable`, `non_consumable`, `auto_renewable_subscription`,
    /// `non_renewing_subscription`, or `unknown`.
    @objc public let productType: String
    /// The ISO 8601 duration of one period, for example `P1M`.
    @objc public let subscriptionPeriod: String?

    init(
        productId: String,
        displayName: String,
        productDescription: String,
        displayPrice: String,
        currencyCode: String?,
        productType: String,
        subscriptionPeriod: String?
    ) {
        self.productId = productId
        self.displayName = displayName
        self.productDescription = productDescription
        self.displayPrice = displayPrice
        self.currencyCode = currencyCode
        self.productType = productType
        self.subscriptionPeriod = subscriptionPeriod
        super.init()
    }
}

/// One StoreKit transaction with the signed representation the app's server verifies.
@objc(WeftBillingTransactionRecord)
public final class WeftBillingTransactionRecord: NSObject {
    @objc public let transactionId: String
    @objc public let originalTransactionId: String
    @objc public let productId: String
    @objc public let purchaseDateMillis: Int64
    @objc public let expirationDateMillis: NSNumber?
    @objc public let revocationDateMillis: NSNumber?
    @objc public let quantity: Int
    /// The JWS representation of the verified transaction; the app's server verifies it with Apple.
    @objc public let jwsRepresentation: String
    @objc public let environment: String?
    @objc public let ownershipType: String
    @objc public let appAccountToken: String?

    init(
        transactionId: String,
        originalTransactionId: String,
        productId: String,
        purchaseDateMillis: Int64,
        expirationDateMillis: NSNumber?,
        revocationDateMillis: NSNumber?,
        quantity: Int,
        jwsRepresentation: String,
        environment: String?,
        ownershipType: String,
        appAccountToken: String?
    ) {
        self.transactionId = transactionId
        self.originalTransactionId = originalTransactionId
        self.productId = productId
        self.purchaseDateMillis = purchaseDateMillis
        self.expirationDateMillis = expirationDateMillis
        self.revocationDateMillis = revocationDateMillis
        self.quantity = quantity
        self.jwsRepresentation = jwsRepresentation
        self.environment = environment
        self.ownershipType = ownershipType
        self.appAccountToken = appAccountToken
        super.init()
    }
}

/// What one StoreKit purchase attempt settled on.
internal enum WeftBillingDriverPurchaseResult {
    case purchased(WeftBillingTransactionRecord)
    case pending
    case cancelled
}

/// A driver error that crosses to Kotlin as a coded bridge failure.
internal struct WeftBillingDriverError: Error {
    let code: String
    let message: String
}

/// The StoreKit operations the bridge needs, split from the façade so tests can inject a fake.
internal protocol WeftBillingDriver: AnyObject {
    func availability() -> String
    func loadProducts(productIds: [String]) async throws -> [WeftBillingProductRecord]
    func purchase(
        productId: String,
        appAccountToken: String?
    ) async throws -> WeftBillingDriverPurchaseResult
    func restore() async throws -> [WeftBillingTransactionRecord]
    func currentEntitlements() async throws -> [WeftBillingTransactionRecord]
    func finish(transactionId: String) async throws
}

/// The driver on an OS without StoreKit 2; every operation reports `unsupported`.
internal final class WeftBillingUnsupportedDriver: WeftBillingDriver {
    private let message = "StoreKit 2 requires iOS 15 or newer."

    func availability() -> String { "unsupported" }

    func loadProducts(productIds: [String]) async throws -> [WeftBillingProductRecord] {
        throw WeftBillingDriverError(code: "unsupported", message: message)
    }

    func purchase(
        productId: String,
        appAccountToken: String?
    ) async throws -> WeftBillingDriverPurchaseResult {
        throw WeftBillingDriverError(code: "unsupported", message: message)
    }

    func restore() async throws -> [WeftBillingTransactionRecord] {
        throw WeftBillingDriverError(code: "unsupported", message: message)
    }

    func currentEntitlements() async throws -> [WeftBillingTransactionRecord] {
        throw WeftBillingDriverError(code: "unsupported", message: message)
    }

    func finish(transactionId: String) async throws {
        throw WeftBillingDriverError(code: "unsupported", message: message)
    }
}

#if canImport(StoreKit)

/// The StoreKit 2 driver behind ``WeftBillingStoreKitBridge``.
///
/// It keeps the transactions it reported so `finish(transactionId:)` can finish the exact object
/// StoreKit handed out; StoreKit 2 has no finish-by-id API.
@available(iOS 15.0, macOS 12.0, *)
internal final class WeftBillingStoreKitDriver: WeftBillingDriver {
    private var transactions: [String: StoreKit.Transaction] = [:]
    private let lock = NSLock()

    func availability() -> String { "available" }

    func loadProducts(productIds: [String]) async throws -> [WeftBillingProductRecord] {
        do {
            let products = try await Product.products(for: productIds)
            return products.map(record(product:))
        } catch {
            throw map(error)
        }
    }

    func purchase(
        productId: String,
        appAccountToken: String?
    ) async throws -> WeftBillingDriverPurchaseResult {
        let product: Product
        do {
            guard let found = try await Product.products(for: [productId]).first else {
                throw WeftBillingDriverError(
                    code: "product_not_found",
                    message: "The App Store does not offer '\(productId)' for this account."
                )
            }
            product = found
        } catch let error as WeftBillingDriverError {
            throw error
        } catch {
            throw map(error)
        }

        var options: Set<Product.PurchaseOption> = []
        if let token = appAccountToken, let uuid = UUID(uuidString: token) {
            options.insert(.appAccountToken(uuid))
        }

        do {
            let result = try await product.purchase(options: options)
            switch result {
            case .success(let verification):
                let transaction = try verified(verification)
                let record = transactionRecord(
                    transaction: transaction,
                    jws: jwsRepresentation(of: verification)
                )
                cache(transaction)
                return .purchased(record)
            case .userCancelled:
                return .cancelled
            case .pending:
                return .pending
            @unknown default:
                throw WeftBillingDriverError(
                    code: "unknown",
                    message: "StoreKit returned an unrecognized purchase result."
                )
            }
        } catch let error as WeftBillingDriverError {
            throw error
        } catch {
            throw map(error)
        }
    }

    func restore() async throws -> [WeftBillingTransactionRecord] {
        do {
            try await AppStore.sync()
        } catch let error as StoreKitError {
            if case .userCancelled = error {
                // The user dismissed the App Store sign-in sheet; nothing changed.
                return []
            }
            throw map(error)
        } catch {
            throw map(error)
        }
        return try await currentEntitlements()
    }

    func currentEntitlements() async throws -> [WeftBillingTransactionRecord] {
        var records: [WeftBillingTransactionRecord] = []
        for await result in Transaction.currentEntitlements {
            guard case .verified(let transaction) = result else { continue }
            cache(transaction)
            records.append(
                transactionRecord(
                    transaction: transaction,
                    jws: jwsRepresentation(of: result)
                )
            )
        }
        return records
    }

    func finish(transactionId: String) async throws {
        guard let transaction = cached(transactionId) else {
            throw WeftBillingDriverError(
                code: "not_configured",
                message: "The transaction is not known to this bridge; call restore first."
            )
        }
        await transaction.finish()
    }

    /// The signed transaction a server verifies. StoreKit exposes it from iOS 16; an older OS
    /// returns an empty string instead of a value the app's server must not trust.
    private func jwsRepresentation(of result: VerificationResult<StoreKit.Transaction>) -> String {
        if #available(iOS 16.0, macOS 13.0, *) {
            return result.jwsRepresentation
        }
        return ""
    }

    private func verified<T>(_ result: VerificationResult<T>) throws -> T {
        switch result {
        case .verified(let value):
            return value
        case .unverified(_, let error):
            throw WeftBillingDriverError(
                code: "verification_failed",
                message: error.localizedDescription
            )
        }
    }

    private func cache(_ transaction: StoreKit.Transaction) {
        lock.lock()
        transactions[String(transaction.id)] = transaction
        lock.unlock()
    }

    private func cached(_ transactionId: String) -> StoreKit.Transaction? {
        lock.lock()
        defer { lock.unlock() }
        return transactions[transactionId]
    }

    private func record(product: Product) -> WeftBillingProductRecord {
        WeftBillingProductRecord(
            productId: product.id,
            displayName: product.displayName,
            productDescription: product.description,
            displayPrice: product.displayPrice,
            currencyCode: product.priceFormatStyle.currencyCode,
            productType: typeName(product.type),
            subscriptionPeriod: product.subscription.map { iso8601(period: $0.subscriptionPeriod) }
        )
    }

    private func transactionRecord(
        transaction: StoreKit.Transaction,
        jws: String
    ) -> WeftBillingTransactionRecord {
        WeftBillingTransactionRecord(
            transactionId: String(transaction.id),
            originalTransactionId: String(transaction.originalID),
            productId: transaction.productID,
            purchaseDateMillis: millis(transaction.purchaseDate),
            expirationDateMillis: transaction.expirationDate.map { NSNumber(value: millis($0)) },
            revocationDateMillis: transaction.revocationDate.map { NSNumber(value: millis($0)) },
            quantity: 1,
            jwsRepresentation: jws,
            environment: nil,
            ownershipType: ownershipName(transaction.ownershipType),
            appAccountToken: transaction.appAccountToken?.uuidString
        )
    }

    private func millis(_ date: Date) -> Int64 {
        Int64((date.timeIntervalSince1970 * 1000).rounded())
    }

    private func typeName(_ type: Product.ProductType) -> String {
        switch type {
        case .consumable: return "consumable"
        case .nonConsumable: return "non_consumable"
        case .autoRenewable: return "auto_renewable_subscription"
        case .nonRenewable: return "non_renewing_subscription"
        default: return "unknown"
        }
    }

    private func ownershipName(_ ownership: StoreKit.Transaction.OwnershipType) -> String {
        switch ownership {
        case .purchased: return "purchased"
        case .familyShared: return "family_shared"
        default: return "unknown"
        }
    }

    private func iso8601(period: Product.SubscriptionPeriod) -> String {
        let (value, designator): (Int, String)
        switch period.unit {
        case .day: (value, designator) = (period.value, "D")
        case .week: (value, designator) = (period.value, "W")
        case .month: (value, designator) = (period.value, "M")
        case .year: (value, designator) = (period.value, "Y")
        @unknown default: (value, designator) = (period.value, "D")
        }
        return "P\(value)\(designator)"
    }

    private func map(_ error: Error) -> WeftBillingDriverError {
        if let driverError = error as? WeftBillingDriverError {
            return driverError
        }
        if let storeKitError = error as? StoreKitError {
            switch storeKitError {
            case .userCancelled:
                return WeftBillingDriverError(code: "cancelled", message: "The user cancelled.")
            case .networkError:
                return WeftBillingDriverError(code: "network", message: "The App Store could not be reached.")
            case .notAvailableInStorefront:
                return WeftBillingDriverError(
                    code: "product_not_found",
                    message: "The product is not available in this storefront."
                )
            case .notEntitled:
                return WeftBillingDriverError(
                    code: "not_configured",
                    message: "The app is not entitled to make this StoreKit request."
                )
            case .unknown:
                return WeftBillingDriverError(code: "unknown", message: "StoreKit reported an unknown failure.")
            default:
                return WeftBillingDriverError(code: "store_unavailable", message: String(describing: storeKitError))
            }
        }
        if let purchaseError = error as? Product.PurchaseError {
            return WeftBillingDriverError(
                code: "not_configured",
                message: String(describing: purchaseError)
            )
        }
        return WeftBillingDriverError(code: "unknown", message: error.localizedDescription)
    }
}

#endif

/// The Objective-C-compatible StoreKit 2 façade Kotlin/Native calls.
///
/// Every method runs its work in a `Task` and answers through a completion handler, because
/// Kotlin/Native cannot call a Swift `async` function. Records carry store data only; the module's
/// Kotlin adapter maps them to the shared purchase models, and the app's server verifies the JWS.
@objc(WeftBillingStoreKitBridge)
public final class WeftBillingStoreKitBridge: NSObject {
    private let driver: WeftBillingDriver

    public override convenience init() {
        #if canImport(StoreKit)
        if #available(iOS 15.0, macOS 12.0, *) {
            self.init(driver: WeftBillingStoreKitDriver())
        } else {
            self.init(driver: WeftBillingUnsupportedDriver())
        }
        #else
        self.init(driver: WeftBillingUnsupportedDriver())
        #endif
    }

    internal init(driver: WeftBillingDriver) {
        self.driver = driver
        super.init()
    }

    /// `available` when StoreKit 2 can run on this OS, otherwise `unsupported`.
    @objc public func availability() -> String {
        driver.availability()
    }

    @objc(loadProductsWithProductIds:completion:)
    public func loadProducts(
        productIds: [String],
        completion: @escaping ([WeftBillingProductRecord], WeftBillingBridgeFailure?) -> Void
    ) {
        Task {
            do {
                let records = try await driver.loadProducts(productIds: productIds)
                completion(records, nil)
            } catch {
                completion([], Self.failure(from: error))
            }
        }
    }

    @objc(purchaseProductWithId:appAccountToken:completion:)
    public func purchase(
        productId: String,
        appAccountToken: String?,
        completion: @escaping (WeftBillingTransactionRecord?, String, WeftBillingBridgeFailure?) -> Void
    ) {
        Task {
            do {
                let result = try await driver.purchase(
                    productId: productId,
                    appAccountToken: appAccountToken
                )
                switch result {
                case .purchased(let record):
                    completion(record, "purchased", nil)
                case .pending:
                    completion(nil, "pending", nil)
                case .cancelled:
                    completion(nil, "cancelled", nil)
                }
            } catch {
                completion(nil, "failed", Self.failure(from: error))
            }
        }
    }

    @objc(restoreWithCompletion:)
    public func restore(
        completion: @escaping ([WeftBillingTransactionRecord], WeftBillingBridgeFailure?) -> Void
    ) {
        Task {
            do {
                let records = try await driver.restore()
                completion(records, nil)
            } catch {
                completion([], Self.failure(from: error))
            }
        }
    }

    @objc(currentEntitlementsWithCompletion:)
    public func currentEntitlements(
        completion: @escaping ([WeftBillingTransactionRecord], WeftBillingBridgeFailure?) -> Void
    ) {
        Task {
            do {
                let records = try await driver.currentEntitlements()
                completion(records, nil)
            } catch {
                completion([], Self.failure(from: error))
            }
        }
    }

    @objc(finishTransactionWithId:completion:)
    public func finish(
        transactionId: String,
        completion: @escaping (Bool, WeftBillingBridgeFailure?) -> Void
    ) {
        Task {
            do {
                try await driver.finish(transactionId: transactionId)
                completion(true, nil)
            } catch {
                completion(false, Self.failure(from: error))
            }
        }
    }

    private static func failure(from error: Error) -> WeftBillingBridgeFailure {
        if let driverError = error as? WeftBillingDriverError {
            return WeftBillingBridgeFailure(code: driverError.code, message: driverError.message)
        }
        return WeftBillingBridgeFailure(code: "unknown", message: error.localizedDescription)
    }
}
