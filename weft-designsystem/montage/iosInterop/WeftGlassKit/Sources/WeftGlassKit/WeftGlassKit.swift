import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// The bottom bar's geometry, kept free of UIKit so the package's tests can run on a macOS host
/// where UIKit does not exist.
///
/// Two heights belong to this bar, and they differ on purpose. The Compose bar is a 56 pt strip
/// with the gesture-bar inset below it, reaching both window edges. The iOS 26 glass bar is the
/// system's floating capsule: a 62 pt pill lifted 21 pt off the window's bottom edge, narrower than
/// the window and centred, overlapping the home-indicator inset instead of sitting above it —
/// Apple's own tab bar measures 62 pt tall and 21 pt above the bottom edge. Kotlin reserves exactly
/// the height `WeftGlassBar.heightWithBottomInset:` reports, so the capsule, its gap, and the
/// reserved box stay one calculation instead of two duplicated constants.
///
/// The capsule numbers come from third-party measurements of the iOS 26 tab bar on an iPhone in
/// portrait (274 pt wide with three destinations, 4 pt inset around a 54 pt item), not from an
/// Apple-published metric. A device pass that finds different numbers changes them here and the
/// layout, the reported height, and the tests follow; nothing else in Weft holds a copy.
public enum WeftGlassBarMetrics {
    /// Side of the icon square, in points, matching the Compose bar's 24 dp icon.
    public static let iconPointSize: CGFloat = 24

    /// Gap between the icon and its label, in points.
    public static let iconLabelSpacing: CGFloat = 2

    /// Side inset the label keeps from its item's edges, in points.
    public static let labelHorizontalInset: CGFloat = 4

    /// Height of the floating capsule the destinations sit on, in points.
    public static let capsuleHeight: CGFloat = 62

    /// Corner radius of the capsule: half its height, so every width is a true capsule.
    public static var capsuleCornerRadius: CGFloat { capsuleHeight / 2 }

    /// Narrowest gap the capsule keeps from the window's side edges, in points.
    public static let capsuleSideInset: CGFloat = 21

    /// Gap between the capsule's bottom edge and the window's bottom edge, in points.
    public static let capsuleBottomMargin: CGFloat = 21

    /// How far the capsule's bottom edge sits inside the bottom safe-area inset, in points: the
    /// measured bar overlaps the 34 pt home-indicator inset by 13 pt. A system that reports a
    /// deeper inset grows the bar's footprint instead of letting the capsule cover the indicator.
    public static let capsuleSafeAreaOverlap: CGFloat = 13

    /// Inset between the capsule's edge and a destination's hit target, in points.
    public static let itemInset: CGFloat = 4

    /// Width one destination asks for, in points: the measured three-destination bar is 274 pt
    /// wide, which is this times three to within a point.
    public static let preferredItemWidth: CGFloat = 91

    /// Height of a destination's hit target: the capsule less its inset at the top and the bottom
    /// (54 pt), which stays above the 44 pt a fingertip and an assistive technology expect.
    public static var itemHeight: CGFloat { max(0, capsuleHeight - itemInset * 2) }

    /// Gap between the capsule and the window's bottom edge for [bottomInset].
    public static func bottomMargin(bottomInset: CGFloat) -> CGFloat {
        max(capsuleBottomMargin, max(0, bottomInset) - capsuleSafeAreaOverlap)
    }

    /// Height Compose reserves for the bar: the capsule plus its gap to the window's bottom edge.
    public static func totalHeight(bottomInset: CGFloat) -> CGFloat {
        capsuleHeight + bottomMargin(bottomInset: bottomInset)
    }

    /// Width of the capsule: as wide as its destinations ask for, narrowed to the window less
    /// [capsuleSideInset] at each edge.
    public static func capsuleWidth(availableWidth: CGFloat, itemCount: Int) -> CGFloat {
        guard itemCount > 0 else { return 0 }
        let available = max(0, availableWidth - capsuleSideInset * 2)
        return max(0, min(available, CGFloat(itemCount) * preferredItemWidth))
    }

    /// The capsule, centred and resting [capsuleBottomMargin] above the box's bottom edge.
    public static func capsuleFrame(
        totalWidth: CGFloat,
        totalHeight: CGFloat,
        bottomInset: CGFloat,
        itemCount: Int
    ) -> CGRect {
        let width = capsuleWidth(availableWidth: totalWidth, itemCount: itemCount)
        return CGRect(
            x: max(0, (max(0, totalWidth) - width) / 2),
            y: max(0, totalHeight - bottomMargin(bottomInset: bottomInset) - capsuleHeight),
            width: width,
            height: capsuleHeight
        )
    }

