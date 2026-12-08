import Foundation
import XCTest
@testable import WeftLiveKit

final class WeftLiveActivityBridgeTests: XCTestCase {
    func testAvailabilityAndInvalidOperationAreMapped() async {
        let driver = FakeDriver()
        let bridge = WeftLiveActivityBridge(driver: driver)

        XCTAssertEqual(bridge.availability(), "available")

        let invalid = await startResult(bridge, status: "completed")
        XCTAssertFalse(invalid.accepted)
        XCTAssertEqual(invalid.failureCode, "invalid_state")
        XCTAssertEqual(driver.requestCount, 0)
    }

    func testDisabledAndUnsupportedAvailabilityAreExposed() {
        let driver = FakeDriver()
        let bridge = WeftLiveActivityBridge(driver: driver)

        driver.availabilityCode = "disabled"
        XCTAssertEqual(bridge.availability(), "disabled")
        driver.availabilityCode = "unsupported"
        XCTAssertEqual(bridge.availability(), "unsupported")
    }

    func testStartCreatesAndThenUpdatesAnActiveActivity() async {
        let driver = FakeDriver()
        let bridge = WeftLiveActivityBridge(driver: driver)

        let created = await startResult(bridge, title: "Preparing")
        XCTAssertTrue(created.accepted)
        XCTAssertEqual(driver.requestCount, 1)

        driver.records = [WeftLiveActivityRecord(id: "order", state: "active")]
        let updated = await startResult(bridge, title: "Almost ready")
        XCTAssertTrue(updated.accepted)
        XCTAssertEqual(driver.updateCount, 1)
    }

    func testUpdateAndEndRequireOneActiveActivity() async {
        let driver = FakeDriver()
        let bridge = WeftLiveActivityBridge(driver: driver)

        let unknownUpdate = await updateResult(bridge)
        XCTAssertFalse(unknownUpdate.accepted)
        XCTAssertEqual(unknownUpdate.failureCode, "invalid_state")

        let unknownEnd = await endResult(bridge, status: "cancelled")
        XCTAssertFalse(unknownEnd.accepted)
        XCTAssertEqual(unknownEnd.failureCode, "invalid_state")

        driver.records = [WeftLiveActivityRecord(id: "order", state: "active")]
        let cancelled = await endResult(bridge, status: "cancelled")
        XCTAssertTrue(cancelled.accepted)
        XCTAssertEqual(driver.endCount, 1)
        XCTAssertTrue(driver.lastEndWasCancelled)
    }

    func testExactPayloadLimitIsAcceptedAndOneByteOverIsRejected() async {
        let driver = FakeDriver()
        let bridge = WeftLiveActivityBridge(driver: driver)
        let base = makeSnapshot(subtitle: "")
        let exactSubtitle = String(repeating: "a", count: 4096 - encodedPayloadSize(base))
        let exact = makeSnapshot(subtitle: exactSubtitle)
        XCTAssertEqual(encodedPayloadSize(exact), 4096)

        let accepted = await startResult(bridge, subtitle: exactSubtitle)
        XCTAssertTrue(accepted.accepted)

        let rejected = await startResult(bridge, subtitle: exactSubtitle + "a")
        XCTAssertFalse(rejected.accepted)
        XCTAssertEqual(rejected.failureCode, "payload_too_large")
        XCTAssertEqual(driver.requestCount, 1)
    }

    func testNativeFailuresAreMappedAndCompletionIsDeliveredOnce() async {
        let driver = FakeDriver()
        driver.failure = FakeError.nativeFailure
        let bridge = WeftLiveActivityBridge(driver: driver)

        var completionCount = 0
        let result = await withCheckedContinuation { continuation in
            bridge.start(
                id: "order",
                title: "Preparing",
                status: "active",
                subtitle: nil,
                progressCurrent: 1,
                progressTotal: 4,
                startedAtMillis: 100,
                endsAtMillis: 200,
                deepLink: "weft://orders/order",
            ) { result in
                completionCount += 1
                if completionCount == 1 {
                    continuation.resume(returning: result)
                }
            }
        }
        XCTAssertFalse(result.accepted)
        XCTAssertEqual(result.failureCode, "platform_failure")
        XCTAssertFalse(result.failureMessage?.isEmpty ?? true)
        for _ in 0..<10 { await Task.yield() }
        XCTAssertEqual(completionCount, 1)
    }

    func testDriverFailureCodesAreMapped() async {
        let failures: [(Error, String)] = [
            (WeftLiveActivityDriverError.unsupported, "unsupported"),
            (WeftLiveActivityDriverError.disabled, "disabled"),
            (WeftLiveActivityDriverError.invalidState, "invalid_state"),
            (WeftLiveActivityDriverError.notFound, "invalid_state"),
        ]

        for (failure, code) in failures {
            let driver = FakeDriver()
            driver.failure = failure
            let bridge = WeftLiveActivityBridge(driver: driver)
            let result = await startResult(bridge)
            XCTAssertFalse(result.accepted)
            XCTAssertEqual(result.failureCode, code)
            XCTAssertFalse(result.failureMessage?.isEmpty ?? true)
        }
    }

