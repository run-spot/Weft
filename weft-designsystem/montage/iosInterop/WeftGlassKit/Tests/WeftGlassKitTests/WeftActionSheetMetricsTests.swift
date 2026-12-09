import XCTest
@testable import WeftGlassKit

/// An action sheet's shape — a popover with the caller's anchor, an iPad popover with none, or the
/// system's centred sheet — decides whether UIKit draws a cancel row and what it points at. These
/// tests pin the three decisions and the rectangle arithmetic behind them, because the presenter
/// itself cannot run on a macOS host.
final class WeftActionSheetMetricsTests: XCTestCase {
    func testRowHeightMatchesTheComposeRow() {
        // The Compose leaves draw `MontageActionSheetRowHeight`; a different native height would make
        // the sheet change weight when a screen moves between platforms.
        XCTAssertEqual(WeftActionSheetMetrics.rowHeight, 52, accuracy: 0.0001)
    }

    func testACallerAnchorMakesAPopoverOnAnyIdiom() {
        XCTAssertTrue(WeftActionSheetMetrics.usesPopover(hasAnchor: true, isPad: true))
        XCTAssertTrue(WeftActionSheetMetrics.usesPopover(hasAnchor: true, isPad: false))
    }

    func testOnlyAnIpadWithoutAnAnchorStillUsesAPopover() {
        XCTAssertTrue(WeftActionSheetMetrics.usesPopover(hasAnchor: false, isPad: true))
        // iPhone without an anchor keeps the system's centred sheet instead of a synthesised popover.
        XCTAssertFalse(WeftActionSheetMetrics.usesPopover(hasAnchor: false, isPad: false))
    }

    func testOnlyAnIpadWithoutAnAnchorFallsBackToTheCentre() {
        XCTAssertTrue(WeftActionSheetMetrics.usesCentredAnchor(hasAnchor: false, isPad: true))
        XCTAssertFalse(WeftActionSheetMetrics.usesCentredAnchor(hasAnchor: false, isPad: false))
        XCTAssertFalse(WeftActionSheetMetrics.usesCentredAnchor(hasAnchor: true, isPad: true))
        XCTAssertFalse(WeftActionSheetMetrics.usesCentredAnchor(hasAnchor: true, isPad: false))
    }

    func testTheCancelRowSurvivesOnlyOnTheCentredSheet() {
        XCTAssertTrue(WeftActionSheetMetrics.keepsCancelRow(hasAnchor: false, isPad: false))
        XCTAssertFalse(WeftActionSheetMetrics.keepsCancelRow(hasAnchor: true, isPad: false))
        XCTAssertFalse(WeftActionSheetMetrics.keepsCancelRow(hasAnchor: true, isPad: true))
        XCTAssertFalse(WeftActionSheetMetrics.keepsCancelRow(hasAnchor: false, isPad: true))
    }

    func testAnAnchorInAViewAtTheWindowOriginKeepsItsRectangle() {
        let sourceRect = WeftActionSheetMetrics.sourceRect(
            anchor: CGRect(x: 20, y: 40, width: 44, height: 44),
            sourceViewFrameInWindow: CGRect(x: 0, y: 0, width: 390, height: 844),
            sourceViewBounds: CGRect(x: 0, y: 0, width: 390, height: 844)
        )
        XCTAssertEqual(sourceRect, CGRect(x: 20, y: 40, width: 44, height: 44))
    }

    func testAnAnchorIsMovedIntoAViewThatStartsBelowTheWindowTop() {
        // The sheet is presented from the key window's topmost controller, whose view can start below
        // the status bar; the caller measured in window coordinates.
        let sourceRect = WeftActionSheetMetrics.sourceRect(
            anchor: CGRect(x: 20, y: 140, width: 44, height: 44),
            sourceViewFrameInWindow: CGRect(x: 0, y: 100, width: 390, height: 744),
            sourceViewBounds: CGRect(x: 0, y: 0, width: 390, height: 744)
        )
        XCTAssertEqual(sourceRect, CGRect(x: 20, y: 40, width: 44, height: 44))
    }

    func testAnAnchorPartlyOutsideTheViewIsClippedToIt() {
        let sourceRect = WeftActionSheetMetrics.sourceRect(
            anchor: CGRect(x: 360, y: 20, width: 60, height: 20),
            sourceViewFrameInWindow: CGRect(x: 0, y: 0, width: 390, height: 844),
            sourceViewBounds: CGRect(x: 0, y: 0, width: 390, height: 844)
        )
        XCTAssertEqual(sourceRect, CGRect(x: 360, y: 20, width: 30, height: 20))
    }

    func testAnAnchorWithNoAreaStaysAtItsOwnPoint() {
        // A caret or a zero-height row is still the control the caller named, so it is widened around
        // its own point rather than moved to the view's centre.
        let sourceRect = WeftActionSheetMetrics.sourceRect(
            anchor: CGRect(x: 60, y: 90, width: 0, height: 0),
            sourceViewFrameInWindow: CGRect(x: 0, y: 0, width: 390, height: 844),
            sourceViewBounds: CGRect(x: 0, y: 0, width: 390, height: 844)
        )
        XCTAssertEqual(sourceRect.width, WeftActionSheetMetrics.minimumAnchorSide, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.height, WeftActionSheetMetrics.minimumAnchorSide, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.midX, 60, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.midY, 90, accuracy: 0.0001)
    }

    func testAnAnchorOutsideTheViewIsKeptAtTheNearestEdge() {
        let sourceRect = WeftActionSheetMetrics.sourceRect(
            anchor: CGRect(x: 500, y: 900, width: 44, height: 44),
            sourceViewFrameInWindow: CGRect(x: 0, y: 0, width: 390, height: 844),
            sourceViewBounds: CGRect(x: 0, y: 0, width: 390, height: 844)
        )
        XCTAssertEqual(sourceRect.midX, 390, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.midY, 844, accuracy: 0.0001)
    }

    func testTheCentredAnchorSitsInTheMiddleOfTheView() {
        let sourceRect = WeftActionSheetMetrics.centredSourceRect(
            in: CGRect(x: 0, y: 0, width: 390, height: 844)
        )
        XCTAssertEqual(sourceRect.midX, 195, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.midY, 422, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.width, WeftActionSheetMetrics.minimumAnchorSide, accuracy: 0.0001)
        XCTAssertEqual(sourceRect.height, WeftActionSheetMetrics.minimumAnchorSide, accuracy: 0.0001)
    }
}
