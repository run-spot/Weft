import CoreGraphics
import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// The top bar's geometry, kept free of UIKit so the package's tests can run on a macOS host.
///
/// The bar spans the window's top edge: its height is the status-bar inset plus the 56 pt strip the
/// Compose bar draws, and the label and controls are positioned inside the strip. Compose hands
/// over the inset it measured, so both the Compose fallback bar and this one leave the screen the
/// same amount of content.
public enum WeftGlassTopBarMetrics {
    /// Height of the control strip, matching the Compose bar's 56 dp.
    public static let barHeight: CGFloat = 56

    /// Visual inset of the leading and trailing content from the window's edges, in points.
    public static let horizontalInset: CGFloat = 16

    /// Side of the icon square, matching the Compose bar's 24 dp icon.
    public static let iconPointSize: CGFloat = 24

    /// Gap between the leading icon and the title, in points.
    public static let itemSpacing: CGFloat = 12

    /// Side of a control's hit target: the 44 pt minimum an assistive technology and a fingertip
    /// expect, centred on a 24 pt icon.
    public static let controlPointSize: CGFloat = 44

    /// Gap between two trailing controls, in points.
    public static let actionSpacing: CGFloat = 8

    /// Height of the whole bar: the status-bar inset it carries plus the strip.
    public static func totalHeight(topInset: CGFloat) -> CGFloat {
        max(0, topInset) + barHeight
    }

    /// Height of the strip below the status-bar inset.
    public static func contentHeight(totalHeight: CGFloat, topInset: CGFloat) -> CGFloat {
        max(0, totalHeight - max(0, topInset))
    }

    /// Left edge of a control whose 24 pt icon keeps `horizontalInset` from the window edge.
    public static func controlOriginX(horizontalInset: CGFloat = WeftGlassTopBarMetrics.horizontalInset) -> CGFloat {
        horizontalInset - (controlPointSize - iconPointSize) / 2
    }

    /// The leading control, centred in the strip.
    public static func leadingFrame(
        topInset: CGFloat,
        contentHeight: CGFloat,
        horizontalInset: CGFloat = WeftGlassTopBarMetrics.horizontalInset
    ) -> CGRect {
        CGRect(
            x: controlOriginX(horizontalInset: horizontalInset),
            y: max(0, topInset) + max(0, (contentHeight - controlPointSize) / 2),
            width: controlPointSize,
            height: controlPointSize
        )
    }

    /// Left edge of the title: past the leading icon's visual edge and its gap.
    public static func titleOriginX(
        hasLeading: Bool,
        horizontalInset: CGFloat = WeftGlassTopBarMetrics.horizontalInset
    ) -> CGFloat {
        hasLeading ? horizontalInset + iconPointSize + itemSpacing : horizontalInset
    }

    /// Trailing controls, laid out from the right edge; index 0 is the rightmost, the way a reading
    /// order lists a bar's actions from the trailing end.
    public static func actionFrames(
        count: Int,
        totalWidth: CGFloat,
        topInset: CGFloat,
        contentHeight: CGFloat,
        horizontalInset: CGFloat = WeftGlassTopBarMetrics.horizontalInset
    ) -> [CGRect] {
        guard count > 0 else { return [] }
        let rightEdge = max(0, totalWidth) - controlOriginX(horizontalInset: horizontalInset)
        let y = max(0, topInset) + max(0, (contentHeight - controlPointSize) / 2)
        return (0..<count).map { index in
            let controlRight = rightEdge - CGFloat(index) * (controlPointSize + actionSpacing)
            return CGRect(
                x: controlRight - controlPointSize,
                y: y,
                width: controlPointSize,
                height: controlPointSize
            )
        }
    }

    /// Width left for the title between the leading control and the trailing controls.
    public static func titleWidth(
        totalWidth: CGFloat,
        hasLeading: Bool,
        actionCount: Int,
        horizontalInset: CGFloat = WeftGlassTopBarMetrics.horizontalInset
    ) -> CGFloat {
        let start = titleOriginX(hasLeading: hasLeading, horizontalInset: horizontalInset)
        let end: CGFloat
        if actionCount == 0 {
            end = max(0, totalWidth) - horizontalInset
        } else {
            let rightEdge = max(0, totalWidth) - controlOriginX(horizontalInset: horizontalInset)
            let leftmostActionX = rightEdge -
                CGFloat(actionCount - 1) * (controlPointSize + actionSpacing) - controlPointSize
            end = leftmostActionX - itemSpacing
        }
        return max(0, end - start)
    }