    func testARejectedOperationDoesNotOvertakeAnEarlierAcceptedOne() async {
        let driver = FakeDriver()
        driver.holdFirstRequest = true
        let bridge = WeftLiveActivityBridge(driver: driver)
        let completions = CompletionLog()

        bridge.start(
            id: "order",
            title: "First",
            status: "active",
            subtitle: nil,
            progressCurrent: 1,
            progressTotal: 4,
            startedAtMillis: 100,
            endsAtMillis: 200,
            deepLink: "weft://orders/order",
        ) { completions.record("accepted", accepted: $0.accepted) }
        guard await waitUntil("the first request reaches the driver", timeout: 10, { driver.firstRequestStarted }) else {
            driver.releaseFirstRequest()
            return
        }

        // A blank title is rejected by argument validation before the call is queued, on this
        // thread, while the first operation is still held inside the driver. The rejection must
        // not report ahead of the operation the caller made first.
        bridge.update(
            id: "order",
            title: " ",
            status: "active",
            subtitle: nil,
            progressCurrent: 2,
            progressTotal: 4,
            startedAtMillis: 100,
            endsAtMillis: 200,
            deepLink: nil,
        ) { completions.record("rejected", accepted: $0.accepted) }

        try? await Task.sleep(nanoseconds: 200_000_000)
        XCTAssertEqual(
            completions.names,
            [],
            "the rejected call reported while an earlier operation was still in flight",
        )

        driver.releaseFirstRequest()
        _ = await waitUntil("both completions", { completions.count == 2 })
        XCTAssertEqual(completions.names, ["accepted", "rejected"])
        XCTAssertEqual(completions.accepted, [true, false])
    }

    func testARejectedOperationKeepsItsPlaceAheadOfLaterOperations() async {
        let driver = FakeDriver()
        let bridge = WeftLiveActivityBridge(driver: driver)
        let completions = CompletionLog()

        bridge.start(
            id: "order",
            title: " ",
            status: "active",
            subtitle: nil,
            progressCurrent: nil,
            progressTotal: nil,
            startedAtMillis: nil,
            endsAtMillis: nil,
            deepLink: nil,
        ) { completions.record("rejected", accepted: $0.accepted) }
        bridge.start(
            id: "order",
            title: "First",
            status: "active",
            subtitle: nil,
            progressCurrent: 1,
            progressTotal: 4,
            startedAtMillis: 100,
            endsAtMillis: 200,
            deepLink: "weft://orders/order",
        ) { completions.record("accepted", accepted: $0.accepted) }

        _ = await waitUntil("both completions", { completions.count == 2 })
        XCTAssertEqual(completions.names, ["rejected", "accepted"])
        XCTAssertEqual(completions.accepted, [false, true])
        XCTAssertEqual(driver.requestCount, 1)
    }

    /// Records completions in the order the bridge delivered them. The bridge calls it from the
    /// main actor while the test reads from its own executor, so the log is behind a lock.
    private final class CompletionLog {
        private let lock = NSLock()
        private var entries: [(name: String, accepted: Bool)] = []

        func record(_ name: String, accepted: Bool) {
            lock.lock()
            entries.append((name, accepted))
            lock.unlock()
        }

        var names: [String] { snapshot.map { $0.name } }

        var accepted: [Bool] { snapshot.map { $0.accepted } }

        var count: Int { snapshot.count }

        private var snapshot: [(name: String, accepted: Bool)] {
            lock.lock()
            defer { lock.unlock() }
            return entries
        }
    }

    func testQueuedOperationsDoNotOvertakeAnEarlierNativeOperation() async {
        let driver = FakeDriver()
        driver.holdFirstRequest = true
        let bridge = WeftLiveActivityBridge(driver: driver)

        let firstTask = Task { await startResult(bridge, title: "First") }
        // Counting `Task.yield()`s budgets turns, not time: a hundred of them elapse in 1-5 ms,
        // which is less than the latency of the hop the bridge makes to the main actor, so the old
        // loop regularly finished before the first request could start and then failed a bridge
        // that serializes correctly. Wait on the signal itself, with a deadline.
        guard await waitUntil("the first request reaches the driver", timeout: 10, { driver.firstRequestStarted }) else {
            // A bridge that never dispatches the operation is a failure the deadline just reported;
            // returning here keeps it from turning into a wait on a hold that will never be released.
            driver.releaseFirstRequest()
            return
        }

        let secondTask = Task { await startResult(bridge, title: "Second") }
        // The queued operation needs the driver to be entered to overtake, and a live main actor
        // dispatches it within a few milliseconds, so a tenth of a second without a second driver
        // call is the queue holding it back rather than the runner being slow.
        try? await Task.sleep(nanoseconds: 100_000_000)
        XCTAssertEqual(driver.requestCount, 1)

        driver.releaseFirstRequest()
        let first = await firstTask.value
        let second = await secondTask.value
        XCTAssertTrue(first.accepted)
        XCTAssertTrue(second.accepted)
        XCTAssertEqual(driver.requestCount, 2)
    }

