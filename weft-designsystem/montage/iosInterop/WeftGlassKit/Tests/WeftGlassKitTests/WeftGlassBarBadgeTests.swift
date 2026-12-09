import XCTest
@testable import WeftGlassKit

/// The badge's geometry decides where the mark sits on an icon and how wide it grows with its text,
/// so these tests pin the arithmetic the UIKit layout depends on. They run on the macOS host, where
/// UIKit does not exist, which is why the numbers live apart from the view.
final class WeftGlassBarBadgeTests: XCTestCase {
    func testASingleDigitKeepsTheMinimumPill() {
        XCTAssertEqual(WeftGlassBarBadgeMetrics.width(textWidth: 0), WeftGlassBarBadgeMetrics.minWidth)
        XCTAssertEqual(WeftGlassBarBadgeMetrics.width(textWidth: 4), WeftGlassBarBadgeMetrics.minWidth)
        XCTAssertEqual(WeftGlassBarBadgeMetrics.width(textWidth: 6), WeftGlassBarBadgeMetrics.minWidth)
    }

    func testAWiderTextGrowsThePillByItsPadding() {
        let textWidth: CGFloat = 12
        XCTAssertEqual(
            WeftGlassBarBadgeMetrics.width(textWidth: textWidth),
            textWidth + WeftGlassBarBadgeMetrics.horizontalPadding * 2,
            accuracy: 0.0001
        )
    }

    func testANegativeTextWidthIsTreatedAsEmpty() {
        XCTAssertEqual(WeftGlassBarBadgeMetrics.width(textWidth: -4), WeftGlassBarBadgeMetrics.minWidth)
    }

    func testThePillHangsPastTheIconsTrailingCornerAndAboveIt() {
        let icon = CGRect(x: 33, y: 10, width: 24, height: 24)
        let bounds = CGRect(x: 0, y: 0, width: 130, height: 56)
        let frame = WeftGlassBarBadgeMetrics.frame(iconFrame: icon, textWidth: 0, bounds: bounds)

        XCTAssertEqual(frame.width, WeftGlassBarBadgeMetrics.minWidth, accuracy: 0.0001)
        XCTAssertEqual(frame.midX, icon.maxX, accuracy: 0.0001)
        XCTAssertEqual(frame.midY, icon.minY, accuracy: 0.0001)
    }

    func testThePillStaysInsideTheItemAtItsTrailingEdge() {
        // The last destination of a 78 pt item: an unclamped pill would end 2 pt past the edge.
        let icon = CGRect(x: 48, y: 10, width: 24, height: 24)
        let bounds = CGRect(x: 0, y: 0, width: 78, height: 56)
        let frame = WeftGlassBarBadgeMetrics.frame(iconFrame: icon, textWidth: 0, bounds: bounds)

        XCTAssertEqual(frame.maxX, bounds.maxX, accuracy: 0.0001)
        XCTAssertGreaterThanOrEqual(frame.minX, bounds.minX)
    }

    func testThePillStaysInsideTheItemAtItsTopEdge() {
        let icon = CGRect(x: 20, y: 1, width: 24, height: 24)
        let bounds = CGRect(x: 0, y: 0, width: 130, height: 56)
        let frame = WeftGlassBarBadgeMetrics.frame(iconFrame: icon, textWidth: 0, bounds: bounds)

        XCTAssertEqual(frame.minY, bounds.minY, accuracy: 0.0001)
    }

    func testThePillIsACapsule() {
        XCTAssertEqual(
            WeftGlassBarBadgeMetrics.cornerRadius,
            WeftGlassBarBadgeMetrics.height / 2,
            accuracy: 0.0001
        )
    }
}
