import CoreGraphics
import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// A glass button's geometry, kept free of UIKit so the package's tests can run on a macOS host.
///
/// Compose reserves the box the button occupies, so these figures describe the label's padding and
/// the smallest height a floating control may have rather than a size the button asks for itself.
/// The Kotlin side carries the same padding as `MontageGlassButton*` dp values, and the minimum
/// height is Apple's 44 pt touch target.
public enum WeftGlassButtonMetrics {
    /// Shortest side of the button's touch target, in points.
    public static let minimumHeight: CGFloat = 44

    /// Horizontal padding around the label, in points: 16 pt plus one point of slack for the
    /// difference between Compose's and UIKit's text measurement.
    public static let horizontalPadding: CGFloat = 17

    /// Vertical padding around the label, in points.
    public static let verticalPadding: CGFloat = 10

    /// Label size used when the token carries none, in points.
    public static let defaultFontSize: CGFloat = 15

    /// Largest multiplier Dynamic Type may apply to the token's label size.
    public static let maximumDynamicTypeScale: CGFloat = 1.4

    /// The token's label size, or [defaultFontSize] when it is missing or unusable.
    public static func resolvedFontSize(_ fontSize: CGFloat) -> CGFloat {
        fontSize.isFinite && fontSize > 0 ? fontSize : defaultFontSize
    }

    /// The point size Dynamic Type may grow the label to.
    public static func maximumPointSize(for fontSize: CGFloat) -> CGFloat {
        resolvedFontSize(fontSize) * maximumDynamicTypeScale
    }

    /// Height of a button whose single line of text is `lineHeight` points tall.
    public static func contentHeight(lineHeight: CGFloat) -> CGFloat {
        let line = lineHeight.isFinite ? max(0, lineHeight) : 0
        return max(minimumHeight, line + verticalPadding * 2)
    }
}

#if canImport(UIKit) && os(iOS)

/// The native glass button: a `UIButton` asking UIKit for its Liquid Glass configuration.
///
/// `hasGlass` is false on iOS 16 to 25; the Kotlin adapter reads it before composing the view and
/// keeps its Compose button, so a device without the material never sees an empty control. This
/// class is the Objective-C-visible surface the `iosMain` adapter imports, and the only place in
/// Weft that names `UIButton.Configuration.glass()`.
///
/// The button does not size itself: Compose's measuring twin decides the box and this view fills it,
/// because a button that reported an intrinsic size would move the controls beside it by a frame on
/// every label change. The label is drawn by UIKit, so it also becomes the accessibility label.
@objc(WeftGlassButtonView)
public final class WeftGlassButtonView: UIButton {
    private let onTap: () -> Void

    /// Whether this button draws the iOS 26 glass configuration. False on every earlier system.
    @objc public let hasGlass: Bool

    @objc(initWithOnTap:)
    public init(onTap: @escaping () -> Void) {
        self.onTap = onTap
        if #available(iOS 26.0, *) {
            self.hasGlass = true
        } else {
            self.hasGlass = false
        }
        super.init(frame: .zero)
        addAction(UIAction { [weak self] _ in self?.onTap() }, for: .primaryActionTriggered)
        isAccessibilityElement = true
        accessibilityTraits = .button
        if #available(iOS 26.0, *) {
            var configuration = UIButton.Configuration.glass()
            configuration.titleLineBreakMode = .byTruncatingTail
            self.configuration = configuration
        }
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassButtonView is created in code only.")
    }

    /// A single template image fills the circular control. UIKit owns taps and VoiceOver.
    @objc(updateIcon:label:enabled:color:)
    public func update(icon: UIImage, label: String, enabled: Bool, color: UIColor) {
        guard #available(iOS 26.0, *) else { return }
        var config = UIButton.Configuration.glass()
        config.cornerStyle = .capsule
        config.contentInsets = .zero
        // Compose supplies a 72 pixel raster. Preserve the pixels at a 20 point display size.
        let image = icon.cgImage.map {
            UIImage(cgImage: $0, scale: CGFloat(max($0.width, $0.height)) / 20, orientation: icon.imageOrientation)
        } ?? icon
        config.image = image.withRenderingMode(.alwaysTemplate)
        config.baseForegroundColor = color
        configuration = config
        isEnabled = enabled
        accessibilityLabel = label
        accessibilityTraits = enabled ? .button : [.button, .notEnabled]
    }

    /// Sets the label, its type size, the enabled state, and the label colours.
    ///
    /// The label keeps the token's size and grows with Dynamic Type up to
    /// `WeftGlassButtonMetrics.maximumPointSize(for:)`: a floating control over a map is read at a
    /// glance, so it follows the reader's text size without swallowing the content behind it.
    @objc(updateText:fontSize:enabled:titleColor:disabledColor:)
    public func update(
        text: String,
        fontSize: Double,
        enabled: Bool,
        titleColor: UIColor,
        disabledColor: UIColor
    ) {
        guard #available(iOS 26.0, *) else { return }
        let size = WeftGlassButtonMetrics.resolvedFontSize(CGFloat(fontSize))
        let font = UIFontMetrics(forTextStyle: .body).scaledFont(
            for: .systemFont(ofSize: size, weight: .medium),
            maximumPointSize: WeftGlassButtonMetrics.maximumPointSize(for: size)
        )
        var attributedTitle = AttributedString(text)
        attributedTitle.font = font
        var configuration = UIButton.Configuration.glass()
        configuration.attributedTitle = attributedTitle
        configuration.titleLineBreakMode = .byTruncatingTail
        configuration.baseForegroundColor = enabled ? titleColor : disabledColor
        self.configuration = configuration
        isEnabled = enabled
        accessibilityLabel = text
        var traits: UIAccessibilityTraits = .button
        if !enabled { traits.insert(.notEnabled) }
        accessibilityTraits = traits
    }
}

#endif
