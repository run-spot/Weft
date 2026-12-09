import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit

/// The dismissal accounting every Weft alert presentation shares.
///
/// Two flags keep a screen from seeing an outcome twice or from being presented twice:
///
/// - a dismissal this class reports is reported once, whichever path reached it;
/// - a session closes when the person answers or cancels. The system dismisses the alert at that
///   moment while the caller's `visible` can still be true, so a recomposition must not present a
///   second time. The next `visible = false` / `true` opens a new session.
///
/// The action sheet's presenter keeps the same two flags. Collecting them here keeps a fix to one of
/// them from landing in only one of the two components.
open class WeftAlertPresentation: NSObject, UIAdaptivePresentationControllerDelegate {
    public let onDismiss: () -> Void
    public internal(set) weak var alertController: UIAlertController?
    private var didReportDismiss = false
    private var sessionClosed = false

    public init(onDismiss: @escaping () -> Void) {
        self.onDismiss = onDismiss
        super.init()
    }

    /// Whether an alert is on screen right now.
    @objc public var isPresented: Bool {
        alertController?.presentingViewController != nil
    }

    /// Whether the current session has already ended, by an answer or a cancellation.
    public var isSessionClosed: Bool {
        sessionClosed
    }

    /// Opens a new session, so the next presentation is allowed.
    public func openSession() {
        sessionClosed = false
        didReportDismiss = false
    }

    /// Ends the session without reporting anything.
    public func closeSession() {
        sessionClosed = true
    }

    /// Dismisses the alert. A dismissal this method starts reports nothing, and it reopens the session
    /// so the next `visible = true` presents again.
    @objc(dismissAnimated:)
    open func dismissAnimated(_ animated: Bool) {
        sessionClosed = false
        guard let alert = alertController, alert.presentingViewController != nil else { return }
        alert.presentingViewController?.dismiss(animated: animated)
    }

    /// The system dismissed the presentation without one of our handlers: report it once.
    public func presentationControllerDidDismiss(_ presentationController: UIPresentationController) {
        reportDismiss()
    }

    /// Reports a dismissal at most once per session.
    open func reportDismiss() {
        guard !didReportDismiss else { return }
        didReportDismiss = true
        sessionClosed = true
        onDismiss()
    }
}

#endif
