package ussbapkit.module

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import skip.lib.*
import skip.lib.Array

import skip.ui.*
import skip.foundation.*
import skip.model.*

// MARK: - Artwork
@Suppress("MUST_BE_INITIALIZED")
internal class ArtworkView: View, MutableStruct {
    internal val track: Track
    internal var size: Double? = null
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var corner: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            GeometryReader { geo ->
                ComposeBuilder { composectx: ComposeContext ->
                    val side = min(geo.size.width, geo.size.height)
                    val pixel = max(64.0, (size ?: side))

                    ZStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            linvokeComposable l@{
                                val matchtarget_0 = ArtworkCacheShared.image(for_ = track, maxPixel = pixel)
                                if (matchtarget_0 != null) {
                                    val image = matchtarget_0
                                    return@l Image(uiImage = image)
                                        .resizable()
                                        .aspectRatio(contentMode = ContentMode.fill)
                                        .frame(width = geo.size.width, height = geo.size.height)
                                        .clipped().Compose(composectx)
                                } else {
                                    LinearGradient(colors = arrayOf(
                                        Color(hue = track.artworkHue, saturation = 0.18, brightness = 0.94),
                                        Color(hue = track.artworkHue + 0.05, saturation = 0.34, brightness = 0.56)
                                    ), startPoint = UnitPoint.topLeading, endPoint = UnitPoint.bottomTrailing).Compose(composectx)

                                    Circle()
                                        .fill(Color.black.opacity(0.18))
                                        .frame(width = side * 0.46).Compose(composectx)

                                    Circle()
                                        .stroke(Color.white.opacity(0.28), lineWidth = max(1.0, side * 0.012))
                                        .frame(width = side * 0.31).Compose(composectx)

                                    Circle()
                                        .fill(Color.black.opacity(0.72))
                                        .frame(width = side * 0.10).Compose(composectx)

                                    Text(track.initial)
                                        .font(Font.system(size = side * 0.14, weight = Font.Weight.bold, design = Font.Design.serif))
                                        .foregroundColor(Color.white.opacity(0.92)).Compose(composectx)
                                }
                            }
                            ComposeResult.ok
                        }
                    }
                    .frame(width = geo.size.width, height = geo.size.height).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .aspectRatio(1.0, contentMode = ContentMode.fit)
            .frame(width = size, height = size)
            .clipShape(RoundedRectangle(cornerRadius = corner, style = RoundedCornerStyle.continuous)).Compose(composectx)
        }
    }

    constructor(track: Track, size: Double? = null, corner: Double = 3.0) {
        this.track = track.sref()
        this.size = size
        this.corner = corner
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = ArtworkView(track, size, corner)
}

/// Artwork cache backed by the host platform. The Kotlin side decodes and
/// downsamples `track.artworkData` with a bounded LRU cache.
open class ArtworkCache {

    constructor() {
    }

    open fun image(for_: Track, maxPixel: Double): UIImage? {
        val track = for_
        return null
    }

    @androidx.annotation.Keep
    companion object: CompanionClass() {
        override val shared = ArtworkCache()
    }
    open class CompanionClass {
        open val shared
            get() = ArtworkCache.shared
    }
}

/// The host replaces this object at startup.
var ArtworkCacheShared: ArtworkCache = ArtworkCache()
