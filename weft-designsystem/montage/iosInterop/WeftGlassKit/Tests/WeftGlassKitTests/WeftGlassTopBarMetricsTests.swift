import XCTest
@testable import WeftGlassKit

/// The top bar's geometry decides where the title and the two control groups sit inside the height
/// Compose gives the view, so these tests pin the arithmetic the UIKit layout depends on.
final class WeftGlassTopBarMetricsTests: XCTestCase {
    func testTotalHeightAddsTheStatusBarInsetItCarries() {
        XCTAssertEqual(WeftGlassTopBarMetrics.totalHeight(topInset: 0), 56)
        XCTAssertEqual(WeftGlassTopBarMetrics.totalHeight(topInset: 47), 103)
    }

    func testTotalHeightIgnoresANegativeInset() {
        XCTAssertEqual(WeftGlassTopBarMetrics.totalHeight(topInset: -20), 56)
    }

    func testContentHeightIsTheStripBelowTheStatusBar() {
        XCTAssertEqual(
            WeftGlassTopBarMetrics.contentHeight(totalHeight: 103, topInset: 47),
            56,
            accuracy: 0.0001
        )
        XCTAssertEqual(WeftGlassTopBarMetrics.contentHeight(totalHeight: 40, topInset: 47), 0)
    }

    func testControlOriginPutsTheIconAtTheBarInset() {
        // A 44 pt hit target around a 24 pt icon: the icon's left edge lands at 16 pt when the
        // control starts at 6 pt.
        XCTAssertEqual(WeftGlassTopBarMetrics.controlOriginX(), 6, accuracy: 0.0001)
        XCTAssertEqual(
            WeftGlassTopBarMetrics.controlOriginX() +
                (WeftGlassTopBarMetrics.controlPointSize - WeftGlassTopBarMetrics.iconPointSize) / 2,
            WeftGlassTopBarMetrics.horizontalInset,
            accuracy: 0.0001
        )
    }

    func testLeadingFrameIsCentredInTheStrip() {
        let frame = WeftGlassTopBarMetrics.leadingFrame(topInset: 47, contentHeight: 56)
        XCTAssertEqual(frame.origin.x, 6, accuracy: 0.0001)
        XCTAssertEqual(frame.origin.y, 47 + 6, accuracy: 0.0001)
        XCTAssertEqual(frame.size.width, 44, accuracy: 0.0001)
        XCTAssertEqual(frame.size.height, 44, accuracy: 0.0001)
    }

    func testTitleStartsPastTheLeadingIconAndItsGap() {
        XCTAssertEqual(
            WeftGlassTopBarMetrics.titleOriginX(hasLeading: true),
            16 + 24 + 12,
            accuracy: 0.0001
        )
        XCTAssertEqual(WeftGlassTopBarMetrics.titleOriginX(hasLeading: false), 16, accuracy: 0.0001)
    }

    func testActionsAreLaidOutFromTheTrailingEdge() {
        let frames = WeftGlassTopBarMetrics.actionFrames(
            count: 2,
            totalWidth: 390,
            topInset: 47,
            contentHeight: 56
        )
        XCTAssertEqual(frames.count, 2)
        // The rightmost control's hit target ends 6 pt from the edge, which puts its icon at 16.
        XCTAssertEqual(frames[0].maxX, 390 - 6, accuracy: 0.0001)
        XCTAssertEqual(frames[0].origin.y, 47 + 6, accuracy: 0.0001)
        XCTAssertEqual(frames[1].maxX, frames[0].minX - 8, accuracy: 0.0001)
    }

    func testActionFramesAreEmptyWithoutActions() {
        XCTAssertTrue(
            WeftGlassTopBarMetrics.actionFrames(
                count: 0,
                totalWidth: 390,
                topInset: 0,
                contentHeight: 56
            ).isEmpty
        )
    }

    func testTitleKeepsTheSpaceBetweenTheControls() {
        let width = WeftGlassTopBarMetrics.titleWidth(
            totalWidth: 390,
            hasLeading: true,
            actionCount: 1
        )
        // 390 - 6 - 44 = 340 is the left edge of the trailing control; the title ends 12 pt before
        // it and starts at 52.
        XCTAssertEqual(width, 340 - 12 - 52, accuracy: 0.0001)
        XCTAssertEqual(
            WeftGlassTopBarMetrics.titleWidth(totalWidth: 390, hasLeading: false, actionCount: 0),
            390 - 16 - 16,
            accuracy: 0.0001
        )
    }

    func testTitleWidthNeverGoesNegative() {
        XCTAssertEqual(
            WeftGlassTopBarMetrics.titleWidth(totalWidth: 60, hasLeading: true, actionCount: 3),
            0
        )
    }

    func testTitleIsCentredVerticallyInTheStrip() {
        XCTAssertEqual(
            WeftGlassTopBarMetrics.titleOriginY(topInset: 47, contentHeight: 56, titleHeight: 22),
            47 + 17,
            accuracy: 0.0001
        )
        XCTAssertEqual(
            WeftGlassTopBarMetrics.titleOriginY(topInset: 0, contentHeight: 10, titleHeight: 22),
            0
        )
    }
}
