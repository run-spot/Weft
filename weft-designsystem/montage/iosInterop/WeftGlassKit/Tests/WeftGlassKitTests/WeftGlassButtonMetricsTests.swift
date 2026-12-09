import XCTest
@testable import WeftGlassKit

/// The glass button's geometry decides how much room Compose reserves for a label UIKit draws, so
/// these tests pin the padding, the 44 pt floor, and the Dynamic Type ceiling the adapter relies on.
final class WeftGlassButtonMetricsTests: XCTestCase {
    func testMinimumHeightIsTheFortyFourPointTouchTarget() {
        XCTAssertEqual(WeftGlassButtonMetrics.minimumHeight, 44)
    }

    func testContentHeightKeepsTheMinimumForAShortLabel() {
        // A 15 pt system font's line is around 18 pt, and two 10 pt paddings still leave the button
        // at the 44 pt floor rather than a shorter control.
        XCTAssertEqual(WeftGlassButtonMetrics.contentHeight(lineHeight: 18), 44)
    }

    func testContentHeightGrowsWithALargeLabel() {
        XCTAssertEqual(
            WeftGlassButtonMetrics.contentHeight(lineHeight: 30),
            30 + WeftGlassButtonMetrics.verticalPadding * 2,
            accuracy: 0.0001
        )
    }

    func testContentHeightIgnoresAnUnusableLineHeight() {
        XCTAssertEqual(WeftGlassButtonMetrics.contentHeight(lineHeight: .nan), 44)
        XCTAssertEqual(WeftGlassButtonMetrics.contentHeight(lineHeight: -4), 44)
    }

    func testResolvedFontSizeFallsBackWhenTheTokenHasNone() {
        XCTAssertEqual(WeftGlassButtonMetrics.resolvedFontSize(0), WeftGlassButtonMetrics.defaultFontSize)
        XCTAssertEqual(WeftGlassButtonMetrics.resolvedFontSize(.nan), WeftGlassButtonMetrics.defaultFontSize)
        XCTAssertEqual(WeftGlassButtonMetrics.resolvedFontSize(-2), WeftGlassButtonMetrics.defaultFontSize)
        XCTAssertEqual(WeftGlassButtonMetrics.resolvedFontSize(17), 17)
    }

    func testMaximumPointSizeCapsDynamicTypeGrowth() {
        XCTAssertEqual(WeftGlassButtonMetrics.maximumPointSize(for: 15), 21, accuracy: 0.0001)
        XCTAssertEqual(
            WeftGlassButtonMetrics.maximumPointSize(for: 0),
            WeftGlassButtonMetrics.defaultFontSize * WeftGlassButtonMetrics.maximumDynamicTypeScale,
            accuracy: 0.0001
        )
    }

    func testPaddingLeavesTheLabelInsetsOnBothSides() {
        // The twin Compose measures uses the same 17 pt horizontal inset, one point more than the
        // 16 dp a Compose button keeps so UIKit does not truncate a label Compose fitted.
        XCTAssertEqual(WeftGlassButtonMetrics.horizontalPadding, 17)
        XCTAssertEqual(WeftGlassButtonMetrics.verticalPadding, 10)
    }
}