    /// Top of a title drawn at [titleHeight], centred in the strip.
    public static func titleOriginY(topInset: CGFloat, contentHeight: CGFloat, titleHeight: CGFloat) -> CGFloat {
        max(0, topInset) + max(0, (contentHeight - max(0, titleHeight)) / 2)
    }
}

#if canImport(UIKit) && os(iOS)

/// One leading or trailing control: a tinted template icon in a 44 pt hit target.
///
/// The icon is drawn by UIKit because the bar sits above the Compose canvas as a glass material:
/// the contract hands the bar data (an icon, a label, an enabled flag, a callback) rather than a
/// composable slot, so everything inside the material can be drawn here.
private final class WeftGlassTopBarControl: UIControl {
    let iconView = UIImageView()

    /// Invoked on a tap or an assistive-technology activation.
    var onActivate: (() -> Void)?

    override init(frame: CGRect) {
        super.init(frame: frame)
        iconView.contentMode = .scaleAspectFit
        iconView.isUserInteractionEnabled = false
        iconView.isAccessibilityElement = false
        addSubview(iconView)
        addTarget(self, action: #selector(activate), for: .touchUpInside)
        isAccessibilityElement = true
        accessibilityTraits = .button
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassTopBarControl is created in code only.")
    }

    @objc private func activate() {
        onActivate?()
    }

    override var isHighlighted: Bool {
        didSet {
            alpha = isHighlighted ? 0.55 : 1.0
        }
    }

    override func accessibilityActivate() -> Bool {
        onActivate?()
        return true
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let side = WeftGlassTopBarMetrics.iconPointSize
        iconView.frame = CGRect(
            x: (bounds.width - side) / 2,
            y: (bounds.height - side) / 2,
            width: side,
            height: side
        )
    }
}

/// The native top bar: an iOS 26 glass material over the screen, with a title, an optional leading
/// control, and trailing controls.
///
/// `hasGlass` is false on iOS 16 to 25; the Kotlin adapter reads it before composing the view and
/// keeps the Compose bar, so a device without the material never sees an empty bar. This class is
/// the Objective-C-visible surface the `iosMain` adapter imports and the only place in Weft that
/// names `UIGlassEffect`.
///
/// The bar is deliberately non-interactive as a material (`isInteractive = false`): it is not a
/// target, and a control drawn inside the bar uses a plain hit target rather than a second glass
/// material, which HIG forbids inside a toolbar's shared background.
@objc(WeftGlassTopBarView)
public final class WeftGlassTopBarView: UIView {
    private let onLeading: () -> Void
    private let onAction: (Int32) -> Void
    private let glassView: UIVisualEffectView?
    private let leadingControl = WeftGlassTopBarControl(frame: .zero)
    private let titleLabel = UILabel(frame: .zero)
    private var actionControls: [WeftGlassTopBarControl] = []
    private var actionLabels: [String] = []
    private var actionIcons: [UIImage] = []
    private var actionEnabled: [Bool] = []
    private var topInset: CGFloat = 0
    private var titleFont: UIFont = .systemFont(ofSize: 20, weight: .bold)
    private var titleColor: UIColor = .label
    private var iconTint: UIColor = .label
    private var disabledTint: UIColor = .tertiaryLabel

    /// Whether this bar draws the iOS 26 glass material. False on every earlier system.
    @objc public let hasGlass: Bool

    @objc(initWithOnLeading:onAction:)
    public init(onLeading: @escaping () -> Void, onAction: @escaping (Int32) -> Void) {
        self.onLeading = onLeading
        self.onAction = onAction
        if #available(iOS 26.0, *) {
            let effect = UIGlassEffect(style: .regular)
            // A bar is a surface, not a control: an interactive material would react to every tap
            // that lands on empty bar space.
            effect.isInteractive = false
            self.glassView = UIVisualEffectView(effect: effect)
            self.hasGlass = true
        } else {
            self.glassView = nil
            self.hasGlass = false
        }
        super.init(frame: .zero)
        backgroundColor = .clear
        isOpaque = false
        clipsToBounds = false

        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        titleLabel.isAccessibilityElement = true
        titleLabel.accessibilityTraits = .header

        leadingControl.onActivate = { [weak self] in self?.onLeading() }

        if let glassView {
            glassView.isUserInteractionEnabled = true
            glassView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            addSubview(glassView)
            let host = glassView.contentView
            host.addSubview(titleLabel)
            host.addSubview(leadingControl)
        } else {
            // Never shown: the adapter keeps its Compose bar when `hasGlass` is false. The fill
            // keeps the view visible to a layout test or a preview instead of leaving it blank.
            backgroundColor = UIColor.secondarySystemBackground.withAlphaComponent(0.92)
            addSubview(titleLabel)
            addSubview(leadingControl)
        }
        isAccessibilityElement = false
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassTopBarView is created in code only.")
    }

