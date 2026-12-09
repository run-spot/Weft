import XCTest
@testable import WeftGlassKit

/// The bar's geometry decides where the capsule sits inside the height Compose reserves, and where
/// each destination's hit target sits inside the capsule, so these tests pin the arithmetic the
/// UIKit layout and `heightWithBottomInset:` depend on.
final class WeftGlassBarMetricsTests: XCTestCase {
    /// A 34 pt home-indicator inset, the depth of every current iPhone.
    private let phoneInset: CGFloat = 34

    func testTotalHeightIsTheCapsulePlusItsGapToTheWindowEdge() {
        XCTAssertEqual(WeftGlassBarMetrics.totalHeight(bottomInset: phoneInset), 83)
        XCTAssertEqual(WeftGlassBarMetrics.bottomMargin(bottomInset: phoneInset), 21)
        // A phone without a home indicator keeps the same gap: the capsule is anchored to the
        // window's bottom edge, not to the safe area.
        XCTAssertEqual(WeftGlassBarMetrics.totalHeight(bottomInset: 0), 83)
    }

    func testTotalHeightGrowsWithADeeperInsetInsteadOfCoveringIt() {
        XCTAssertEqual(WeftGlassBarMetrics.bottomMargin(bottomInset: 60), 47)
        XCTAssertEqual(WeftGlassBarMetrics.totalHeight(bottomInset: 60), 109)
    }

    func testTotalHeightIgnoresANegativeInset() {
        XCTAssertEqual(WeftGlassBarMetrics.bottomMargin(bottomInset: -10), 21)
        XCTAssertEqual(WeftGlassBarMetrics.totalHeight(bottomInset: -10), 83)
    }

    func testCapsuleIsCentredAndRestsOnItsGap() {
        let capsule = WeftGlassBarMetrics.capsuleFrame(
            totalWidth: 390,
            totalHeight: 83,
            bottomInset: phoneInset,
            itemCount: 3
        )
        XCTAssertEqual(capsule.minX, 58.5, accuracy: 0.0001)
        XCTAssertEqual(capsule.minY, 0)
        XCTAssertEqual(capsule.width, 273)
        XCTAssertEqual(capsule.height, 62)
    }

    func testCapsuleNarrowsToThreeDestinationsButNotToFive() {
        XCTAssertEqual(WeftGlassBarMetrics.capsuleWidth(availableWidth: 390, itemCount: 3), 273)
        XCTAssertEqual(WeftGlassBarMetrics.capsuleWidth(availableWidth: 390, itemCount: 2), 182)
        XCTAssertEqual(WeftGlassBarMetrics.capsuleWidth(availableWidth: 390, itemCount: 5), 348)
    }

    func testCapsuleKeepsItsSideInsetOnANarrowWindow() {
        // 320 pt wide (the narrowest current iPhone): 320 - 42 = 278 is narrower than 3 * 91.
        XCTAssertEqual(WeftGlassBarMetrics.capsuleWidth(availableWidth: 320, itemCount: 5), 278)
        XCTAssertEqual(WeftGlassBarMetrics.capsuleWidth(availableWidth: 100, itemCount: 3), 58)
        XCTAssertEqual(WeftGlassBarMetrics.capsuleWidth(availableWidth: 0, itemCount: 0), 0)
    }

    func testCapsuleCornerRadiusIsHalfTheCapsule() {
        XCTAssertEqual(WeftGlassBarMetrics.capsuleCornerRadius, 31)
    }

    func testItemsSitInsideTheCapsuleWithTheirInset() {
        let frames = WeftGlassBarMetrics.itemFrames(
            totalWidth: 390,
            totalHeight: 83,
            bottomInset: phoneInset,
            itemCount: 5
        )
        XCTAssertEqual(frames.count, 5)
        guard let first = frames.first, let last = frames.last else { return XCTFail("no items") }
        // Capsule at x 21, width 348; 4 pt inset leaves 25..365 and a 54 pt hit target.
        XCTAssertEqual(first.minX, 25)
        XCTAssertEqual(first.minY, 4)
        XCTAssertEqual(first.width, 68)
        XCTAssertEqual(first.height, 54)
        XCTAssertEqual(frames[1].minX, 93)
        XCTAssertEqual(last.maxX, 365)
    }

    func testItemFramesNeedDestinations() {
        XCTAssertTrue(
            WeftGlassBarMetrics.itemFrames(
                totalWidth: 390,
                totalHeight: 83,
                bottomInset: phoneInset,
                itemCount: 0
            ).isEmpty
        )
    }

    func testItemHeightClearsTheMinimumHitTarget() {
        XCTAssertEqual(WeftGlassBarMetrics.itemHeight, 54)
        XCTAssertGreaterThanOrEqual(WeftGlassBarMetrics.itemHeight, 44)
    }

    func testIconTopCentresTheIconAndLabelStackInAnItem() {
        let labelHeight: CGFloat = 15
        let stack = WeftGlassBarMetrics.iconPointSize + WeftGlassBarMetrics.iconLabelSpacing + labelHeight
        XCTAssertEqual(
            WeftGlassBarMetrics.iconTop(itemHeight: 54, labelHeight: labelHeight),
            (54 - stack) / 2,
            accuracy: 0.0001
        )
        XCTAssertEqual(WeftGlassBarMetrics.iconTop(itemHeight: 4, labelHeight: labelHeight), 0)
    }
}
