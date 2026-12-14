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

@Suppress("MUST_BE_INITIALIZED")
internal class HomeView: View, MutableStruct {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal var openLibrary: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var openStream: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    private val isStreaming: Boolean
        get() {
            return player.current?.isStreaming == true
        }

    private var showForYou: Boolean
        get() = _showForYou.wrappedValue
        set(newValue) {
            _showForYou.wrappedValue = newValue
        }
    private var _showForYou: skip.ui.State<Boolean>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 8.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            DeckSectionTitle(text = "SIGNAL // DECK").Compose(composectx)
                            SignalDeckCard(player = player).Compose(composectx)

                            NowPlayingCard(player = player).Compose(composectx)

                            DeckSectionTitle(text = "SOURCE")
                                .padding(Edge.Set.top, 0.0).Compose(composectx)

                            HStack(spacing = 10.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    sourcePill(title = "STREAM", active = isStreaming) { -> openStream() }.Compose(composectx)
                                    sourcePill(title = "LIBRARY", active = !isStreaming) { -> openLibrary() }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "STREAM は検索タブの YouTube、LIBRARY はローカルの音源を開きます。"))
                                .font(Font.system(size = 10.0))
                                .foregroundColor(Theme.tertiaryText)
                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)

                            sourcePill(title = "FOR YOU", active = true) { -> showForYou = true }.Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "再生履歴からおすすめプレイリストを生成します。"))
                                .font(Font.system(size = 10.0))
                                .foregroundColor(Theme.tertiaryText)
                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.top, 0.0)
                    .padding(Edge.Set.bottom, 10.0)
                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .sheet(isPresented = Binding({ _showForYou.wrappedValue }, { it -> _showForYou.wrappedValue = it })) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ForYouView(player = player, onClose = { -> showForYou = false }).Compose(composectx)
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedshowForYou by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_showForYou) }
        _showForYou = rememberedshowForYou

        return super.Evaluate(context, options)
    }

    private fun sourcePill(title: String, active: Boolean, action: () -> Unit): View {
        // ZStack composition: Text.frame(...).background(Capsule) does not
        // render the capsule in SkipUI's Compose backend, while shapes filled
        // inside a ZStack do.
        return ZStack { ->
            ComposeBuilder { composectx: ComposeContext ->
                Capsule().fill(Theme.accent.opacity(if (active) 1.0 else 0.55)).Compose(composectx)
                Text(title)
                    .font(Font.system(size = 15.0, weight = Font.Weight.bold))
                    .foregroundColor(Color.black.opacity(if (active) 0.92 else 0.55)).Compose(composectx)
                ComposeResult.ok
            }
        }
        .frame(height = 46.0)
        .frame(maxWidth = Double.infinity)
        .onTapGesture { _ -> action() }
    }


    private constructor(player: PlayerModel, openLibrary: () -> Unit, openStream: () -> Unit, showForYou: Boolean = false, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this.openLibrary = openLibrary
        this.openStream = openStream
        this._showForYou = skip.ui.State(showForYou)
    }

    constructor(player: PlayerModel, openLibrary: () -> Unit, openStream: () -> Unit): this(player = player, openLibrary = openLibrary, openStream = openStream, privatep = null) {
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = HomeView(player, openLibrary, openStream, showForYou)
}

// MARK: - Signal deck

