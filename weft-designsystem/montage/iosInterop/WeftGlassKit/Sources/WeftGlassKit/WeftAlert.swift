import CoreGraphics
import Foundation

#if canImport(UIKit) && os(iOS)
import UIKit
#endif

/// The alert's geometry and layout policy, kept free of UIKit so the package's tests can run on a
/// macOS host.
///
/// The numbers come from measuring a system alert on iOS 26, and the layout rules from how
/// `UIAlertController` arranges its actions. They are what the Compose alert aims at and what a review
/// can pin; the system alert draws its own card, so nothing here is handed to UIKit.
public enum WeftAlertMetrics {
    /// Width of the alert card, in points, on a phone.
    public static let preferredWidth: CGFloat = 320

    /// Height of one action capsule, in points, matching the Compose alert's capsule.
    public static let actionHeight: CGFloat = 48

    /// Inset from the card's edge to the actions, in points.
    public static let actionInset: CGFloat = 16

    /// Gap between two actions placed side by side, in points.
    public static let actionGap: CGFloat = 8

    /// Whether the actions are stacked in one column rather than placed side by side.
    ///
    /// Two actions sit in a row — the cancel action first — and a single action spans the row. From
    /// three actions up the system stacks them, which is also what the Compose alert draws.
    public static func stacksActions(count: Int) -> Bool {
        count > 2
    }

    /// Whether the alert has more actions than the guidelines recommend.
    ///
    /// A system alert still draws four or more, scrolling if it must; this is a review and demo signal
    /// rather than a runtime limit, because a list of choices belongs in an action sheet.
    public static func exceedsRecommendedActions(count: Int) -> Bool {
        count > 3
    }

    /// The column an action sits in when two are placed side by side.
    ///
    /// The first action (the cancel one, in the shape every caller uses) takes the leading column. An
    /// index past the end returns the leading column rather than a negative one.
    public static func sideBySideColumn(index: Int) -> Int {
        index == 1 ? 1 : 0
    }
}

#if canImport(UIKit) && os(iOS)

/// Presents an alert as the system's `UIAlertController`, and reports the one outcome that is not an
/// action back to the caller.
///
/// The alert arrives one piece at a time (`resetActions` then `appendActionWithLabel:style:isEnabled:
/// isPreferred:`, `resetTextFields` then `appendTextFieldWithPlaceholder:text:isSecure:`), the way the
/// glass bar takes its items: an array of mixed values would cross the bridge as an `NSArray` of
/// untyped objects, and a row is cheaper to describe than to unwrap.
///
/// `style` is an integer rather than a Swift enum: `0` is an ordinary action, `1` the cancel action,
/// and `2` a destructive one, which is the order the Kotlin adapter maps from `WeftAlertActionKind`.
///
/// Three outcomes, and only one of them calls `onDismiss`:
///
/// - **an action is chosen:** the action's index goes to `onAction`, and nothing else is reported. The
///   screen closes the alert the way it does on the Compose path, by setting its `visible` to false;
/// - **the user cancels:** the cancel action's handler runs, which reports the dismissal. A system
///   alert has no tap-outside dismissal, so this handler is the only dismissal path;
/// - **the caller dismisses:** `dismissAnimated` reports nothing.
///
/// `sessionClosed` covers the gap between a user close and the caller reacting to it: after a choice
/// the system dismisses the alert while the caller's `visible` can still be true, so a recomposition
/// must not present a second alert. The next `visible = false` opens a new session.
@objc(WeftAlertPresenter)
public final class WeftAlertPresenter: WeftAlertPresentation {
    private let onAction: (Int32) -> Void
    private let onTextChange: (Int32, String) -> Void
    private weak var presenterViewController: UIViewController?
    private var labels: [String] = []
    private var styles: [Int32] = []
    private var enabled: [Bool] = []
    private var preferred: [Bool] = []
    private var placeholders: [String] = []
    private var initialTexts: [String] = []
    private var secure: [Bool] = []

