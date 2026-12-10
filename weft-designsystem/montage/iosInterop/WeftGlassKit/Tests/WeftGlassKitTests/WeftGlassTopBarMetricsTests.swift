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

    func testABarWithASubtitleIsTallerByOneLine() {
        // The Compose row reserves 64 dp for a two-line bar and 56 dp for a one-line bar; these two
        // numbers are the same pair, which is the whole point of the enum.
        XCTAssertEqual(WeftGlassTopBarMetrics.barHeight(subtitle: false), 56)
        XCTAssertEqual(WeftGlassTopBarMetrics.barHeight(subtitle: true), 64)
        XCTAssertEqual(WeftGlassTopBarMetrics.totalHeight(topInset: 47, subtitle: true), 111)
        XCTAssertEqual(WeftGlassTopBarMetrics.totalHeight(topInset: 47, subtitle: false), 103)
    }

    func testATitleBlockWithASubtitleIsCentredAsOnePiece() {
        // 22 pt title + 2 pt gap + 14 pt subtitle = 38 pt in a 64 pt strip, so the title starts 13 pt
        // below the inset and the subtitle 37 pt below it.
        let origin = WeftGlassTopBarMetrics.titleBlockOriginY(
            topInset: 47,
            contentHeight: 64,
            titleHeight: 22,
            subtitleHeight: 14
        )
        XCTAssertEqual(origin, 47 + 13, accuracy: 0.0001)
        XCTAssertEqual(
            WeftGlassTopBarMetrics.titleBlockHeight(titleHeight: 22, subtitleHeight: 14),
            22 + WeftGlassTopBarMetrics.subtitleSpacing + 14,
            accuracy: 0.0001
        )
        // Centring the title alone would put it at 47 + 21 and push the subtitle into the status bar.
        XCTAssertLessThan(
            origin,
            WeftGlassTopBarMetrics.titleOriginY(topInset: 47, contentHeight: 64, titleHeight: 22)
        )
    }

    func testATitleBlockWithoutASubtitleIsTheSingleLineCase() {
        // The subtitle-less block is the shape the bar had before subtitles: the old entry point and
        // the new one have to agree on it for a 56 pt bar to lay out exactly as it did.
        for inset: CGFloat in [0, 47, 59] {
            XCTAssertEqual(
                WeftGlassTopBarMetrics.titleBlockOriginY(
                    topInset: inset,
                    contentHeight: 56,
                    titleHeight: 22,
                    subtitleHeight: 0
                ),
                WeftGlassTopBarMetrics.titleOriginY(
                    topInset: inset,
                    contentHeight: 56,
                    titleHeight: 22
                ),
                accuracy: 0.0001
            )
        }
    }
}
