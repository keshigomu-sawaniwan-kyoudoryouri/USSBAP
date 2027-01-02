package ussbapkit.module

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import skip.lib.*

import skip.ui.*
import skip.foundation.*
import skip.model.*

internal enum class Theme {
    ;

    @androidx.annotation.Keep
    companion object {
        internal val background = Color(red = 0.035, green = 0.043, blue = 0.055)
        internal val panel = Color(red = 0.055, green = 0.065, blue = 0.080)
        internal val card = Color(red = 0.070, green = 0.082, blue = 0.100)
        internal val cardElevated = Color(red = 0.095, green = 0.110, blue = 0.132)
        internal val tabBar = Color(red = 0.040, green = 0.048, blue = 0.060)
        internal val tabPill = Color(red = 0.130, green = 0.160, blue = 0.195)
        internal val stroke = Color.white.opacity(0.09)
        internal val hairline = Color.white.opacity(0.10)
        internal val trackArtworkSize: Double = 44.0
        internal val trackArtworkCorner: Double = 6.0
        internal val trackRowSpacing: Double = 12.0
        internal val accent = Color(red = 0.16, green = 0.84, blue = 1.00)
        internal val warn = Color(red = 1.00, green = 0.72, blue = 0.30)
        internal val alert = Color(red = 1.00, green = 0.45, blue = 0.45)
        internal val secondaryText = Color.white.opacity(0.72)
        internal val tertiaryText = Color.white.opacity(0.55)
    }
}

internal class SectionLabel: View {
    internal val text: String

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Text(text)
                .font(Font.system(size = 11.0, weight = Font.Weight.semibold, design = Font.Design.monospaced))
                .tracking(2.5)
                .foregroundColor(Theme.secondaryText)
                .frame(maxWidth = Double.infinity, alignment = Alignment.leading)
                .padding(Edge.Set.top, 8.0).Compose(composectx)
        }
    }

    constructor(text: String) {
        this.text = text
    }
}

@Suppress("MUST_BE_INITIALIZED")
internal class DeckCard<Content>: View, MutableStruct where Content: View {
    internal var content: Content
        get() = field.sref({ this.content = it })
        set(newValue) {
            @Suppress("NAME_SHADOWING") val newValue = newValue.sref()
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            VStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    content.Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(14.0)
            .background(RoundedRectangle(cornerRadius = 14.0, style = RoundedCornerStyle.continuous)
                .fill(Theme.card))
            .overlay(RoundedRectangle(cornerRadius = 14.0, style = RoundedCornerStyle.continuous)
                .stroke(Theme.stroke, lineWidth = 1.0)).Compose(composectx)
        }
    }

    constructor(content: () -> Content) {
        this.content = content()
    }

    private constructor(copy: MutableStruct) {
        @Suppress("NAME_SHADOWING", "UNCHECKED_CAST") val copy = copy as DeckCard<Content>
        this.content = copy.content
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = DeckCard<Content>(this as MutableStruct)
}

@Suppress("MUST_BE_INITIALIZED")
internal class DeckRow: View, MutableStruct {
    internal val label: String
    internal val value: String
    internal var accent: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var valueColor: Color? = null
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(alignment = VerticalAlignment.firstTextBaseline, spacing = 8.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(label)
                        .font(Font.system(size = 10.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                        .tracking(1.0)
                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                    Spacer(minLength = 8.0).Compose(composectx)
                    Text(value)
                        .font(Font.system(size = if (accent) 15.0 else 13.0, weight = if (accent) Font.Weight.bold else Font.Weight.medium, design = Font.Design.monospaced))
                        .foregroundColor(valueColor ?: (if (accent) Theme.accent else Color.white))
                        .multilineTextAlignment(TextAlignment.trailing).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(label: String, value: String, accent: Boolean = false, valueColor: Color? = null) {
        this.label = label
        this.value = value
        this.accent = accent
        this.valueColor = valueColor
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = DeckRow(label, value, accent, valueColor)
}

internal class VerdictBadge: View {
    internal val verdict: PathVerdict

    private val color: Color
        get() {
            when (verdict) {
                PathVerdict.passthroughCandidate -> return Theme.accent
                PathVerdict.resampled -> return Theme.warn
                PathVerdict.processed -> return Color(red = 0.72, green = 0.66, blue = 1.0)
                PathVerdict.unknown -> return Theme.secondaryText
            }
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Text(verdict.label)
                .font(Font.system(size = 11.0, weight = Font.Weight.heavy, design = Font.Design.monospaced))
                .tracking(1.2)
                .foregroundColor(color)
                .padding(Edge.Set.horizontal, 10.0)
                .padding(Edge.Set.vertical, 6.0)
                .background(Capsule().fill(color.opacity(0.12)))
                .overlay(Capsule().stroke(color.opacity(0.45), lineWidth = 1.0)).Compose(composectx)
        }
    }

    constructor(verdict: PathVerdict) {
        this.verdict = verdict
    }
}

@Suppress("MUST_BE_INITIALIZED")
internal class DeckButtonStyle: ButtonStyle, MutableStruct {
    internal var prominent: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var tint: Color
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun makeBody(configuration: ButtonStyleConfiguration): View {
        // ZStack composition: Text.frame(...).background(RoundedRectangle)
        // does not render the shape in SkipUI's Compose backend.
        return ZStack { ->
            ComposeBuilder { composectx: ComposeContext ->
                RoundedRectangle(cornerRadius = 9.0, style = RoundedCornerStyle.continuous)
                    .fill(if (prominent) tint else tint.opacity(0.10)).Compose(composectx)
                configuration.label
                    .font(Font.system(size = 12.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                    .tracking(1.0)
                    .foregroundColor(if (prominent) Color.black else tint)
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.vertical, 9.0).Compose(composectx)
                ComposeResult.ok
            }
        }
        .frame(maxWidth = Double.infinity)
        .overlay(RoundedRectangle(cornerRadius = 9.0, style = RoundedCornerStyle.continuous)
            .stroke(tint.opacity(0.5), lineWidth = if (prominent) 0.0 else 1.0))
        .opacity(if (configuration.isPressed) 0.6 else 1.0)
    }

    constructor(prominent: Boolean = false, tint: Color = Theme.accent) {
        this.prominent = prominent
        this.tint = tint
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = DeckButtonStyle(prominent, tint)
}

/// Shared hierarchy for tracks in search, library, playlists and the queue.
@Suppress("MUST_BE_INITIALIZED")
internal class TrackRowLabels: View, MutableStruct {
    internal val title: String
    internal val detail: String
    internal var current: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var titleLines: Int
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(title)
                        .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                        .foregroundColor(if (current) Theme.accent else Color.white)
                        .lineLimit(titleLines).Compose(composectx)
                    Text(detail)
                        .font(Font.system(size = 12.0))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .frame(maxWidth = Double.infinity, alignment = Alignment.leading).Compose(composectx)
        }
    }

    constructor(title: String, detail: String, current: Boolean = false, titleLines: Int = 1) {
        this.title = title
        this.detail = detail
        this.current = current
        this.titleLines = titleLines
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = TrackRowLabels(title, detail, current, titleLines)
}
