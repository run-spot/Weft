import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// The bottom bar's geometry, kept free of UIKit so the package's tests can run on a macOS host
/// where UIKit does not exist.
///
/// The Swift bar and its Kotlin adapter agree on these numbers through the framework's measured
/// height rather than through duplicated constants: the Compose side sizes the view, and the bar
/// puts its icon and label strip in the height that is left above the bottom safe-area inset.
public enum WeftGlassBarMetrics {
    /// Side of the icon square, in points, matching the Compose bar's 24 dp icon.
    public static let iconPointSize: CGFloat = 24

    /// Gap between the icon and its label, in points.
    public static let iconLabelSpacing: CGFloat = 2

    /// Side inset the label keeps from its item's edges, in points.
    public static let labelHorizontalInset: CGFloat = 4

    /// Height of the icon and label strip: the bar's height without the bottom safe-area inset.
    public static func contentHeight(totalHeight: CGFloat, bottomInset: CGFloat) -> CGFloat {
        max(0, totalHeight - max(0, bottomInset))
    }

    /// Width of one equal-width destination column.
    public static func itemWidth(totalWidth: CGFloat, itemCount: Int) -> CGFloat {
        guard itemCount > 0 else { return 0 }
        return max(0, totalWidth) / CGFloat(itemCount)
    }

    /// Top edge of the icon, which centres the icon and its label together in the strip.
    public static func iconTop(
        contentHeight: CGFloat,
        iconSize: CGFloat = WeftGlassBarMetrics.iconPointSize,
        spacing: CGFloat = WeftGlassBarMetrics.iconLabelSpacing,
        labelHeight: CGFloat
    ) -> CGFloat {
        let stack = iconSize + spacing + labelHeight
        return max(0, (contentHeight - stack) / 2)
    }
}

#if canImport(UIKit) && os(iOS)

/// One destination of the glass bar.
///
/// The bar is drawn by UIKit because the glass material has to sit above the Compose canvas to
/// refract the screen behind it, so the item's icon and label are drawn here rather than in
/// Compose. Everything in this class stays private to the package; Kotlin sees only
/// ``WeftGlassBar``.
private final class WeftGlassBarItemView: UIControl {
    let iconView = UIImageView()
    let label = UILabel()

    /// Invoked on a tap or an assistive-technology activation.
    var onActivate: (() -> Void)?

    override init(frame: CGRect) {
        super.init(frame: frame)
        iconView.contentMode = .scaleAspectFit
        iconView.isUserInteractionEnabled = false
        iconView.isAccessibilityElement = false
        label.textAlignment = .center
        label.numberOfLines = 1
        label.lineBreakMode = .byTruncatingTail
        label.isAccessibilityElement = false
        addSubview(iconView)
        addSubview(label)
        addTarget(self, action: #selector(activate), for: .touchUpInside)
        isAccessibilityElement = true
        accessibilityTraits = .button
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassBarItemView is created in code only.")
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
        let iconSize = WeftGlassBarMetrics.iconPointSize
        let spacing = WeftGlassBarMetrics.iconLabelSpacing
        let labelHeight = ceil(label.font.lineHeight)
        let top = WeftGlassBarMetrics.iconTop(
            contentHeight: bounds.height,
            iconSize: iconSize,
            spacing: spacing,
            labelHeight: labelHeight
        )
        iconView.frame = CGRect(
            x: (bounds.width - iconSize) / 2,
            y: top,
            width: iconSize,
            height: iconSize
        )
        let inset = WeftGlassBarMetrics.labelHorizontalInset
        label.frame = CGRect(
            x: inset,
            y: top + iconSize + spacing,
            width: max(0, bounds.width - inset * 2),
            height: labelHeight
        )
    }
}

/// The native bottom bar: an iOS 26 glass material with one equal-width destination per item.
///
/// `hasGlass` is false on iOS 16 to 25. The Kotlin adapter reads it before composing the view and
/// draws its Compose bar instead, so a device without the material never sees an empty bar. This
/// class is the Objective-C-visible surface the `iosMain` adapter imports; it is the only place in
/// Weft that names `UIGlassEffect`, which is why the class lives in Swift rather than in Kotlin: a
/// Kotlin reference to that class is strongly linked and crashes the app at launch on iOS 16 to 25
/// even when the glass path never runs.
@objc(WeftGlassBar)
public final class WeftGlassBar: UIView {
    private let onSelect: (Int32) -> Void
    private let glassView: UIVisualEffectView?
    private var itemViews: [WeftGlassBarItemView] = []
    private var labels: [String] = []
    private var icons: [UIImage] = []
    private var itemEnabled: [Bool] = []
    private var selectedIndex: Int32 = 0
    private var unselectedColor: UIColor = .secondaryLabel
    private var selectedColor: UIColor = .label
    private var disabledColor: UIColor = .tertiaryLabel
    private var labelFont: UIFont = .systemFont(ofSize: 12)
    private var bottomInset: CGFloat = 0

