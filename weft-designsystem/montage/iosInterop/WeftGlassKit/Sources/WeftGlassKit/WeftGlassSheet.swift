import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// The sheet's geometry and keyboard arithmetic, kept free of UIKit so the package's tests can run
/// on a macOS host.
public enum WeftGlassSheetMetrics {
    /// The smallest fraction of the screen a content-sized sheet keeps, so an almost empty sheet is
    /// still a sheet rather than a sliver.
    public static let minimumHeightFraction: CGFloat = 0.25

    /// The largest fraction a content-sized sheet keeps; the rest stays visible so the screen behind
    /// the sheet still reads as the context.
    public static let maximumHeightFraction: CGFloat = 0.95

    /// Corner radius handed to `UISheetPresentationController`, in points.
    public static let cornerRadius: CGFloat = 20

    /// A height fraction clamped to the range a content-sized sheet keeps.
    ///
    /// This is the fraction a sheet opens at before its content has reported a height, so an
    /// out-of-range or non-numeric value must not become the detent the system is asked for.
    public static func clampedHeightFraction(_ fraction: CGFloat) -> CGFloat {
        guard fraction.isFinite else { return minimumHeightFraction }
        return min(maximumHeightFraction, max(minimumHeightFraction, fraction))
    }

    /// The sheet height in points for a content height, clamped to the range a sheet may occupy and
    /// to the system's own maximum detent.
    public static func sheetHeight(
        contentHeight: CGFloat,
        containerHeight: CGFloat,
        maximumDetentValue: CGFloat
    ) -> CGFloat {
        guard containerHeight > 0 else { return max(0, contentHeight) }
        let lowest = containerHeight * minimumHeightFraction
        let highest = min(containerHeight, maximumDetentValue) * maximumHeightFraction
        return min(max(contentHeight, lowest), max(lowest, highest))
    }

    /// Points of the sheet that the keyboard covers, measured from the sheet's bottom edge.
    ///
    /// A sheet inside the keyboard's frame keeps its whole height; one that the keyboard reaches
    /// loses the covered part. The result never exceeds the sheet's own height.
    public static func keyboardOverlap(
        keyboardTop: CGFloat,
        sheetTop: CGFloat,
        sheetBottom: CGFloat
    ) -> CGFloat {
        guard sheetBottom > sheetTop else { return 0 }
        let covered = sheetBottom - max(sheetTop, keyboardTop)
        return min(max(0, covered), sheetBottom - sheetTop)
    }

    /// Height of the sheet's content that stays visible above the keyboard.
    public static func visibleContentHeight(sheetHeight: CGFloat, overlap: CGFloat) -> CGFloat {
        max(0, sheetHeight - max(0, overlap))
    }
}

#if canImport(UIKit) && os(iOS)

/// Presents a `UISheetPresentationController` page sheet around a controller the caller owns, and
/// reports a user dismissal back to the caller.
///
/// The controller passed in is the nested Compose scene (`ComposeUIViewController`), so Kotlin
/// keeps the content composition while this object only owns the presentation: detents sized from
/// the content the scene measured, the grabber, the corner radius, and the dismissal/delegate
/// handshake. `hasGlass` is false before iOS 26, where the Kotlin adapter keeps its Compose sheet
/// rather than changing how every screen dismisses.
///
/// The system sheet supplies the material itself on iOS 26 (Apple asks apps not to give a sheet a
/// custom background), so this class never creates a `UIVisualEffectView`.
///
/// A page sheet has no public tap-outside dismissal — UIKit owns the dimming view and does not
/// expose it — so the grabber and a downward swipe are the only user dismissals this presenter
/// reports. Kotlin documents that difference on `WeftBottomSheet`; it is a policy decision, not a
/// gap this class can close without touching private API.
@objc(WeftGlassSheetPresenter)
public final class WeftGlassSheetPresenter: NSObject, UIAdaptivePresentationControllerDelegate {
    private let onDismiss: () -> Void
    private weak var presenterViewController: UIViewController?
    private weak var contentController: UIViewController?
    private var contentHeight: CGFloat = 0
    private var initialHeightFraction: CGFloat = 0.5
    private var cornerRadiusPoints: CGFloat = WeftGlassSheetMetrics.cornerRadius
    private var showsGrabber = true
    private var dismissRequested = false
    private var isPresenting = false
    private var keyboardObserver: NSObjectProtocol?

    /// Whether the sheet can present on this system. False before iOS 26.
    @objc public let hasGlass: Bool

    /// Reports how much of the sheet the keyboard covers, in points, when the keyboard moves.
    ///
    /// Reporting is the policy, not moving: the nested scene already receives Compose's IME
    /// insets, and moving it from here as well would shift a focused field twice. A value above
    /// zero while Compose left the field in place is the evidence that would change the policy;
    /// until a device shows that, the adapter keeps the field's movement to Compose.
    @objc public var onKeyboardOverlap: ((Double) -> Void)?