    /// Sets the title, its type size, the status-bar inset the bar carries, and the title colour.
    @objc(updateTextWithTitle:fontSize:topInset:titleColor:)
    public func updateText(title: String, fontSize: Double, topInset: Double, titleColor: UIColor) {
        titleLabel.text = title
        titleLabel.accessibilityLabel = title
        let size = CGFloat(max(1, fontSize))
        titleFont = UIFont.systemFont(ofSize: size, weight: .bold)
        titleLabel.font = titleFont
        self.titleColor = titleColor
        titleLabel.textColor = titleColor
        self.topInset = CGFloat(max(0, topInset))
        setNeedsLayout()
    }

    /// Sets the leading control, or hides it when `icon` is nil.
    @objc(updateLeadingWithIcon:label:isEnabled:tintColor:disabledTintColor:)
    public func updateLeading(
        icon: UIImage?,
        label: String?,
        isEnabled: Bool,
        tintColor: UIColor,
        disabledTintColor: UIColor
    ) {
        iconTint = tintColor
        disabledTint = disabledTintColor
        leadingControl.isHidden = icon == nil
        leadingControl.iconView.image = icon?.withRenderingMode(.alwaysTemplate)
        leadingControl.iconView.tintColor = isEnabled ? tintColor : disabledTintColor
        leadingControl.accessibilityLabel = label
        leadingControl.isUserInteractionEnabled = isEnabled
        var traits: UIAccessibilityTraits = .button
        if !isEnabled { traits.insert(.notEnabled) }
        leadingControl.accessibilityTraits = traits
        setNeedsLayout()
    }

    /// Removes every trailing control, before a fresh list is appended.
    @objc(resetActions)
    public func resetActions() {
        actionLabels.removeAll()
        actionIcons.removeAll()
        actionEnabled.removeAll()
        actionControls.forEach { $0.removeFromSuperview() }
        actionControls.removeAll()
        setNeedsLayout()
    }

    /// Appends one trailing control. Icons arrive as template images, so the bar owns their tint.
    @objc(appendActionWithIcon:label:isEnabled:)
    public func appendAction(icon: UIImage, label: String, isEnabled: Bool) {
        let index = Int32(actionControls.count)
        let control = WeftGlassTopBarControl(frame: .zero)
        control.onActivate = { [weak self] in self?.activate(index) }
        control.iconView.image = icon.withRenderingMode(.alwaysTemplate)
        control.accessibilityLabel = label
        control.isUserInteractionEnabled = isEnabled
        var traits: UIAccessibilityTraits = .button
        if !isEnabled { traits.insert(.notEnabled) }
        control.accessibilityTraits = traits
        actionLabels.append(label)
        actionIcons.append(icon)
        actionEnabled.append(isEnabled)
        actionControls.append(control)
        hostView.addSubview(control)
        control.iconView.tintColor = isEnabled ? iconTint : disabledTint
        setNeedsLayout()
    }

    private var hostView: UIView {
        glassView?.contentView ?? self
    }

    private func activate(_ index: Int32) {
        let position = Int(index)
        guard actionEnabled.indices.contains(position), actionEnabled[position] else { return }
        onAction(index)
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        glassView?.frame = bounds
        let strip = WeftGlassTopBarMetrics.contentHeight(totalHeight: bounds.height, topInset: topInset)
        let hasLeading = !leadingControl.isHidden
        leadingControl.frame = WeftGlassTopBarMetrics.leadingFrame(
            topInset: topInset,
            contentHeight: strip
        )
        let frames = WeftGlassTopBarMetrics.actionFrames(
            count: actionControls.count,
            totalWidth: bounds.width,
            topInset: topInset,
            contentHeight: strip
        )
        for (position, control) in actionControls.enumerated() where frames.indices.contains(position) {
            control.frame = frames[position]
        }
        let titleWidth = WeftGlassTopBarMetrics.titleWidth(
            totalWidth: bounds.width,
            hasLeading: hasLeading,
            actionCount: actionControls.count
        )
        let titleHeight = ceil(titleFont.lineHeight)
        titleLabel.frame = CGRect(
            x: WeftGlassTopBarMetrics.titleOriginX(hasLeading: hasLeading),
            y: WeftGlassTopBarMetrics.titleOriginY(
                topInset: topInset,
                contentHeight: strip,
                titleHeight: titleHeight
            ),
            width: titleWidth,
            height: titleHeight
        )
    }
}

#endif
