import CoreGraphics
import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// The action sheet's geometry and presentation policy, kept free of UIKit so the package's tests can
/// run on a macOS host.
///
/// The rules encoded here come from how `UIAlertController` behaves as an action sheet on iOS 16 and
/// newer, and from how a popover differs from a sheet:
///
/// - a popover needs a rectangle to point at, so a caller that names one gets a popover, and on iPad
///   one is required even when the caller named nothing;
/// - in a popover UIKit does not draw the cancel row, because a tap outside is the cancel — the same
///   handler, so the sheet is still cancellable;
/// - on iPhone without an anchor the system draws a centred sheet with the cancel row, and a
///   synthesised centre rectangle must not be handed to the popover, because that turns the sheet
///   into a narrow arrow-less popover with no visible way to cancel.
public enum WeftActionSheetMetrics {
    /// Height of one action row, in points, matching the Compose sheet's row.
    public static let rowHeight: CGFloat = 52

    /// Shortest side of the rectangle a popover points at. A caller's anchor can have no area (the
    /// caret of a text field, a zero-height row), and a popover needs a non-empty rectangle.
    public static let minimumAnchorSide: CGFloat = 1

    /// Whether the presentation is a popover rather than the system's centred sheet.
    ///
    /// A caller's anchor always makes one, and an iPad needs one even without an anchor because the
    /// system does not present an action sheet any other way there.
    public static func usesPopover(hasAnchor: Bool, isPad: Bool) -> Bool {
        hasAnchor || isPad
    }

    /// Whether the popover should point at the view's centre instead of the caller's anchor.
    ///
    /// True only on iPad without an anchor. On iPhone the centred 1×1 rectangle this would produce is
    /// the shape that presents a broken popover instead of the system sheet, so it is never used.
    public static func usesCentredAnchor(hasAnchor: Bool, isPad: Bool) -> Bool {
        !hasAnchor && isPad
    }

    /// Whether the system keeps the cancel row for this configuration.
    ///
    /// UIKit removes it in a popover, where a tap outside runs the same handler; the centred sheet
    /// keeps it. A screen therefore must not rely on the row being drawn, only on the cancel reaching
    /// `onDismissRequest` once.
    public static func keepsCancelRow(hasAnchor: Bool, isPad: Bool) -> Bool {
        !usesPopover(hasAnchor: hasAnchor, isPad: isPad)
    }

    /// The rectangle a popover points at, in the source view's coordinates.
    ///
    /// `anchor` is what the caller measured in its window, and `sourceViewFrameInWindow` is where the
    /// source view sits in that same window, so the result is the anchor moved into the view. A part
    /// of the anchor outside the view is clipped to it, and a rectangle with no area is widened to
    /// `minimumAnchorSide` around the same point — never moved to the centre, which is the anchor a
    /// popover must not synthesise.
    public static func sourceRect(
        anchor: CGRect,
        sourceViewFrameInWindow: CGRect,
        sourceViewBounds: CGRect
    ) -> CGRect {
        let inView = CGRect(
            x: anchor.minX - sourceViewFrameInWindow.minX,
            y: anchor.minY - sourceViewFrameInWindow.minY,
            width: anchor.width,
            height: anchor.height
        )
        let clipped = inView.intersection(sourceViewBounds)
        let base: CGRect
        if clipped.isNull || clipped.isEmpty {
            let x = min(max(0, inView.midX), sourceViewBounds.width)
            let y = min(max(0, inView.midY), sourceViewBounds.height)
            base = CGRect(x: x, y: y, width: 0, height: 0)
        } else {
            base = clipped
        }
        let width = max(base.width, minimumAnchorSide)
        let height = max(base.height, minimumAnchorSide)
        return CGRect(
            x: base.midX - width / 2,
            y: base.midY - height / 2,
            width: width,
            height: height
        )
    }

    /// The centre rectangle an iPad popover points at when the caller named no anchor.
    public static func centredSourceRect(in bounds: CGRect) -> CGRect {
        CGRect(
            x: bounds.midX - minimumAnchorSide / 2,
            y: bounds.midY - minimumAnchorSide / 2,
            width: minimumAnchorSide,
            height: minimumAnchorSide
        )
    }
}

#if canImport(UIKit) && os(iOS)

/// Presents an action sheet as the system's `UIAlertController`, and reports the one outcome that is
/// not an action back to the caller.
///
/// The rows arrive one at a time (`resetActions` then `appendActionWithLabel:destructive:isEnabled:`),
/// the way the glass bar takes its items: an array of `Bool`s would cross the bridge as an
/// `NSArray` of numbers, and a row is cheaper to describe than to unwrap.
///
/// Three outcomes, and only one of them calls `onDismiss`:
///
/// - **an action is chosen:** the action's index goes to `onAction`, and nothing else is reported. The
///   screen closes the sheet the way it does on the Compose path, by setting its `visible` to false;
/// - **the user cancels:** the cancel row, and a tap outside a popover (which UIKit routes to the
///   same handler), report `onDismiss` exactly once — the `didReportDismiss` flag stops the
///   presentation delegate from reporting the same dismissal a second time;
/// - **the caller dismisses:** `dismissAnimated` reports nothing.
///
/// `sessionClosed` covers the gap between a user close and the caller reacting to it: after a choice
/// the system dismisses the alert while the caller's `visible` can still be true, so a recomposition
/// must not present a second sheet. The next `visible = false` opens a new session.
@objc(WeftActionSheetPresenter)
public final class WeftActionSheetPresenter: NSObject, UIAdaptivePresentationControllerDelegate {
    private let onDismiss: () -> Void
    private let onAction: (Int32) -> Void
    private weak var alertController: UIAlertController?
    private weak var presenterViewController: UIViewController?
    private var labels: [String] = []
    private var destructive: [Bool] = []
    private var enabled: [Bool] = []
    private var didReportDismiss = false
    private var sessionClosed = false

