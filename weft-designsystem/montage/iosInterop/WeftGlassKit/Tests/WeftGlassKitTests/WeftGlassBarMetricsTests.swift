import XCTest
@testable import WeftGlassKit

/// The bar's geometry decides where the icon and label sit inside the height Compose gives the
/// view, so these tests pin the arithmetic the UIKit layout depends on.
final class WeftGlassBarMetricsTests: XCTestCase {
    func testContentHeightLeavesTheBottomInsetToTheHomeIndicator() {
        XCTAssertEqual(WeftGlassBarMetrics.contentHeight(totalHeight: 56, bottomInset: 0), 56)
        XCTAssertEqual(
            WeftGlassBarMetrics.contentHeight(totalHeight: 90, bottomInset: 34),
            56,
            accuracy: 0.0001
        )
    }

    func testContentHeightNeverGoesNegative() {
        XCTAssertEqual(WeftGlassBarMetrics.contentHeight(totalHeight: 20, bottomInset: 34), 0)
        XCTAssertEqual(WeftGlassBarMetrics.contentHeight(totalHeight: 0, bottomInset: -10), 0)
    }

    func testItemWidthSplitsTheBarEvenly() {
        XCTAssertEqual(WeftGlassBarMetrics.itemWidth(totalWidth: 390, itemCount: 3), 130)
        XCTAssertEqual(WeftGlassBarMetrics.itemWidth(totalWidth: 390, itemCount: 5), 78)
    }

    func testItemWidthIsZeroWithoutDestinations() {
        XCTAssertEqual(WeftGlassBarMetrics.itemWidth(totalWidth: 390, itemCount: 0), 0)
    }

    func testIconTopCentresTheIconAndLabelStack() {
        let labelHeight: CGFloat = 15
        let stack = WeftGlassBarMetrics.iconPointSize + WeftGlassBarMetrics.iconLabelSpacing + labelHeight
        XCTAssertEqual(
            WeftGlassBarMetrics.iconTop(contentHeight: 56, labelHeight: labelHeight),
            (56 - stack) / 2,
            accuracy: 0.0001
        )
        XCTAssertEqual(WeftGlassBarMetrics.iconTop(contentHeight: 4, labelHeight: labelHeight), 0)
    }
}
