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

/// Native iOS 26 Liquid Glass bottom tab bar backed directly by UIKit's `UITabBar`.
///
/// Delegating to `UITabBar` on iOS 26+ gives Weft apps Apple's authentic Liquid Glass floating
/// capsule, gliding inner selection lens, finger-drag morphing, refraction, and spring physics.
/// Item updates are staged between `resetItems` / `appendItem` and committed in `updateSelection`
/// while preserving `UITabBarItem` object identity so selection transitions animate smoothly
/// instead of snapping.
@objc(WeftGlassBar)
public final class WeftGlassBar: UIView, UITabBarDelegate {
    private let onSelect: (Int32) -> Void
    private let tabBar: UITabBar?
    private var pendingLabels: [String] = []
    private var pendingIcons: [UIImage] = []
    private var pendingBadges: [String?] = []
    private var pendingEnabled: [Bool] = []
    private var committedLabels: [String] = []
    private var committedIcons: [UIImage] = []
    private var selectedIndex: Int32 = 0
    private var unselectedColor: UIColor = .secondaryLabel
    private var selectedColor: UIColor = .label
    private var disabledColor: UIColor = .tertiaryLabel
    private var badgeContainerColor: UIColor = .systemRed
    private var badgeContentColor: UIColor = .white
    private var labelFont: UIFont = .systemFont(ofSize: 12)
    private var bottomInset: CGFloat = 0

    /// Whether this bar draws the iOS 26 native Liquid Glass tab bar. False on earlier systems.
    @objc public let hasGlass: Bool

    @objc(initWithOnSelect:)
    public init(onSelect: @escaping (Int32) -> Void) {
        self.onSelect = onSelect
        if #available(iOS 26.0, *) {
            let nativeBar = UITabBar(frame: .zero)
            self.tabBar = nativeBar
            self.hasGlass = true
        } else {
            self.tabBar = nil
            self.hasGlass = false
        }
        super.init(frame: .zero)
        backgroundColor = .clear
        isOpaque = false
        clipsToBounds = false
        if let tabBar {
            tabBar.delegate = self
            addSubview(tabBar)
        }
    }

    required init?(coder: NSCoder) {
        fatalError("WeftGlassBar is created in code only.")
    }

    /// Height Compose must reserve for this bar, in points: the capsule plus the gap beneath it.
    @objc(heightWithBottomInset:)
    public func heightWithBottomInset(_ bottomInset: CGFloat) -> CGFloat {
        WeftGlassBarMetrics.totalHeight(bottomInset: bottomInset)
    }

    /// Starts a new batch of destinations; committed in `updateSelection` to keep `UITabBarItem`
    /// identity intact across recompositions so the Liquid Glass selection lens glides smoothly.
    @objc(resetItems)
    public func resetItems() {
        pendingLabels.removeAll()
        pendingIcons.removeAll()
        pendingBadges.removeAll()
        pendingEnabled.removeAll()
    }

    /// Appends one destination to the pending batch. Icons arrive as template images.
    @objc(appendItemWithLabel:icon:isEnabled:badge:)
    public func appendItem(label: String, icon: UIImage, isEnabled: Bool, badge: String?) {
        pendingLabels.append(label)
        pendingIcons.append(icon)
        pendingBadges.append(badge)
        pendingEnabled.append(isEnabled)
    }

    /// Applies the badge's fill and text colours.
    @objc(updateBadgeWithContainerColor:contentColor:)
    public func updateBadge(containerColor: UIColor, contentColor: UIColor) {
        badgeContainerColor = containerColor
        badgeContentColor = contentColor
        guard let items = tabBar?.items else { return }
        for item in items {
            item.badgeColor = containerColor
            item.setBadgeTextAttributes(
                [.foregroundColor: contentColor],
                for: .normal
            )
        }
    }

    /// Commits pending destinations, applies token colours, and selects the active tab.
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

        guard let tabBar else { return }
        tabBar.tintColor = selectedTintColor
        tabBar.unselectedItemTintColor = tintColor

        let existing = tabBar.items ?? []
        let itemsToUse: [UITabBarItem]
        let reuse = existing.count == pendingLabels.count && committedLabels == pendingLabels
        if reuse {
            itemsToUse = existing
        } else {
            itemsToUse = pendingLabels.indices.map { pos in
                UITabBarItem(
                    title: pendingLabels[pos],
                    image: scaledTabIcon(pendingIcons[pos]),
                    tag: pos
                )
            }
            committedLabels = pendingLabels
        }

        for (pos, item) in itemsToUse.enumerated() where pendingLabels.indices.contains(pos) {
            if reuse, committedIcons[pos] !== pendingIcons[pos] {
                item.image = scaledTabIcon(pendingIcons[pos])
            }
            item.isEnabled = pendingEnabled[pos]
            item.badgeValue = pendingBadges[pos]
            item.badgeColor = badgeContainerColor
            item.setBadgeTextAttributes(
                [.foregroundColor: badgeContentColor],
                for: .normal
            )
        }

        // Configure items before attaching them. Reassigning title or image after
        // setItems can displace unselected labels on the first iOS 26 layout.
        committedIcons = pendingIcons
        if !reuse { tabBar.setItems(itemsToUse, animated: false) }

        let targetIndex = Int(index)
        if itemsToUse.indices.contains(targetIndex) {
            let targetItem = itemsToUse[targetIndex]
            if tabBar.selectedItem !== targetItem {
                tabBar.selectedItem = targetItem
            }
        }
        setNeedsLayout()
    }

    public func tabBar(_ tabBar: UITabBar, didSelect item: UITabBarItem) {
        let index = Int32(item.tag)
        if index != selectedIndex {
            selectedIndex = index
            onSelect(index)
        }
    }

    private func scaledTabIcon(_ image: UIImage) -> UIImage {
        let targetSide = WeftGlassBarMetrics.iconPointSize
        if abs(image.size.width - targetSide) < 0.5 && abs(image.size.height - targetSide) < 0.5 {
            return image.withRenderingMode(.alwaysTemplate)
        }
        let targetSize = CGSize(width: targetSide, height: targetSide)
        let format = UIGraphicsImageRendererFormat.default()
        format.opaque = false
        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
        let rendered = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: targetSize))
        }
        return rendered.withRenderingMode(.alwaysTemplate)
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        guard let tabBar else { return }
        let fitted = tabBar.sizeThatFits(bounds.size)
        let barHeight = max(fitted.height, WeftGlassBarMetrics.capsuleHeight)
        let y = max(0, bounds.height - barHeight)
        tabBar.frame = CGRect(x: 0, y: y, width: bounds.width, height: barHeight)
    }
}

#endif
