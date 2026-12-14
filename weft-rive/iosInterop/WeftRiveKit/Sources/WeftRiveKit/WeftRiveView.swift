import Foundation
import RiveRuntime
#if canImport(UIKit) && os(iOS)
import SwiftUI
import UIKit
#endif

#if canImport(UIKit) && os(iOS)

/// The iOS Rive surface `weft-rive` hands to Compose through a `UIKitView`.
///
/// `RiveUIView` is a `UIView` subclass, and the runtime's configuration types (`Rive`, `File`,
/// `Artboard`, `StateMachine`, `ViewModelInstance`) are Swift classes with no ObjC exposure, so
/// Kotlin cannot build them. This façade owns them and exposes exactly what `WeftRiveController`
/// needs: load, pause, interaction, the five data-binding writes, one number observer, and dispose.
///
/// Transparency needs no work: `RiveUIView` already sets its `MTKView` to `clearColor` alpha 0 with
/// `isOpaque` false. The one thing it does not do is let touches through, so a transparent surface
/// still swallows the taps of the Compose controls behind it; `setInteractionEnabled(false)` is how
/// a caller that draws a HUD over an animation lets them through.
@objc(WeftRiveView)
public final class WeftRiveView: UIView {
    private var worker: Worker?
    private var file: File?
    private var artboard: Artboard?
    private var machine: StateMachine?
    private var instance: ViewModelInstance?
    private var rive: Rive?
    private var surface: RiveUIView?
    private var onState: ((String, String?) -> Void)?
    private var observers: [Int: Task<Void, Never>] = [:]
    private var observerSequence = 0
    private var interactionEnabled = true

    /// Creates an empty surface; `load` fills it once the Kotlin side has the file's bytes.
    @objc(initWithFrame:)
    public override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = .clear
    }

    required init?(coder: NSCoder) {
        fatalError("WeftRiveView is created in code only.")
    }

    /// Loads a `.riv` document and starts drawing it.
    ///
    /// The work runs in a main-actor task because every runtime type involved is main-actor bound.
    /// `onState` is called with `"loading"`, then with `"ready"`, or with `"error"` and the failure's
    /// description, so the Kotlin side can report [WeftRiveState] instead of guessing from a blank
    /// view.
    ///
    /// - Parameters:
    ///   - data: the `.riv` bytes.
    ///   - artboard: the artboard name, or `nil` for the file's default.
    ///   - stateMachine: the state machine name, or `nil` for the artboard's default.
    ///   - autoplay: whether the state machine advances immediately.
    ///   - fit: a [WeftRiveFit] name.
    ///   - alignment: a [WeftRiveAlignment] name.
    @objc(loadData:artboard:stateMachine:autoplay:fit:alignment:onState:)
    public func load(
        data: NSData,
        artboard artboardName: String?,
        stateMachine stateMachineName: String?,
        autoplay: Bool,
        fit fitName: String,
        alignment alignmentName: String,
        onState: @escaping (String, String?) -> Void
    ) {
        self.onState = onState
        onState("loading", nil)

        let bytes = data as Data
        Task { @MainActor [weak self] in
            guard let self else { return }
            do {
                let worker = try await Worker(configuration: .init())
                let file = try await File(source: .data(bytes), worker: worker)
                let artboard = try await file.createArtboard(artboardName)
                let machine = try await artboard.createStateMachine(stateMachineName)
                // A file without data binding has no view model, so the instance stays optional and
                // the property writes become no-ops instead of failing the load.
                let instance = try? await file.createViewModelInstance(
                    .viewModelDefault(from: .artboardDefault(artboard))
                )
                if let instance {
                    try? await machine.bindViewModelInstances(main: instance)
                }
                let rive = try await Rive(
                    file: file,
                    artboard: artboard,
                    stateMachine: machine,
                    fit: WeftRiveLayout.fit(named: fitName, alignment: alignmentName),
                    backgroundColor: Color(red: 0, green: 0, blue: 0, alpha: 0)
                )
                let surface = RiveUIView(rive: rive, delegate: nil, isPaused: !autoplay)
                surface.frame = self.bounds
                surface.autoresizingMask = [.flexibleWidth, .flexibleHeight]
                surface.isUserInteractionEnabled = self.interactionEnabled
                self.addSubview(surface)

                self.worker = worker
                self.file = file
                self.artboard = artboard
                self.machine = machine
                self.instance = instance
                self.rive = rive
                self.surface = surface
                onState("ready", nil)
            } catch {
                onState("error", String(describing: error))
            }
        }
    }

    /// Pauses or resumes the state machine without losing its state.
    @objc public func setPaused(_ paused: Bool) {
        surface?.isPaused = paused
    }

    /// Lets the artboard receive touches, or lets them reach the Compose content behind it.
    @objc public func setInteractionEnabled(_ enabled: Bool) {
        interactionEnabled = enabled
        isUserInteractionEnabled = enabled
        surface?.isUserInteractionEnabled = enabled
    }

    /// Changes how the artboard is scaled and placed inside the surface.
    @objc public func setFit(_ fit: String, alignment: String) {
        guard let rive else { return }
        rive.fit = WeftRiveLayout.fit(named: fit, alignment: alignment)
    }

    /// Writes a number data-binding property.
    @objc public func setNumber(_ path: String, value: Double) {
        instance?.setValue(of: NumberProperty(path: path), to: Float(value))
    }

    /// Writes a boolean data-binding property.
    @objc public func setBoolean(_ path: String, value: Bool) {
        instance?.setValue(of: BoolProperty(path: path), to: value)
    }

    /// Writes a string data-binding property.
    @objc public func setString(_ path: String, value: String) {
        instance?.setValue(of: StringProperty(path: path), to: value)
    }

    /// Writes an enum data-binding property, by the value name the Rive editor spells.
    @objc public func setEnum(_ path: String, value: String) {
        instance?.setValue(of: EnumProperty(path: path), to: value)
    }

    /// Fires a trigger data-binding property once.
    @objc public func fireTrigger(_ path: String) {
        instance?.fire(trigger: TriggerProperty(path: path))
    }

    /// Reports one number property's value until the surface is disposed.
    ///
    /// The observer is keyed so `dispose` can cancel it, and it reports the current value
    /// immediately so a screen that subscribes late still receives the value the file started with.
    @objc(observeNumber:onChange:)
    public func observeNumber(_ path: String, onChange: @escaping (Double) -> Void) {
        guard let instance else { return }
        observerSequence += 1
        let key = observerSequence
        observers[key] = Task { @MainActor in
            do {
                for try await value in instance.valueStream(of: NumberProperty(path: path)) {
                    onChange(Double(value))
                }
            } catch {
                // A stream that ends because the file was released has nothing to report: the
                // surface is already going away.
            }
        }
    }

    /// Releases the runtime, its observers, and the rendered view.
    ///
    /// The file, artboard, state machine, and view model instance clean up their own handles when
    /// the last reference to them goes, so clearing the properties is the release.
    @objc public func dispose() {
        observers.values.forEach { $0.cancel() }
        observers.removeAll()
        surface?.removeFromSuperview()
        surface = nil
        rive = nil
        instance = nil
        machine = nil
        artboard = nil
        file = nil
        worker = nil
    }
}

#endif