    @objc(initWithOnDismiss:)
    public init(onDismiss: @escaping () -> Void) {
        self.onDismiss = onDismiss
        if #available(iOS 26.0, *) {
            self.hasGlass = true
        } else {
            self.hasGlass = false
        }
        super.init()
    }

    deinit {
        if let keyboardObserver {
            NotificationCenter.default.removeObserver(keyboardObserver)
        }
    }

    /// Whether a sheet is on screen right now.
    @objc public var isPresented: Bool {
        contentController?.presentingViewController != nil
    }

    /// Presents [content] as a page sheet from [presenter].
    ///
    /// [detentFraction] is the fraction of the system's maximum detent the sheet opens at; once the
    /// nested scene reports the height it measured, that height takes over. Calling this while the
    /// sheet is already on screen only updates the detents, so a recomposing caller does not
    /// present a second sheet.
    @objc(presentContent:from:detentFraction:cornerRadius:showsGrabber:)
    public func present(
        content: UIViewController,
        from presenter: UIViewController,
        detentFraction: Double,
        cornerRadius: Double,
        showsGrabber: Bool
    ) {
        self.initialHeightFraction = WeftGlassSheetMetrics.clampedHeightFraction(
            CGFloat(detentFraction)
        )
        self.cornerRadiusPoints = CGFloat(max(0, cornerRadius))
        self.showsGrabber = showsGrabber
        if isPresented {
            if let sheet = content.sheetPresentationController {
                sheet.animateChanges { sheet.invalidateDetents() }
            }
            return
        }
        guard !isPresenting else { return }
        isPresenting = true
        contentController = content
        presenterViewController = presenter
        dismissRequested = false
        content.modalPresentationStyle = .pageSheet
        // The sheet's own material is the system's; a clear content view lets it show through
        // rather than stacking a second opaque layer on top of it.
        content.view.backgroundColor = .clear
        content.sheetPresentationController.map(configure)
        presenter.present(content, animated: true) { [weak self, weak content] in
            guard let self, let content else { return }
            self.isPresenting = false
            content.presentationController?.delegate = self
            self.observeKeyboard(for: content)
        }
    }

    /// Updates the height the sheet sizes itself to, and re-resolves the detent when it changed.
    ///
    /// The Compose scene reports its measured height here; the sheet does not animate on every
    /// layout pass, only when the height moved by more than half a point.
    @objc(updateContentHeight:)
    public func updateContentHeight(_ height: Double) {
        let requested = max(0, CGFloat(height))
        guard abs(requested - contentHeight) > 0.5 else { return }
        contentHeight = requested
        guard let sheet = contentController?.sheetPresentationController, isPresented else { return }
        sheet.animateChanges { sheet.invalidateDetents() }
    }

    /// Dismisses the sheet. A dismissal this method starts does not call `onDismiss`.
    @objc(dismissAnimated:)
    public func dismissAnimated(_ animated: Bool) {
        guard let content = contentController, content.presentingViewController != nil else { return }
        dismissRequested = true
        content.presentingViewController?.dismiss(animated: animated) { [weak self] in
            self?.dismissRequested = false
        }
    }

    private func configure(_ sheet: UISheetPresentationController) {
        let identifier = UISheetPresentationController.Detent.Identifier("weft-content")
        sheet.detents = [
            .custom(identifier: identifier) { [weak self] context in
                guard let self else { return context.maximumDetentValue / 2 }
                // Before the first layout the nested scene has no height to report, so the sheet
                // opens at the fraction the caller asked for and settles to the measured content
                // height on the next pass instead of opening as a sliver.
                guard self.contentHeight > 0 else {
                    return context.maximumDetentValue * self.initialHeightFraction
                }
                return WeftGlassSheetMetrics.sheetHeight(
                    contentHeight: self.contentHeight,
                    containerHeight: self.presenterViewController?.view.bounds.height
                        ?? context.maximumDetentValue,
                    maximumDetentValue: context.maximumDetentValue
                )
            },
        ]
        sheet.prefersGrabberVisible = showsGrabber
        sheet.preferredCornerRadius = cornerRadiusPoints
        // Compose scrolls on its own canvas, not in a `UIScrollView`, so the system cannot expand
        // the sheet from an overscroll; leaving this on would only promise something it cannot do.
        sheet.prefersScrollingExpandsWhenScrolledToEdge = false
        sheet.prefersEdgeAttachedInCompactHeight = true
        sheet.widthFollowsPreferredContentSizeWhenEdgeAttached = true
    }

    private func observeKeyboard(for content: UIViewController) {
        guard keyboardObserver == nil else { return }
        keyboardObserver = NotificationCenter.default.addObserver(
            forName: UIResponder.keyboardWillChangeFrameNotification,
            object: nil,
            queue: .main
        ) { [weak self, weak content] notification in
            guard let self, let content, content.view.window != nil else { return }
            guard let value = notification.userInfo?[UIResponder.keyboardFrameEndUserInfoKey] as? NSValue
            else { return }
            let keyboardFrame = value.cgRectValue
            // `to: nil` converts into window coordinates, which match screen coordinates for the
            // app's full-screen window; the keyboard's frame arrives in screen coordinates.
            let sheetFrame = content.view.convert(content.view.bounds, to: nil)
            let overlap = WeftGlassSheetMetrics.keyboardOverlap(
                keyboardTop: keyboardFrame.minY,
                sheetTop: sheetFrame.minY,
                sheetBottom: sheetFrame.maxY
            )
            self.onKeyboardOverlap?(Double(overlap))
        }
    }

    /// The user swiped the sheet away: report it once, the way a scrim tap reports a dismissal.
    public func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        guard !dismissRequested else { return }
        contentHeight = 0
        onDismiss()
    }
}

#endif