    /// One equal-width destination inside the capsule, each keeping [itemInset] from its edges.
    public static func itemFrames(
        totalWidth: CGFloat,
        totalHeight: CGFloat,
        bottomInset: CGFloat,
        itemCount: Int
    ) -> [CGRect] {
        guard itemCount > 0 else { return [] }
        let inner = capsuleFrame(
            totalWidth: totalWidth,
            totalHeight: totalHeight,
            bottomInset: bottomInset,
            itemCount: itemCount
        ).insetBy(dx: itemInset, dy: itemInset)
        let width = max(0, inner.width) / CGFloat(itemCount)
        return (0..<itemCount).map { position in
            CGRect(
                x: inner.minX + CGFloat(position) * width,
                y: inner.minY,
                width: width,
                height: max(0, inner.height)
            )
        }
    }

    /// Top edge of the icon, which centres the icon and its label together in an item.
    public static func iconTop(
        itemHeight: CGFloat,
        iconSize: CGFloat = WeftGlassBarMetrics.iconPointSize,
        spacing: CGFloat = WeftGlassBarMetrics.iconLabelSpacing,
        labelHeight: CGFloat
    ) -> CGFloat {
        let stack = iconSize + spacing + labelHeight
        return max(0, (itemHeight - stack) / 2)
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
    /// The short mark drawn on the icon's top-trailing corner: a count, a capped count, or one word.
    /// Hidden when the destination has no badge, and never an accessibility element of its own — the
    /// item carries the text as its accessibility value so the mark is not announced twice.
    let badgeLabel = UILabel()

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
        badgeLabel.textAlignment = .center
        badgeLabel.numberOfLines = 1
        badgeLabel.clipsToBounds = true
        badgeLabel.layer.cornerCurve = .continuous
        badgeLabel.layer.cornerRadius = WeftGlassBarBadgeMetrics.cornerRadius
        badgeLabel.isAccessibilityElement = false
        badgeLabel.isHidden = true
        addSubview(iconView)
        addSubview(label)
        addSubview(badgeLabel)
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
            itemHeight: bounds.height,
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
        guard !badgeLabel.isHidden else { return }
        badgeLabel.font = WeftGlassBarBadgeMetrics.font
        let badgeFrame = WeftGlassBarBadgeMetrics.frame(
            iconFrame: iconView.frame,
            textWidth: badgeLabel.intrinsicContentSize.width,
            bounds: bounds
        )
        badgeLabel.frame = badgeFrame
        badgeLabel.layer.cornerRadius = badgeFrame.height / 2
    }
}