    @objc(initWithOnDismiss:onAction:)
    public init(onDismiss: @escaping () -> Void, onAction: @escaping (Int32) -> Void) {
        self.onDismiss = onDismiss
        self.onAction = onAction
        super.init()
    }

    /// Whether a sheet is on screen right now.
    @objc public var isPresented: Bool {
        alertController?.presentingViewController != nil
    }

    /// Removes every row, before a fresh list is appended.
    @objc(resetActions)
    public func resetActions() {
        labels.removeAll()
        destructive.removeAll()
        enabled.removeAll()
    }

    /// Appends one row. The rows are added to the alert in this order, and the cancel row is added
    /// after them by `present`.
    @objc(appendActionWithLabel:destructive:isEnabled:)
    public func appendAction(label: String, destructive isDestructive: Bool, isEnabled: Bool) {
        labels.append(label)
        destructive.append(isDestructive)
        enabled.append(isEnabled)
    }

    /// Presents the sheet from `presenter`, pointing at the caller's anchor when it named one.
    ///
    /// The anchor arrives as four points already converted from Compose pixels, plus a flag, rather
    /// than as a `CGRect?`: an optional struct has no Objective-C spelling, and the Kotlin adapter
    /// owns the one place where pixels become points.
    ///
    /// A call while a sheet is already on screen is ignored: the rows a presented sheet shows are
    /// fixed, so recomposing the caller cannot rewrite what the user is looking at.
    @objc(presentWithTitle:message:cancelLabel:anchorX:anchorY:anchorWidth:anchorHeight:hasAnchor:from:)
    public func present(
        title: String?,
        message: String?,
        cancelLabel: String,
        anchorX: Double,
        anchorY: Double,
        anchorWidth: Double,
        anchorHeight: Double,
        hasAnchor: Bool,
        from presenter: UIViewController
    ) {
        guard !sessionClosed else { return }
        guard !isPresented else { return }
        guard presenter.view.window != nil else { return }

        let alert = UIAlertController(title: title, message: message, preferredStyle: .actionSheet)
        for (index, label) in labels.enumerated() {
            let style: UIAlertAction.Style =
                (index < destructive.count && destructive[index]) ? .destructive : .default
            let action = UIAlertAction(title: label, style: style) { [weak self] _ in
                guard let self else { return }
                // A choice ends the sheet, but it is not a cancellation: suppress the dismissal report
                // so a screen that handles the action never also receives `onDismissRequest`.
                self.didReportDismiss = true
                self.sessionClosed = true
                self.onAction(Int32(index))
            }
            action.isEnabled = index < enabled.count ? enabled[index] : true
            alert.addAction(action)
        }
        alert.addAction(UIAlertAction(title: cancelLabel, style: .cancel) { [weak self] _ in
            self?.reportDismiss()
        })

        let isPad = presenter.traitCollection.userInterfaceIdiom == .pad
        if WeftActionSheetMetrics.usesPopover(hasAnchor: hasAnchor, isPad: isPad) {
            guard let popover = alert.popoverPresentationController else { return }
            popover.sourceView = presenter.view
            if WeftActionSheetMetrics.usesCentredAnchor(hasAnchor: hasAnchor, isPad: isPad) {
                // iPad only: an action sheet there is always a popover, so it needs a source even when
                // the caller named none, and no arrow points at a control that does not exist.
                popover.sourceRect = WeftActionSheetMetrics.centredSourceRect(in: presenter.view.bounds)
                popover.permittedArrowDirections = []
            } else {
                popover.sourceRect = WeftActionSheetMetrics.sourceRect(
                    anchor: CGRect(
                        x: anchorX,
                        y: anchorY,
                        width: anchorWidth,
                        height: anchorHeight
                    ),
                    sourceViewFrameInWindow: presenter.view.convert(presenter.view.bounds, to: nil),
                    sourceViewBounds: presenter.view.bounds
                )
                popover.permittedArrowDirections = .any
            }
        }
        // On iPhone without an anchor the popover is left untouched on purpose: the system then draws
        // its centred sheet, which keeps the cancel row (see `WeftActionSheetMetrics.keepsCancelRow`).

        alertController = alert
        presenterViewController = presenter
        didReportDismiss = false
        presenter.present(alert, animated: true) { [weak self, weak alert] in
            alert?.presentationController?.delegate = self
        }
    }

    /// Dismisses the sheet. A dismissal this method starts reports nothing, and it reopens the session
    /// so the next `visible = true` presents again.
    @objc(dismissAnimated:)
    public func dismissAnimated(_ animated: Bool) {
        sessionClosed = false
        guard let alert = alertController, alert.presentingViewController != nil else { return }
        alert.presentingViewController?.dismiss(animated: animated)
    }

    /// The system dismissed the presentation without one of our handlers: report it once.
    public func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        reportDismiss()
    }

    private func reportDismiss() {
        guard !didReportDismiss else { return }
        didReportDismiss = true
        sessionClosed = true
        onDismiss()
    }
}

#endif