    @objc(initWithOnDismiss:onAction:onTextChange:)
    public init(
        onDismiss: @escaping () -> Void,
        onAction: @escaping (Int32) -> Void,
        onTextChange: @escaping (Int32, String) -> Void
    ) {
        self.onAction = onAction
        self.onTextChange = onTextChange
        super.init(onDismiss: onDismiss)
    }

    /// Removes every action, before a fresh list is appended.
    @objc(resetActions)
    public func resetActions() {
        labels.removeAll()
        styles.removeAll()
        enabled.removeAll()
        preferred.removeAll()
    }

    /// Appends one action. The actions are added to the alert in this order.
    @objc(appendActionWithLabel:style:isEnabled:isPreferred:)
    public func appendAction(label: String, style: Int32, isEnabled: Bool, isPreferred: Bool) {
        labels.append(label)
        styles.append(style)
        enabled.append(isEnabled)
        preferred.append(isPreferred)
    }

    /// Removes every text field, before a fresh list is appended.
    @objc(resetTextFields)
    public func resetTextFields() {
        placeholders.removeAll()
        initialTexts.removeAll()
        secure.removeAll()
    }

    /// Appends one text field, stacked under the ones before it.
    ///
    /// The text is what the caller's state held when the alert was presented, so a recomposition
    /// cannot overwrite what somebody is typing: the field reports every edit back and never takes a
    /// later value while it is on screen.
    @objc(appendTextFieldWithPlaceholder:text:isSecure:)
    public func appendTextField(placeholder: String, text: String, isSecure: Bool) {
        placeholders.append(placeholder)
        initialTexts.append(text)
        secure.append(isSecure)
    }

    /// Presents the alert from `presenter`.
    ///
    /// A call while an alert is already on screen is ignored: the actions and fields a presented alert
    /// shows are fixed, so recomposing the caller cannot rewrite what the person is looking at.
    @objc(presentWithTitle:message:from:)
    public func present(title: String?, message: String?, from presenter: UIViewController) {
        guard !isSessionClosed else { return }
        guard !isPresented else { return }
        guard presenter.view.window != nil else { return }
        guard !labels.isEmpty else { return }

        let alert = UIAlertController(title: title, message: message, preferredStyle: .alert)
        var preferredAction: UIAlertAction?
        for (index, label) in labels.enumerated() {
            let style = index < styles.count ? styles[index] : 0
            let actionStyle: UIAlertAction.Style
            switch style {
            case 1: actionStyle = .cancel
            case 2: actionStyle = .destructive
            default: actionStyle = .default
            }
            let action = UIAlertAction(title: label, style: actionStyle) { [weak self] _ in
                guard let self else { return }
                // A choice ends the session, but it is not a cancellation: only the caller's handler
                // runs, and a screen that handles the action never also receives a dismissal.
                self.closeSession()
                self.onAction(Int32(index))
            }
            action.isEnabled = index < enabled.count ? enabled[index] : true
            alert.addAction(action)
            if index < preferred.count, preferred[index] {
                preferredAction = action
            }
        }
        // The preferred action is set after every action is added: UIKit rejects an action that is not
        // already the controller's own.
        alert.preferredAction = preferredAction

        for (index, placeholder) in placeholders.enumerated() {
            // The values are read here, once, so the handler only reports edits back and never pushes
            // a later value into a field somebody is typing in.
            let initialText = index < initialTexts.count ? initialTexts[index] : ""
            let isSecure = index < secure.count ? secure[index] : false
            alert.addTextField { [weak self] field in
                field.placeholder = placeholder
                field.text = initialText
                field.isSecureTextEntry = isSecure
                field.addTarget(
                    self,
                    action: #selector(WeftAlertPresenter.fieldChanged(_:)),
                    for: .editingChanged
                )
            }
        }

        alertController = alert
        presenterViewController = presenter
        openSession()
        presenter.present(alert, animated: true) { [weak self, weak alert] in
            alert?.presentationController?.delegate = self
        }
    }

    /// Reports one field's edited text with the field's index.
    @objc private func fieldChanged(_ field: UITextField) {
        guard let alert = alertController, let fields = alert.textFields else { return }
        guard let index = fields.firstIndex(of: field) else { return }
        onTextChange(Int32(index), field.text ?? "")
    }
}

#endif
