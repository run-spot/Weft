import Foundation
import RiveRuntime

/// Maps the presentation Kotlin sends as strings onto the runtime's layout types.
///
/// The strings come from `WeftRiveFit` and `WeftRiveAlignment` in `commonMain`, which are the same
/// eight fit modes and nine alignments the runtime declares. Keeping the mapping in a UIKit-free
/// file lets the package's tests run on a macOS host, where the binary `RiveRuntime` target also
/// resolves, while the view itself stays behind `#if canImport(UIKit)`.
///
/// An unknown name degrades to the mode a caller most likely meant instead of crashing: a typo in a
/// Kotlin enum case must not take a screen down on a launch build.
public enum WeftRiveLayout {
    /// The runtime's fit for a [WeftRiveFit] name and a [WeftRiveAlignment] name.
    ///
    /// - Parameters:
    ///   - fit: `"contain"`, `"cover"`, `"fill"`, `"fitWidth"`, `"fitHeight"`, `"none"`, or
    ///     `"scaleDown"`, in any case.
    ///   - alignment: `"center"`, `"topLeft"`, `"topCenter"`, `"topRight"`, `"centerLeft"`,
    ///     `"centerRight"`, `"bottomLeft"`, `"bottomCenter"`, or `"bottomRight"`, in any case.
    public static func fit(named fit: String, alignment: String) -> RiveRuntime.Fit {
        let place = align(named: alignment)
        switch fit.lowercased() {
        case "cover": return .cover(alignment: place)
        case "fill": return .fill(alignment: place)
        case "fitwidth": return .fitWidth(alignment: place)
        case "fitheight": return .fitHeight(alignment: place)
        case "none": return .none(alignment: place)
        case "scaledown": return .scaleDown(alignment: place)
        default: return .contain(alignment: place)
        }
    }

    /// The runtime's alignment for a [WeftRiveAlignment] name, centred when the name is unknown.
    public static func align(named alignment: String) -> RiveRuntime.Alignment {
        switch alignment.lowercased() {
        case "topleft": return .topLeft
        case "topcenter": return .topCenter
        case "topright": return .topRight
        case "centerleft": return .centerLeft
        case "centerright": return .centerRight
        case "bottomleft": return .bottomLeft
        case "bottomcenter": return .bottomCenter
        case "bottomright": return .bottomRight
        default: return .center
        }
    }
}
