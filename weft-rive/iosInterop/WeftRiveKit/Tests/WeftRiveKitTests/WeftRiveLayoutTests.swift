import XCTest
import RiveRuntime
@testable import WeftRiveKit

/// The mapping Kotlin relies on when it sends a `WeftRiveFit` or `WeftRiveAlignment` name.
///
/// These assertions run on a macOS host, where the `RiveRuntime` binary target also resolves, so the
/// names the Kotlin enums produce are checked without a simulator.
final class WeftRiveLayoutTests: XCTestCase {
    func testKnownFitsMapToTheirRuntimeCase() {
        XCTAssertEqual(WeftRiveLayout.fit(named: "contain", alignment: "center"), .contain(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.fit(named: "cover", alignment: "center"), .cover(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.fit(named: "fill", alignment: "center"), .fill(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.fit(named: "fitWidth", alignment: "center"), .fitWidth(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.fit(named: "fitHeight", alignment: "center"), .fitHeight(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.fit(named: "none", alignment: "center"), .none(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.fit(named: "scaleDown", alignment: "center"), .scaleDown(alignment: .center))
    }

    func testAlignmentCarriesThroughToTheFit() {
        XCTAssertEqual(WeftRiveLayout.fit(named: "contain", alignment: "topLeft"), .contain(alignment: .topLeft))
        XCTAssertEqual(WeftRiveLayout.fit(named: "cover", alignment: "bottomRight"), .cover(alignment: .bottomRight))
    }

    func testUnknownNamesFallBackInsteadOfCrashing() {
        XCTAssertEqual(WeftRiveLayout.fit(named: "spiral", alignment: "nowhere"), .contain(alignment: .center))
        XCTAssertEqual(WeftRiveLayout.align(named: "nowhere"), .center)
    }
}
