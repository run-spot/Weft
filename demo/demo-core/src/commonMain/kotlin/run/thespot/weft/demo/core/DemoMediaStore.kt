package run.thespot.weft.demo.core

import androidx.compose.runtime.mutableStateListOf
import org.koin.core.annotation.Single
import run.thespot.weft.media.WeftPickedImage

/**
 * The images the media tour last produced, kept as app state.
 *
 * The picker launcher hands its images to the screen that started it, so a screen that leaves the
 * composition would lose them. The demo keeps what an app would upload or export here instead, at
 * app level, where a later screen can read it without naming the media demo - the same reason
 * [DemoSession] lives above the navigation host.
 *
 * The store is memory only: it holds the encoded bytes the library produced, keeps at most
 * [MaxImages] of them newest first, writes nothing on its own, and uploads nothing. It is not a
 * cache of the photo library. The bytes stay in memory so a screen can still read them back - the
 * media page exports them through [DemoMediaExporter] when a run has to compare the file itself.
 */
@Single
public class DemoMediaStore {
    private val mutableAssets = mutableStateListOf<WeftPickedImage>()

    /** The kept images, newest first; at most [MaxImages]. */
    public val assets: List<WeftPickedImage>
        get() = mutableAssets

    /**
     * Keeps [images] at the front of the list and drops the oldest beyond [MaxImages].
     *
     * @return how many images the store holds afterwards.
     */
    public fun keep(images: List<WeftPickedImage>): Int {
        images.forEach { image -> mutableAssets.add(0, image) }
        while (mutableAssets.size > MaxImages) {
            mutableAssets.removeAt(mutableAssets.lastIndex)
        }
        return mutableAssets.size
    }

    /** The encoded size of every kept image, which the app-state card shows as one figure. */
    public val totalBytes: Long
        get() = mutableAssets.sumOf { image -> image.sizeBytes }

    /** Drops every kept image. */
    public fun clear() {
        mutableAssets.clear()
    }

    /** How many images the store keeps; the media page states the same number. */
    public companion object {
        /** The number of images the store keeps, newest first. */
        public const val MaxImages: Int = 3
    }
}