    private func startResult(
        _ bridge: WeftLiveActivityBridge,
        id: String = "order",
        title: String = "Preparing",
        status: String = "active",
        subtitle: String? = nil,
    ) async -> WeftLiveActivityBridgeResult {
        await withCheckedContinuation { continuation in
            bridge.start(
                id: id,
                title: title,
                status: status,
                subtitle: subtitle,
                progressCurrent: 1,
                progressTotal: 4,
                startedAtMillis: 100,
                endsAtMillis: 200,
                deepLink: "weft://orders/order",
            ) { result in
                continuation.resume(returning: result)
            }
        }
    }

    private func updateResult(_ bridge: WeftLiveActivityBridge) async -> WeftLiveActivityBridgeResult {
        await withCheckedContinuation { continuation in
            bridge.update(
                id: "order",
                title: "Update",
                status: "active",
                subtitle: nil,
                progressCurrent: 2,
                progressTotal: 4,
                startedAtMillis: 100,
                endsAtMillis: 200,
                deepLink: nil,
            ) { result in
                continuation.resume(returning: result)
            }
        }
    }

    private func endResult(
        _ bridge: WeftLiveActivityBridge,
        status: String,
    ) async -> WeftLiveActivityBridgeResult {
        await withCheckedContinuation { continuation in
            bridge.end(
                id: "order",
                title: "Finished",
                status: status,
                subtitle: nil,
                progressCurrent: 4,
                progressTotal: 4,
                startedAtMillis: 100,
                endsAtMillis: 200,
                deepLink: nil,
            ) { result in
                continuation.resume(returning: result)
            }
        }
    }

    /// Polls `condition` until it holds or `timeout` elapses. Polling on a timer keeps the wait
    /// proportional to wall-clock time, so a loaded runner slows the wait down with the work rather
    /// than spending a fixed number of scheduling turns before the work has had a chance to run.
    private func waitUntil(
        _ description: String,
        timeout: TimeInterval = 10,
        _ condition: () -> Bool,
    ) async -> Bool {
        let deadline = Date().addingTimeInterval(timeout)
        while !condition() {
            guard Date() < deadline else {
                XCTFail("timed out after \(timeout)s waiting for \(description)")
                return false
            }
            try? await Task.sleep(nanoseconds: 1_000_000)
        }
        return true
    }

    private func makeSnapshot(subtitle: String?) -> WeftLiveActivitySnapshot {
        WeftLiveActivitySnapshot(
            title: "Preparing",
            subtitle: subtitle,
            status: "active",
            progressCurrent: 1,
            progressTotal: 4,
            startedAtMillis: 100,
            endsAtMillis: 200,
            deepLink: "weft://orders/order",
        )
    }
}

/// Records what the bridge asked the platform to do. The bridge reaches it from the main actor
/// while the test reads from its own executor, so every field the two sides share is behind a lock;
/// the flags the test sets before a call starts stay plain.
private final class FakeDriver: WeftLiveActivityDriver {
    var availabilityCode = "available"
    var records: [WeftLiveActivityRecord] = []
    var failure: Error?
    var holdFirstRequest = false

    private let lock = NSLock()
    private var requestCalls = 0
    private var updateCalls = 0
    private var endCalls = 0
    private var endWasCancelled = false
    private var firstRequestHasStarted = false
    private var firstRequestContinuation: CheckedContinuation<Void, Never>?

    var requestCount: Int { withLock { requestCalls } }
    var updateCount: Int { withLock { updateCalls } }
    var endCount: Int { withLock { endCalls } }
    var lastEndWasCancelled: Bool { withLock { endWasCancelled } }
    var firstRequestStarted: Bool { withLock { firstRequestHasStarted } }

    func activities() -> [WeftLiveActivityRecord] { records }

    func request(id: String, state: WeftLiveActivitySnapshot) async throws {
        try throwFailureIfNeeded()
        let holdsFirstRequest = withLock { () -> Bool in
            requestCalls += 1
            return holdFirstRequest && requestCalls == 1
        }
        guard holdsFirstRequest else { return }
        await withCheckedContinuation { continuation in
            withLock {
                // Publish the continuation before the flag: a reader that sees the start can then
                // always find the hold and release it, which the old order did not guarantee.
                firstRequestContinuation = continuation
                firstRequestHasStarted = true
            }
        }
    }

    func update(id: String, state: WeftLiveActivitySnapshot) async throws {
        try throwFailureIfNeeded()
        withLock { updateCalls += 1 }
    }

    func end(id: String, state: WeftLiveActivitySnapshot, cancelled: Bool) async throws {
        try throwFailureIfNeeded()
        withLock {
            endCalls += 1
            endWasCancelled = cancelled
        }
    }

    private func throwFailureIfNeeded() throws {
        if let failure { throw failure }
    }

    func releaseFirstRequest() {
        let continuation = withLock { () -> CheckedContinuation<Void, Never>? in
            defer { firstRequestContinuation = nil }
            return firstRequestContinuation
        }
        continuation?.resume()
    }

    private func withLock<T>(_ body: () -> T) -> T {
        lock.lock()
        defer { lock.unlock() }
        return body()
    }
}

private enum FakeError: Error {
    case nativeFailure
}