    /// Whether this bar draws the iOS 26 glass material. False on every earlier system.
    @objc public let hasGlass: Bool

    @objc(initWithOnSelect:)
    public init(onSelect: @escaping (Int32) -> Void) {
        self.onSelect = onSelect
        if #available(iOS 26.0, *) {
            let effect = UIGlassEffect(style: .regular)
            effect.isInteractive = true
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
        if let glassView {
            glassView.isUserInteractionEnabled = false
            glassView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            addSubview(glassView)
        } else {
            // Never shown: the adapter draws its Compose bar when `hasGlass` is false. The fill
            // keeps the view visible to a layout test or a preview instead of leaving it blank.
            backgroundColor = UIColor.secondarySystemBackground.withAlphaComponent(0.92)
        }
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassBar is created in code only.")
    }

    /// Removes every destination, before a fresh list is appended.
    @objc(resetItems)
    public func resetItems() {
        labels.removeAll()
        icons.removeAll()
        itemEnabled.removeAll()
        itemViews.forEach { $0.removeFromSuperview() }
        itemViews.removeAll()
        setNeedsLayout()
    }

    /// Appends one destination. Icons arrive as template images, so the bar owns their tint.
    @objc(appendItemWithLabel:icon:isEnabled:)
    public func appendItem(label: String, icon: UIImage, isEnabled: Bool) {
        let index = Int32(itemViews.count)
        let item = WeftGlassBarItemView(frame: .zero)
        item.onActivate = { [weak self] in self?.select(index) }
        item.label.text = label
        item.accessibilityLabel = label
        labels.append(label)
        icons.append(icon)
        itemEnabled.append(isEnabled)
        itemViews.append(item)
        addSubview(item)
        applySelection(item: item, at: Int(index))
        setNeedsLayout()
    }

    /// Applies the selected destination, the token colours, the label size, and the safe-area inset.
    @objc(updateSelectionWithIndex:tintColor:selectedTintColor:disabledTintColor:fontSize:bottomInset:)
    public func updateSelection(
        index: Int32,
        tintColor: UIColor,
        selectedTintColor: UIColor,
        disabledTintColor: UIColor,
        fontSize: Double,
        bottomInset: Double
    ) {
        selectedIndex = index
        unselectedColor = tintColor
        selectedColor = selectedTintColor
        disabledColor = disabledTintColor
        labelFont = UIFont.systemFont(ofSize: CGFloat(max(1, fontSize)), weight: .regular)
        self.bottomInset = CGFloat(max(0, bottomInset))
        for (position, item) in itemViews.enumerated() {
            applySelection(item: item, at: position)
        }
        setNeedsLayout()
    }

    private func applySelection(item: WeftGlassBarItemView, at position: Int) {
        guard labels.indices.contains(position),
              icons.indices.contains(position),
              itemEnabled.indices.contains(position)
        else { return }
        let selected = Int32(position) == selectedIndex
        let enabled = itemEnabled[position]
        let color = !enabled ? disabledColor : (selected ? selectedColor : unselectedColor)
        item.label.text = labels[position]
        item.label.font = labelFont
        item.label.textColor = color
        item.iconView.image = icons[position].withRenderingMode(.alwaysTemplate)
        item.iconView.tintColor = color
        item.isUserInteractionEnabled = enabled
        var traits: UIAccessibilityTraits = .button
        if selected { traits.insert(.selected) }
        if !enabled { traits.insert(.notEnabled) }
        item.accessibilityTraits = traits
    }

    private func select(_ index: Int32) {
        let position = Int(index)
        guard itemViews.indices.contains(position), itemEnabled[position] else { return }
        onSelect(index)
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        glassView?.frame = bounds
        let contentHeight = WeftGlassBarMetrics.contentHeight(
            totalHeight: bounds.height,
            bottomInset: bottomInset
        )
        let width = WeftGlassBarMetrics.itemWidth(
            totalWidth: bounds.width,
            itemCount: itemViews.count
        )
        for (position, item) in itemViews.enumerated() {
            item.frame = CGRect(
                x: CGFloat(position) * width,
                y: 0,
                width: width,
                height: contentHeight
            )
        }
    }

}

#endif
