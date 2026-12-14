package run.thespot.weft.rive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.rive.Alignment as RiveAlignment
import app.rive.Fit as RiveFit
import app.rive.Result as RiveResult
import app.rive.Rive
import app.rive.RiveFile
import app.rive.RiveFileSource
import app.rive.RivePointerInputMode
import app.rive.ViewModelInstance
import app.rive.rememberArtboardResult
import app.rive.rememberRiveFile
import app.rive.rememberRiveWorkerOrNull
import app.rive.rememberStateMachineResult
import app.rive.rememberViewModelInstanceResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The runtime is created with the surface, so a controller starts before anything loads. */
internal actual fun weftRivePlatformInitialState(): WeftRiveState = WeftRiveState.Initializing

/**
 * Android Rive surface.
 *
 * The leaf declares `app.rive:rive-android` as an implementation dependency, so an app resolves the
 * runtime transitively and never compiles against `app.rive` types: this file is the only place the
 * vendor API is named. The runtime's own Compose entry point draws into a `TextureView`, which is
 * why the surface is a composable call instead of an `AndroidView` wrapper.
 *
 * Loading is the runtime's state machine, not ours: `rememberRiveWorkerOrNull` may report that the
 * worker could not start, `rememberRiveFile` holds the file as loading, error, or success, and each
 * later step (artboard, state machine, view model instance) reports the same three states. The
 * controller is attached only once the runtime can accept writes, so a screen's queued writes land
 * on a live file, and a failure becomes [WeftRiveState.Error] instead of a crash.
 */