internal class SignalDeckCard: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ShellCard { ->
                ComposeBuilder { composectx: ComposeContext ->
                    linvokeComposable l@{
                        val matchtarget_0 = player.current
                        if (matchtarget_0 != null) {
                            val track = matchtarget_0
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    FieldLabel(text = "SIGNAL PATH").Compose(composectx)
                                    Spacer().Compose(composectx)
                                    Text(if (player.isPlaying) "PLAYING" else "PAUSED")
                                        .font(Font.system(size = 10.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                        .tracking(0.8)
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            HStack(spacing = 14.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    MetricCell(value = track.format, label = "FORMAT").Compose(composectx)
                                    MetricCell(value = track.bitDepthText, label = "BIT DEPTH").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .padding(Edge.Set.top, 7.0).Compose(composectx)

                            HStack(spacing = 14.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    MetricCell(value = track.sampleRateText, label = "SAMPLE RATE").Compose(composectx)
                                    MetricCell(value = track.bitrateText, label = "BITRATE").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }
                            .padding(Edge.Set.top, 7.0).Compose(composectx)

                            Rectangle()
                                .fill(Theme.hairline)
                                .frame(height = 1.0)
                                .padding(Edge.Set.vertical, 9.0).Compose(composectx)

                            VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(player.outputTitle)
                                        .font(Font.system(size = 24.0, weight = Font.Weight.bold))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    FieldLabel(text = "OUTPUT").Compose(composectx)
                                    HStack(spacing = 8.0) { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(player.outputRateText)
                                                .font(Font.system(size = 13.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                                                .foregroundColor(Theme.secondaryText).Compose(composectx)
                                            Spacer(minLength = 6.0).Compose(composectx)
                                            VerdictChip(source = track.sampleRate, actual = player.outputSampleRate, processed = player.dspEnabled, streaming = track.isStreaming).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }
                                    .padding(Edge.Set.top, 3.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            Rectangle()
                                .fill(Theme.hairline)
                                .frame(height = 1.0)
                                .padding(Edge.Set.vertical, 9.0).Compose(composectx)

                            VStack(spacing = 5.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    InfoRow(label = "AI RESTORATION", value = player.aiStatusLabel, valueColor = if (player.aiRestorationStatus == AIRestorationStatus.active) Theme.warn else Color.white).Compose(composectx)
                                    InfoRow(label = "EQUALIZER", value = player.eqStatusLabel, valueColor = if (player.eqApplied) Theme.warn else Color.white).Compose(composectx)
                                    InfoRow(label = "AUDIO ENGINE", value = if (player.usesPlayerItemPlayback) "AVPLAYER" else (if (player.eqApplied) "EQ" else "DIRECT")).Compose(composectx)
                                    InfoRow(label = "VOLUME", value = "SYSTEM").Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                        } else {
                            HStack { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    FieldLabel(text = "SIGNAL PATH").Compose(composectx)
                                    Spacer().Compose(composectx)
                                    Text(if (player.isLoadingLibrary) "SCANNING" else "NO SOURCE")
                                        .font(Font.system(size = 10.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                        .tracking(0.8)
                                        .foregroundColor(Theme.secondaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            Text(if (player.isLoadingLibrary) "ライブラリを読み込み中…" else "音源がありません")
                                .font(Font.system(size = 20.0, weight = Font.Weight.bold))
                                .foregroundColor(Color.white)
                                .padding(Edge.Set.top, 12.0).Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "ライブラリタブの「音楽を追加」から FLAC / WAV / ALAC / AAC / MP3 を取り込めます。"))
                                .font(Font.system(size = 11.0))
                                .foregroundColor(Theme.secondaryText)
                                .fixedSize(horizontal = false, vertical = true)
                                .padding(Edge.Set.top, 4.0).Compose(composectx)

                            Rectangle()
                                .fill(Theme.hairline)
                                .frame(height = 1.0)
                                .padding(Edge.Set.vertical, 9.0).Compose(composectx)

                            VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(player.outputTitle)
                                        .font(Font.system(size = 24.0, weight = Font.Weight.bold))
                                        .foregroundColor(Color.white).Compose(composectx)
                                    FieldLabel(text = "OUTPUT").Compose(composectx)
                                    Text(player.outputRateText)
                                        .font(Font.system(size = 13.0, weight = Font.Weight.medium, design = Font.Design.monospaced))
                                        .foregroundColor(Theme.secondaryText)
                                        .padding(Edge.Set.top, 3.0).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                        }
                    }
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(player: PlayerModel) {
        this._player = skip.ui.Bindable(player)
    }
}

@Suppress("MUST_BE_INITIALIZED")
internal class VerdictChip: View, MutableStruct {
    internal val source: Double
    internal val actual: Double
    internal val processed: Boolean
    internal var streaming: Boolean
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    private val verdict: PathVerdict
        get() {
            // AI or EQ changes samples, so PROCESSED is more specific than the
            // streaming decode path. Without processing, network audio is still
            // never bit-perfect because AVPlayer decodes and mixes it.
            if (processed) {
                return PathVerdict.processed
            }
            if (streaming) {
                return PathVerdict.resampled
            }
            return PathVerdict.evaluate(source = source, actual = actual, processing = false)
        }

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
                .font(Font.system(size = 9.0, weight = Font.Weight.heavy, design = Font.Design.monospaced))
                .tracking(0.6)
                .foregroundColor(color)
                .padding(Edge.Set.horizontal, 8.0)
                .padding(Edge.Set.vertical, 4.0)
                .background(Capsule().fill(color.opacity(0.12)))
                .overlay(Capsule().stroke(color.opacity(0.45), lineWidth = 1.0)).Compose(composectx)
        }
    }

    constructor(source: Double, actual: Double, processed: Boolean, streaming: Boolean = false) {
        this.source = source
        this.actual = actual
        this.processed = processed
        this.streaming = streaming
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = VerdictChip(source, actual, processed, streaming)
}

// MARK: - Now playing card

internal class NowPlayingCard: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ShellCard { ->
                ComposeBuilder { composectx: ComposeContext ->
                    linvokeComposable l@{
                        val matchtarget_1 = player.current
                        if (matchtarget_1 != null) {
                            val track = matchtarget_1
                            FieldLabel(text = "NOW PLAYING").Compose(composectx)

                            Text(track.title)
                                .font(Font.system(size = 24.0, weight = Font.Weight.bold))
                                .foregroundColor(Color.white)
                                .lineLimit(2)
                                .minimumScaleFactor(0.7)
                                .padding(Edge.Set.top, 8.0).Compose(composectx)

                            Text(track.artist)
                                .font(Font.system(size = 15.0))
                                .foregroundColor(Theme.secondaryText)
                                .lineLimit(1)
                                .padding(Edge.Set.top, 1.0).Compose(composectx)

                            Rectangle()
                                .fill(Theme.hairline)
                                .frame(height = 1.0)
                                .padding(Edge.Set.vertical, 11.0).Compose(composectx)

                            HStack(spacing = 0.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Spacer().Compose(composectx)
                                    TransportButton(system = "backward.end.fill", size = 20.0) { -> player.previous() }.Compose(composectx)
                                    Spacer().Compose(composectx)
                                    PlayPauseCircle(player = player, diameter = 62.0).Compose(composectx)
                                    Spacer().Compose(composectx)
                                    TransportButton(system = "forward.end.fill", size = 20.0) { -> player.next() }.Compose(composectx)
                                    Spacer().Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                        } else {
                            FieldLabel(text = "NOW PLAYING").Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "—"))
                                .font(Font.system(size = 24.0, weight = Font.Weight.bold))
                                .foregroundColor(Theme.tertiaryText)
                                .padding(Edge.Set.top, 8.0).Compose(composectx)

                            Text(LocalizedStringKey(stringLiteral = "再生できる曲がありません"))
                                .font(Font.system(size = 13.0))
                                .foregroundColor(Theme.secondaryText)
                                .padding(Edge.Set.top, 1.0)
                                .padding(Edge.Set.bottom, 10.0).Compose(composectx)
                        }
                    }
                    ComposeResult.ok
                }
            }.Compose(composectx)
        }
    }

    constructor(player: PlayerModel) {
        this._player = skip.ui.Bindable(player)
    }
}

@Suppress("MUST_BE_INITIALIZED")
internal class TransportButton: View, MutableStruct {
    internal val system: String
    internal var size: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }
    internal var action: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Button(action = action) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Image(systemName = system)
                        .font(Font.system(size = size, weight = Font.Weight.semibold))
                        .foregroundColor(Color.white)
                        .frame(width = 44.0, height = 44.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
        }
    }

    constructor(system: String, size: Double = 18.0, action: () -> Unit) {
        this.system = system
        this.size = size
        this.action = action
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = TransportButton(system, size, action)
}

@Suppress("MUST_BE_INITIALIZED")
internal class PlayPauseCircle: View, MutableStruct {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal var diameter: Double
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            Button(action = { -> player.togglePlay() }, label = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    ZStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Circle()
                                .fill(Theme.accent)
                                .overlay(Circle().stroke(Color.white.opacity(0.55), lineWidth = 1.0)).Compose(composectx)
                            Image(systemName = if (player.isPlaying) "pause.fill" else "play.fill")
                                .font(Font.system(size = diameter * 0.34, weight = Font.Weight.bold))
                                .foregroundColor(Color.black)
                                .offset(x = if (player.isPlaying) 0.0 else diameter * 0.02).Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .frame(width = diameter, height = diameter).Compose(composectx)
                    ComposeResult.ok
                }
            })
            .buttonStyle(PlainButtonStyle.plain).Compose(composectx)
        }
    }

    constructor(player: PlayerModel, diameter: Double = 66.0) {
        this._player = skip.ui.Bindable(player)
        this.diameter = diameter
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = PlayPauseCircle(player, diameter)
}
