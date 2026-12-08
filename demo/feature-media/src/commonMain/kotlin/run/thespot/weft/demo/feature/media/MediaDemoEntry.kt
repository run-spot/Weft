package run.thespot.weft.demo.feature.media

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoMediaStore
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the media tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class MediaDemoEntry(
    private val store: DemoMediaStore,
) : WeftDemoEntry {
    override val id: String = "media"

    override val title: String = "Media"

    override val subtitle: String =
        "The system photo picker and camera through weft-media, resized and re-encoded before the app sees them."

    override val badge: String = "MEDIA"

    override val order: Int = 80

    @Composable
    override fun Content(onBack: () -> Unit) {
        MediaDemoScreen(store = store, onBack = onBack)
    }
}
