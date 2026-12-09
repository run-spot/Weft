import XCTest
@testable import WeftGlassKit

/// The alert's numbers are what the Compose alert aims at and what a review can hold still, and the
/// layout rules are what the three leaves and the system alert have to agree on. These tests pin both.
final class WeftAlertMetricsTests: XCTestCase {
    func testCardMeasurementsMatchTheMeasuredSystemAlert() {
        XCTAssertEqual(WeftAlertMetrics.preferredWidth, 320)
        XCTAssertEqual(WeftAlertMetrics.actionHeight, 48)
        XCTAssertEqual(WeftAlertMetrics.actionInset, 16)
        XCTAssertEqual(WeftAlertMetrics.actionGap, 8)
    }

    func testTwoActionsShareARowAndThreeStack() {
        XCTAssertFalse(WeftAlertMetrics.stacksActions(count: 1))
        XCTAssertFalse(WeftAlertMetrics.stacksActions(count: 2))
        XCTAssertTrue(WeftAlertMetrics.stacksActions(count: 3))
        XCTAssertTrue(WeftAlertMetrics.stacksActions(count: 4))
    }

    func testTheCancelActionTakesTheLeadingColumn() {
        XCTAssertEqual(WeftAlertMetrics.sideBySideColumn(index: 0), 0)
        XCTAssertEqual(WeftAlertMetrics.sideBySideColumn(index: 1), 1)
        // An index past the pair is a caller error on the Compose path; it must not produce a negative
        // column here either.
        XCTAssertEqual(WeftAlertMetrics.sideBySideColumn(index: 2), 0)
    }

    func testThreeActionsAreWithinTheRecommendationAndFourAreNot() {
        XCTAssertFalse(WeftAlertMetrics.exceedsRecommendedActions(count: 1))
        XCTAssertFalse(WeftAlertMetrics.exceedsRecommendedActions(count: 3))
        XCTAssertTrue(WeftAlertMetrics.exceedsRecommendedActions(count: 4))
    }
}