@Composable
internal actual fun WeftRivePlatformSurface(
    controller: WeftRiveController,
    config: WeftRiveConfig,
    modifier: Modifier,
) {
    val workerError = remember { mutableStateOf<Throwable?>(null) }
    val worker = rememberRiveWorkerOrNull(errorState = workerError)
    val state by controller.state.collectAsState()

    if (worker == null) {
        LaunchedEffect(workerError.value) {
            controller.transitionTo(
                WeftRiveState.Error(
                    workerError.value?.message ?: "The Rive worker could not start on this device.",
                ),
            )
        }
        WeftRiveUnsupportedSurface(controller = controller, modifier = modifier)
        return
    }

    val fileResult = rememberRiveFile(
        source = RiveFileSource.Bytes(controller.documentBytes),
        riveWorker = worker,
    )
    if (fileResult is RiveResult.Error) {
        LaunchedEffect(fileResult) {
            controller.transitionTo(
                WeftRiveState.Error(fileResult.throwable.message ?: "The Rive file could not be loaded."),
            )
        }
    }
    val file = fileResult.successOrNull()

    Box(modifier) {
        if (file != null) {
            WeftRiveLoaded(controller = controller, config = config, file = file)
        }
        if (state is WeftRiveState.Error) {
            WeftRiveUnsupportedSurface(controller = controller, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * The drawing half of the Android surface, split out so the runtime's results are read in a
 * composable that only exists once the file is live.
 */
@Composable
private fun WeftRiveLoaded(
    controller: WeftRiveController,
    config: WeftRiveConfig,
    file: RiveFile,
) {
    val artboardResult = rememberArtboardResult(file, controller.artboard)
    if (artboardResult is RiveResult.Error) {
        LaunchedEffect(artboardResult) {
            controller.transitionTo(
                WeftRiveState.Error(
                    artboardResult.throwable.message
                        ?: "The artboard '${controller.artboard ?: "default"}' could not be created.",
                ),
            )
        }
    }
    val artboard = artboardResult.successOrNull() ?: return

    val stateMachineResult = rememberStateMachineResult(artboard, controller.stateMachine)
    if (stateMachineResult is RiveResult.Error) {
        LaunchedEffect(stateMachineResult) {
            controller.transitionTo(
                WeftRiveState.Error(
                    stateMachineResult.throwable.message
                        ?: "The state machine '${controller.stateMachine ?: "default"}' could not be created.",
                ),
            )
        }
    }
    // `null` asks the runtime for the artboard's authored default instance, which is what a file with
    // data binding exposes to a property path such as "progress".
    val instanceResult = rememberViewModelInstanceResult(file)
    val instance = instanceResult.successOrNull()
    val stateMachine = stateMachineResult.successOrNull()
    val playing by controller.isPlaying.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(controller, instance) {
        controller.attach(AndroidRiveBinding(scope = scope, instance = instance, controller = controller))
        controller.transitionTo(WeftRiveState.Ready)
    }

    Rive(
        file = file,
        modifier = Modifier.fillMaxSize(),
        playing = playing,
        artboard = artboard,
        stateMachine = stateMachine,
        viewModelInstance = instance,
        fit = config.fit.toRiveFit(config.alignment),
        // The surface is a transparent layer over whatever the screen draws behind it, so a Compose
        // background, gradient, or image shows through the parts of the artboard a file leaves empty.
        backgroundColor = TRANSPARENT,
        pointerInputMode = config.touch.toPointerInputMode(),
    )
}

/**
 * Forwards the controller's writes to one loaded view model instance.
 *
 * The runtime owns the file, artboard, and instance lifetimes (`rememberRiveFile` closes its file
 * when the surface leaves the composition), so this binding only addresses properties by path and
 * stops observing when the composition that created its scope goes away.
 */
private class AndroidRiveBinding(
    private val scope: CoroutineScope,
    private val instance: ViewModelInstance?,
    private val controller: WeftRiveController,
) : WeftRiveBinding {
    private val observed = mutableSetOf<String>()

    override fun play() {
        // The surface passes `controller.isPlaying` to the runtime's `playing` parameter, so the
        // controller already moved the runtime; repeating it here would fight the recomposition.
    }

    override fun pause() {
        // See play(): playback follows `controller.isPlaying`.
    }

    override fun reset() {
        // app.rive:rive-android has no per-instance reset: a file restarts by re-applying its data
        // binding values, which the caller does with the setters, or by recreating the surface.
    }

    override fun setBoolean(path: String, value: Boolean) {
        instance?.setBoolean(path, value)
    }

    override fun setNumber(path: String, value: Float) {
        instance?.setNumber(path, value)
    }

    override fun setString(path: String, value: String) {
        instance?.setString(path, value)
    }

    override fun setEnum(path: String, value: String) {
        instance?.setEnum(path, value)
    }

    override fun fireTrigger(path: String) {
        instance?.fireTrigger(path)
    }

    override fun observeNumber(path: String) {
        val current = instance ?: return
        if (!observed.add(path)) return
        scope.launch {
            current.getNumberFlow(path).collect { value -> controller.publishNumber(path, value) }
        }
    }
}

/** Transparent background, so the screen behind the surface shows through an empty artboard. */
private const val TRANSPARENT: Int = 0x00000000

/** The one success value a runtime result holds, or `null` while it loads and after it fails. */
@Suppress("UNCHECKED_CAST")
private fun <T> RiveResult<T>.successOrNull(): T? = (this as? RiveResult.Success<T>)?.value

/** Maps the fit and its alignment to the runtime's sealed layout description. */
private fun WeftRiveFit.toRiveFit(alignment: WeftRiveAlignment): RiveFit {
    val riveAlignment = alignment.toRiveAlignment()
    return when (this) {
        // `Fill` ignores the alignment the runtime would otherwise apply.
        WeftRiveFit.Fill -> RiveFit.Fill
        WeftRiveFit.Contain -> RiveFit.Contain(riveAlignment)
        WeftRiveFit.Cover -> RiveFit.Cover(riveAlignment)
        WeftRiveFit.FitWidth -> RiveFit.FitWidth(riveAlignment)
        WeftRiveFit.FitHeight -> RiveFit.FitHeight(riveAlignment)
        WeftRiveFit.None -> RiveFit.None(riveAlignment)
        WeftRiveFit.ScaleDown -> RiveFit.ScaleDown(riveAlignment)
    }
}

/** Maps the artboard placement to the runtime's alignment enum. */
private fun WeftRiveAlignment.toRiveAlignment(): RiveAlignment =
    when (this) {
        WeftRiveAlignment.Center -> RiveAlignment.Center
        WeftRiveAlignment.TopLeft -> RiveAlignment.TopLeft
        WeftRiveAlignment.TopCenter -> RiveAlignment.TopCenter
        WeftRiveAlignment.TopRight -> RiveAlignment.TopRight
        WeftRiveAlignment.CenterLeft -> RiveAlignment.CenterLeft
        WeftRiveAlignment.CenterRight -> RiveAlignment.CenterRight
        WeftRiveAlignment.BottomLeft -> RiveAlignment.BottomLeft
        WeftRiveAlignment.BottomCenter -> RiveAlignment.BottomCenter
        WeftRiveAlignment.BottomRight -> RiveAlignment.BottomRight
    }

/** Maps which touches the artboard receives to the runtime's pointer-input mode. */
private fun WeftRiveTouch.toPointerInputMode(): RivePointerInputMode =
    when (this) {
        WeftRiveTouch.Rive -> RivePointerInputMode.Consume
        WeftRiveTouch.Shared -> RivePointerInputMode.Observe
        WeftRiveTouch.Passthrough -> RivePointerInputMode.PassThrough
    }
