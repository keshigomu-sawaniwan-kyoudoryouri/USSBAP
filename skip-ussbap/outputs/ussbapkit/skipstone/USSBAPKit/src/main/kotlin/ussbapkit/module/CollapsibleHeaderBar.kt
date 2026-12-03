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

/// Scroll offset of the content inside a `ScrollView`, reported in the
/// global coordinate space (SkipUI resolves only global frames).
@androidx.annotation.Keep
internal class ScrollOffsetPreferenceKey: PreferenceKey<Double> {

    @androidx.annotation.Keep
    companion object: PreferenceKeyCompanion<Double> {
        override var defaultValue: Double = 0.0

        override fun reduce(value: InOut<Double>, nextValue: () -> Double) {
            value.value = nextValue()
        }
    }
}

/// Hides the bar while the content scrolls down and brings it back on an
/// upward scroll (or when the content is back at the top).
private class CollapsibleBarModifier: ViewModifier {
    internal var isHidden: Boolean
        get() = _isHidden.wrappedValue
        set(newValue) {
            _isHidden.wrappedValue = newValue
        }
    internal var _isHidden: Binding<Boolean>
    private var lastOffset: Double
        get() = _lastOffset.wrappedValue
        set(newValue) {
            _lastOffset.wrappedValue = newValue
        }
    private var _lastOffset: skip.ui.State<Double>
    private var baseOffset: Double?
        get() = _baseOffset.wrappedValue
        set(newValue) {
            _baseOffset.wrappedValue = newValue
        }
    private var _baseOffset: skip.ui.State<Double?> = skip.ui.State(null)

    override fun body(content: View): View {
        return ComposeBuilder { composectx: ComposeContext ->
            content.onPreferenceChange(ScrollOffsetPreferenceKey::class) { minY ->
                if (baseOffset == null) {
                    baseOffset = minY
                }
                val offset = (minY - (baseOffset ?: minY)).sref()
                val delta = (offset - lastOffset).sref()
                lastOffset = offset

                if (offset > -2) {
                    setHidden(false)
                } else if ((delta < -6) && (offset < -28)) {
                    setHidden(true)
                } else if (delta > 6) {
                    setHidden(false)
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(content: View, context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedlastOffset by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Double>, Any>) { mutableStateOf(_lastOffset) }
        _lastOffset = rememberedlastOffset

        val rememberedbaseOffset by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Double?>, Any>) { mutableStateOf(_baseOffset) }
        _baseOffset = rememberedbaseOffset

        return super.Evaluate(content, context, options)
    }

    private fun setHidden(hidden: Boolean) {
        if (hidden == isHidden) {
            return
        }
        withAnimation(Animation.easeOut(duration = 0.18)) { -> isHidden = hidden }
    }

    constructor(isHidden: Binding<Boolean>, lastOffset: Double = 0.0, baseOffset: Double? = null) {
        this._isHidden = isHidden
        this._lastOffset = skip.ui.State(lastOffset)
        this._baseOffset = skip.ui.State(baseOffset)
    }
}

fun View.observeScrollOffset(isHidden: Binding<Boolean>): View = modifier(CollapsibleBarModifier(isHidden = isHidden))

/// Back bar used by the drill-down screens. It stays pinned over the content
/// and slides away while scrolling down.
internal class CollapsibleBackBar: View {
    internal val backTitle: String
    internal val title: String
    internal val onBack: () -> Unit

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            HStack(spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = onBack) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack(spacing = 5.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Image(systemName = "chevron.left")
                                        .font(Font.system(size = 14.0, weight = Font.Weight.bold)).Compose(composectx)
                                    Text(backTitle)
                                        .font(Font.system(size = 13.0, weight = Font.Weight.semibold))
                                        .lineLimit(1).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .foregroundColor(Color.white)
                            .padding(Edge.Set.horizontal, 12.0)
                            .padding(Edge.Set.vertical, 7.0)
                            .background(Capsule().fill(Theme.cardElevated))
                            .overlay(Capsule().stroke(Theme.stroke, lineWidth = 1.0)).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Spacer(minLength = 6.0).Compose(composectx)

                    Text(title)
                        .font(Font.system(size = 11.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)
                        .truncationMode(Text.TruncationMode.middle).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 14.0)
            .padding(Edge.Set.vertical, 6.0)
            .frame(maxWidth = Double.infinity)
            .background(Theme.tabBar)
            .overlay(alignment = Alignment.bottom) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Rectangle()
                        .fill(Theme.hairline)
                        .frame(height = 1.0).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(backTitle: String, title: String, onBack: () -> Unit) {
        this.backTitle = backTitle
        this.title = title
        this.onBack = onBack
    }
}
