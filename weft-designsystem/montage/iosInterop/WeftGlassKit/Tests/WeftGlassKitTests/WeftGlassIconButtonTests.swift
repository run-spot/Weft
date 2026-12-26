#if canImport(UIKit) && os(iOS)
import UIKit
import XCTest
import WeftGlassKit

final class WeftGlassIconButtonTests: XCTestCase {
    @MainActor
    func testIconActionAndAccessibility() throws {
        var taps = 0
        let button = WeftGlassButtonView { taps += 1 }
        guard #available(iOS 26.0, *) else {
            XCTAssertFalse(button.hasGlass)
            return
        }
        XCTAssertTrue(button.hasGlass)
        let icon = UIGraphicsImageRenderer(size: CGSize(width: 72, height: 72)).image { context in
            context.fill(CGRect(x: 0, y: 0, width: 72, height: 72))
        }
        button.update(icon: icon, label: "History", enabled: true, color: .label)
        XCTAssertEqual(try XCTUnwrap(button.configuration?.image).size.width, 20, accuracy: 0.01)
        XCTAssertEqual(button.accessibilityLabel, "History")
        button.sendActions(for: .primaryActionTriggered)
        XCTAssertEqual(taps, 1)
        button.update(icon: icon, label: "Unavailable", enabled: false, color: .secondaryLabel)
        XCTAssertFalse(button.isEnabled)
        XCTAssertEqual(button.accessibilityLabel, "Unavailable")
    }
}
#endif
