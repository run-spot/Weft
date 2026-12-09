import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// Geometry of the mark a destination's badge draws on its icon, kept free of UIKit so the package's
/// tests can run on a macOS host where UIKit does not exist.
///
/// The pill is anchored to the icon's top-trailing corner the way UIKit anchors a tab item's badge:
/// half the pill hangs past the icon's trailing edge and half above its top edge, then the whole
/// rectangle is pulled back inside the item so a bar with a narrow destination never clips the mark.
/// The numbers live here, and not in the Compose bar, because the two paths draw a different mark:
/// the Compose fallback bar uses a 16 dp floor at 11 sp and offsets it 8 dp right and 6 dp up, and
/// both are the same pill to within a point at the 1x of a UIKit layout.
public enum WeftGlassBarBadgeMetrics {
    /// Height of the pill, in points.
    public static let height: CGFloat = 16

    /// Narrowest pill, in points, so a single digit reads as a mark rather than a dot.
    public static let minWidth: CGFloat = 16

    /// Padding the text keeps on each side of the pill, in points.
    public static let horizontalPadding: CGFloat = 5

    /// Size of the badge's font, in points. Fixed, like the destination label, so a layout test and
    /// a device draw the same pill; a mark is a glance, not reading text.
    public static let fontSize: CGFloat = 11

    /// Corner radius that makes every pill a true capsule.
    public static var cornerRadius: CGFloat { height / 2 }

    /// Width of the pill for text measured at `textWidth`, in points.
    public static func width(textWidth: CGFloat) -> CGFloat {
        max(minWidth, ceil(max(0, textWidth)) + horizontalPadding * 2)
    }

    /// The pill's frame for an icon square inside an item's bounds.
    ///
    /// - Parameters:
    ///   - iconFrame: the icon square, in the item's coordinates.
    ///   - textWidth: the badge text's own width, from `intrinsicContentSize`.
    ///   - bounds: the item's bounds; the returned frame stays inside them.
    public static func frame(iconFrame: CGRect, textWidth: CGFloat, bounds: CGRect) -> CGRect {
        let width = width(textWidth: textWidth)
        let x = iconFrame.maxX - width / 2
        let y = iconFrame.minY - height / 2
        let maxX = max(bounds.minX, bounds.maxX - width)
        let maxY = max(bounds.minY, bounds.maxY - height)
        return CGRect(
            x: min(max(x, bounds.minX), maxX),
            y: min(max(y, bounds.minY), maxY),
            width: width,
            height: height
        )
    }
}

#if canImport(UIKit) && os(iOS)
extension WeftGlassBarBadgeMetrics {
    /// The semibold caption font the pill draws its text in.
    public static var font: UIFont {
        UIFont.systemFont(ofSize: fontSize, weight: .semibold)
    }
}
#endif
