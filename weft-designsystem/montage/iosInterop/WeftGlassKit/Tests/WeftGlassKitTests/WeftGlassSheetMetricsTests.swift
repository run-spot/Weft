import XCTest
@testable import WeftGlassKit

/// A sheet's detent and the keyboard's overlap decide how tall the sheet is and how much of it a
/// field can use, so these tests pin the arithmetic the presenter hands to UIKit.
final class WeftGlassSheetMetricsTests: XCTestCase {
    func testHeightFractionKeepsAFractionInsideTheRange() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.clampedHeightFraction(0.5),
            0.5,
            accuracy: 0.0001
        )
    }

    func testHeightFractionRaisesAFractionBelowTheMinimum() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.clampedHeightFraction(0.05),
            WeftGlassSheetMetrics.minimumHeightFraction,
            accuracy: 0.0001
        )
        XCTAssertEqual(
            WeftGlassSheetMetrics.clampedHeightFraction(0),
            WeftGlassSheetMetrics.minimumHeightFraction,
            accuracy: 0.0001
        )
    }

    func testHeightFractionLowersAFractionAboveTheMaximum() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.clampedHeightFraction(1.2),
            WeftGlassSheetMetrics.maximumHeightFraction,
            accuracy: 0.0001
        )
    }

    func testHeightFractionFallsBackToTheMinimumWithoutANumber() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.clampedHeightFraction(.nan),
            WeftGlassSheetMetrics.minimumHeightFraction,
            accuracy: 0.0001
        )
    }

    func testSheetHeightIsTheContentWithinTheDetentRange() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.sheetHeight(
                contentHeight: 300,
                containerHeight: 800,
                maximumDetentValue: 780
            ),
            300,
            accuracy: 0.0001
        )
        XCTAssertEqual(
            WeftGlassSheetMetrics.sheetHeight(
                contentHeight: 100,
                containerHeight: 800,
                maximumDetentValue: 780
            ),
            200,
            accuracy: 0.0001
        )
    }

    func testSheetHeightKeepsTheMinimumForContentThatMeasuredNothing() {
        // The presenter only asks for this size after the scene reported a height, so a zero here
        // means an empty sheet: it stays at the minimum rather than collapsing.
        XCTAssertEqual(
            WeftGlassSheetMetrics.sheetHeight(
                contentHeight: 0,
                containerHeight: 800,
                maximumDetentValue: 780
            ),
            200,
            accuracy: 0.0001
        )
    }

    func testSheetHeightNeverExceedsTheSystemsMaximumDetent() {
        let height = WeftGlassSheetMetrics.sheetHeight(
            contentHeight: 2000,
            containerHeight: 800,
            maximumDetentValue: 600
        )
        // 600 * 0.95 is the highest this content may reach.
        XCTAssertEqual(height, 570, accuracy: 0.0001)
    }

    func testKeyboardOverlapCountsOnlyTheCoveredPartOfTheSheet() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.keyboardOverlap(keyboardTop: 500, sheetTop: 300, sheetBottom: 800),
            300,
            accuracy: 0.0001
        )
    }

    func testKeyboardOverlapStopsAtTheSheetsHeight() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.keyboardOverlap(keyboardTop: 100, sheetTop: 300, sheetBottom: 800),
            500,
            accuracy: 0.0001
        )
    }

    func testKeyboardBelowTheSheetCoversNothing() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.keyboardOverlap(keyboardTop: 900, sheetTop: 300, sheetBottom: 800),
            0,
            accuracy: 0.0001
        )
        XCTAssertEqual(
            WeftGlassSheetMetrics.keyboardOverlap(keyboardTop: 500, sheetTop: 800, sheetBottom: 800),
            0,
            accuracy: 0.0001
        )
    }

    func testVisibleContentHeightKeepsWhatTheKeyboardLeaves() {
        XCTAssertEqual(
            WeftGlassSheetMetrics.visibleContentHeight(sheetHeight: 500, overlap: 300),
            200,
            accuracy: 0.0001
        )
        XCTAssertEqual(
            WeftGlassSheetMetrics.visibleContentHeight(sheetHeight: 500, overlap: 700),
            0,
            accuracy: 0.0001
        )
    }
}