/// The native bottom bar: an iOS 26 glass capsule floating above the content, with one equal-width
/// destination per item.
///
/// The bar fills the box Compose reserves for it, but the material inside that box is the system's
/// shape: a 62 pt capsule, centred, 21 pt off the window's bottom edge, with the destinations inset
/// 4 pt inside it. Reserving more height than the material covers is what makes the bar float —
/// the strip below the capsule is the gap the content shows through. `heightWithBottomInset:`
/// reports that reserved height so Kotlin never keeps a second copy of these numbers.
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
    /// The rounded fill a system without the material would show instead of the capsule. Never
    /// visible in an app: the Kotlin adapter draws its Compose bar when `hasGlass` is false.
    private let capsuleFill: UIView?
    private var itemViews: [WeftGlassBarItemView] = []
    private var labels: [String] = []
    private var icons: [UIImage] = []
    /// The display string of each destination's badge, `nil` where the destination has none.
    private var badges: [String?] = []
    private var itemEnabled: [Bool] = []
    private var selectedIndex: Int32 = 0
    private var unselectedColor: UIColor = .secondaryLabel
    private var selectedColor: UIColor = .label
    private var disabledColor: UIColor = .tertiaryLabel
    private var badgeContainerColor: UIColor = .systemRed
    private var badgeContentColor: UIColor = .white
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
            self.capsuleFill = nil
            self.hasGlass = true
        } else {
            self.glassView = nil
            self.capsuleFill = UIView(frame: .zero)
            self.hasGlass = false
        }
        super.init(frame: .zero)
        backgroundColor = .clear
        isOpaque = false
        clipsToBounds = false
        if let glassView {
            glassView.isUserInteractionEnabled = false
            glassView.clipsToBounds = true
            glassView.layer.cornerCurve = .continuous
            glassView.layer.cornerRadius = WeftGlassBarMetrics.capsuleCornerRadius
            addSubview(glassView)
        } else if let capsuleFill {
            // Never shown: the adapter draws its Compose bar when `hasGlass` is false. The capsule
            // keeps the view visible to a layout test or a preview instead of leaving it blank.
            capsuleFill.isUserInteractionEnabled = false
            capsuleFill.backgroundColor = UIColor.secondarySystemBackground.withAlphaComponent(0.92)
            capsuleFill.layer.cornerCurve = .continuous
            capsuleFill.layer.cornerRadius = WeftGlassBarMetrics.capsuleCornerRadius
            addSubview(capsuleFill)
        }
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassBar is created in code only.")
    }

    /// Height Compose must reserve for this bar, in points: the capsule plus the gap beneath it.
    ///
    /// The adapter reads this before it sizes the view, so the reserved box comes from the same
    /// numbers that lay the capsule out and not from a second copy of them in Kotlin.
    @objc(heightWithBottomInset:)
    public func heightWithBottomInset(_ bottomInset: CGFloat) -> CGFloat {
        WeftGlassBarMetrics.totalHeight(bottomInset: bottomInset)
    }

    /// Removes every destination, before a fresh list is appended.
    @objc(resetItems)
    public func resetItems() {
        labels.removeAll()
        icons.removeAll()
        badges.removeAll()
        itemEnabled.removeAll()
        itemViews.forEach { $0.removeFromSuperview() }
        itemViews.removeAll()
        setNeedsLayout()
    }

    /// Appends one destination. Icons arrive as template images, so the bar owns their tint.
    ///
    /// `badge` is drawn as given: the bar does not parse it, round it, or cap it, because the screen
    /// that owns the count also owns how it reads ("3", "99+", "N"); `nil` draws no mark.
    @objc(appendItemWithLabel:icon:isEnabled:badge:)
    public func appendItem(label: String, icon: UIImage, isEnabled: Bool, badge: String?) {
        let index = Int32(itemViews.count)
        let item = WeftGlassBarItemView(frame: .zero)
        item.onActivate = { [weak self] in self?.select(index) }
        item.label.text = label
        item.accessibilityLabel = label
        labels.append(label)
        icons.append(icon)
        badges.append(badge)
        itemEnabled.append(isEnabled)
        itemViews.append(item)
        addSubview(item)
        applySelection(item: item, at: Int(index))
        setNeedsLayout()
    }

    /// Applies the badge's fill and text colours, so the mark follows the leaf's error tokens
    /// instead of a UIKit colour the design system does not name.
    @objc(updateBadgeWithContainerColor:contentColor:)
    public func updateBadge(containerColor: UIColor, contentColor: UIColor) {
        badgeContainerColor = containerColor
        badgeContentColor = contentColor
        for (position, item) in itemViews.enumerated() {
            applySelection(item: item, at: position)
        }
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
              badges.indices.contains(position),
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
        let badge = badges[position]
        item.badgeLabel.text = badge
        item.badgeLabel.backgroundColor = badgeContainerColor
        item.badgeLabel.textColor = badgeContentColor
        item.badgeLabel.isHidden = badge == nil
        // The mark is spoken with the label it sits on, not instead of it: a destination with three
        // orders waiting announces as "Orders, 3" and keeps its selected and enabled traits.
        item.accessibilityValue = badge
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
        let capsule = WeftGlassBarMetrics.capsuleFrame(
            totalWidth: bounds.width,
            totalHeight: bounds.height,
            bottomInset: bottomInset,
            itemCount: itemViews.count
        )
        glassView?.frame = capsule
        capsuleFill?.frame = capsule
        let radius = WeftGlassBarMetrics.capsuleCornerRadius
        glassView?.layer.cornerRadius = radius
        capsuleFill?.layer.cornerRadius = radius
        let frames = WeftGlassBarMetrics.itemFrames(
            totalWidth: bounds.width,
            totalHeight: bounds.height,
            bottomInset: bottomInset,
            itemCount: itemViews.count
        )
        for (position, item) in itemViews.enumerated() where frames.indices.contains(position) {
            item.frame = frames[position]
        }
    }

}

#endif
