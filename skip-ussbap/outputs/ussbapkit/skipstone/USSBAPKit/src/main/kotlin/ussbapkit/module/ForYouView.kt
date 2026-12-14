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

/// "For You" recommendation screen (2-layer):
/// layer 1 builds radio mixes from the local listening history,
/// layer 2 (opt-in) reads the personalized YouTube Music home feed.
/// Results stay in memory only; saving into the playlist store is an
/// explicit user action.
///
/// Performance notes:
/// - results render inside a LazyVStack so off-screen cards are never built
/// - the view is shown inline in the Search tab (no sheet/modal stack)
@Suppress("MUST_BE_INITIALIZED")
internal class ForYouView: View, MutableStruct {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    internal var onClose: () -> Unit
        set(newValue) {
            willmutate()
            field = newValue
            didmutate()
        }

    private val genreChips: Array<String>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            LazyVStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(LocalizedStringKey(stringLiteral = "FOR YOU"))
                                .font(Font.system(size = 12.0, weight = Font.Weight.bold, design = Font.Design.monospaced))
                                .tracking(1.4)
                                .foregroundColor(Theme.accent).Compose(composectx)
                            Spacer().Compose(composectx)
                            Button(action = onClose) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "閉じる"))
                                        .font(Font.system(size = 12.0, weight = Font.Weight.bold))
                                        .foregroundColor(Theme.accent).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 6.0).Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "再生履歴からラジオを展開しておすすめを生成します。"))
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.secondaryText).Compose(composectx)

                    HStack(spacing = 7.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            modePill("僕のミックス", mode = "myMix").Compose(composectx)
                            modePill("この曲のラジオ", mode = "songRadio").Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    HStack(spacing = 7.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            modePill("新曲開拓", mode = "neverHeard").Compose(composectx)
                            modePill("おすすめ(アカウント)", mode = "personalized").Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)

                    if (player.isGeneratingRecommendations) {
                        generationProgress.Compose(composectx)
                    } else {
                        tagChipRow.Compose(composectx)
                    }

                    if (!player.recommendUseAccount) {
                        VStack(alignment = HorizontalAlignment.leading, spacing = 5.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(LocalizedStringKey(stringLiteral = "YouTubeにログインすると、Googleのおすすめから生成できるようになります。"))
                                    .font(Font.system(size = 10.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                                Button(action = { -> player.requestYouTubeLogin() }) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(LocalizedStringKey(stringLiteral = "YouTubeにログイン"))
                                            .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                            .foregroundColor(Theme.accent).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .padding(Edge.Set.top, 2.0).Compose(composectx)
                    }

                    player.recommendError?.let { error ->
                        Text(error)
                            .font(Font.system(size = 11.0))
                            .foregroundColor(Theme.alert)
                            .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                    }

                    if (!player.recommendResults.isEmpty) {
                        HStack { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(player.recommendResults.count)
                                    str.appendLiteral(" 曲")
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                    .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                Spacer().Compose(composectx)
                                compactButton("プレイリストに保存", prominent = true) { -> player.saveRecommendationPlaylist() }
                                    .frame(maxWidth = 160.0).Compose(composectx)
                                ComposeResult.ok
                            }
                        }
                        .padding(Edge.Set.top, 4.0).Compose(composectx)

                        // LazyVStack: only visible cards are composed. A plain
                        // VStack here composed all 40 cards at once and made the
                        // screen unusably heavy.
                        LazyVStack(alignment = HorizontalAlignment.leading, spacing = 8.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                ForEach(player.recommendResults) { video ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        recommendCard(video).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                    } else if (!player.isGeneratingRecommendations && (player.recommendError == null)) {
                        Text(LocalizedStringKey(stringLiteral = "モードを選んで生成を開始してください。"))
                            .font(Font.system(size = 11.0))
                            .foregroundColor(Theme.tertiaryText)
                            .padding(Edge.Set.top, 6.0).Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.horizontal, 14.0)
            .padding(Edge.Set.bottom, 10.0).Compose(composectx)
        }
    }

    private val generationProgress: View
        get() {
            return ShellCard(padding = 12.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    HStack(spacing = 8.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            ProgressView()
                                .tint(Theme.accent).Compose(composectx)
                            Text(player.recommendProgress ?: "生成中…")
                                .font(Font.system(size = 11.0))
                                .foregroundColor(Theme.secondaryText)
                                .fixedSize(horizontal = false, vertical = true).Compose(composectx)
                            Spacer().Compose(composectx)
                            Button(action = { -> player.cancelRecommendation() }) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Text(LocalizedStringKey(stringLiteral = "中断"))
                                        .font(Font.system(size = 11.0, weight = Font.Weight.bold))
                                        .foregroundColor(Theme.alert).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }.Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private val tagChipRow: View
        get() {
            return HStack(spacing = 7.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "タグ:"))
                        .font(Font.system(size = 11.0))
                        .foregroundColor(Theme.tertiaryText).Compose(composectx)
                    ScrollView(Axis.Set.horizontal, showsIndicators = false) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            HStack(spacing = 6.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    ForEach(genreChips, id = { it }) { chip ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Button(action = { -> player.generateRecommendations("tag:${chip}") }) { ->
                                                ComposeBuilder { composectx: ComposeContext ->
                                                    ZStack { ->
                                                        ComposeBuilder { composectx: ComposeContext ->
                                                            Capsule().fill(if (player.recommendMode == "tag:${chip}") Theme.accent else Theme.cardElevated).Compose(composectx)
                                                            Text(chip)
                                                                .font(Font.system(size = 11.0, weight = Font.Weight.semibold))
                                                                .foregroundColor(if (player.recommendMode == "tag:${chip}") Color.black else Color.white).Compose(composectx)
                                                            ComposeResult.ok
                                                        }
                                                    }
                                                    .frame(height = 26.0).Compose(composectx)
                                                    ComposeResult.ok
                                                }
                                            }
                                            .padding(Edge.Set.horizontal, 2.0).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    }.Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .frame(height = 30.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
        }

    private fun modePill(title: String, mode: String): View {
        // ZStack composition: SkipUI's Compose backend does not render
        // shapes attached via .background() on a Text; filled shapes inside
        // a ZStack do (same workaround as HomeView.sourcePill).
        return Button(action = { -> player.generateRecommendations(mode) }) { ->
            ComposeBuilder { composectx: ComposeContext ->
                ZStack { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Capsule().fill(if (player.recommendMode == mode) Theme.accent else Theme.cardElevated).Compose(composectx)
                        Text(title)
                            .font(Font.system(size = 13.0, weight = Font.Weight.bold))
                            .foregroundColor(if (player.recommendMode == mode) Color.black else Color.white).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .frame(height = 38.0)
                .frame(maxWidth = Double.infinity).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    private fun recommendCard(video: YouTubeVideo): View {
        return ShellCard(padding = 12.0) { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(alignment = VerticalAlignment.top, spacing = 11.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        thumbnail(video).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 4.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(video.title)
                                    .font(Font.system(size = 15.0, weight = Font.Weight.bold))
                                    .foregroundColor(Color.white)
                                    .lineLimit(2).Compose(composectx)

                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(video.channel)
                                    str.appendLiteral(" · ")
                                    str.appendInterpolation(video.durationText)
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1).Compose(composectx)

                                Text(LocalizedStringKey(stringLiteral = "YOUTUBE"))
                                    .font(Font.system(size = 9.0, design = Font.Design.monospaced))
                                    .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer(minLength = 0.0).Compose(composectx)
                        ComposeResult.ok
                    }
                }.Compose(composectx)

                val matchtarget_0 = player.downloadProgress[video.id]
                if (matchtarget_0 != null) {
                    val progress = matchtarget_0
                    ProgressView(value = progress)
                        .tint(Theme.accent)
                        .padding(Edge.Set.top, 10.0).Compose(composectx)
                } else {
                    player.downloadErrors[video.id]?.let { error ->
                        Text(error)
                            .font(Font.system(size = 10.0))
                            .foregroundColor(Theme.alert)
                            .fixedSize(horizontal = false, vertical = true)
                            .padding(Edge.Set.top, 8.0).Compose(composectx)
                    }

                    HStack(spacing = 7.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            compactButton("再生", prominent = true) { -> player.streamYouTube(video) }.Compose(composectx)
                            compactButton("ダウンロード") { -> player.downloadYouTube(video, autoplay = false) }.Compose(composectx)
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.top, 11.0).Compose(composectx)
                }
                ComposeResult.ok
            }
        }
    }

    private fun thumbnail(video: YouTubeVideo): View {
        return Group { ->
            ComposeBuilder { composectx: ComposeContext ->
                linvokeComposable l@{
                    val matchtarget_1 = video.thumbnailURL
                    if (matchtarget_1 != null) {
                        val text = matchtarget_1
                        val matchtarget_2 = (try { URL(string = text) } catch (_: NullReturnException) { null })
                        if (matchtarget_2 != null) {
                            val url = matchtarget_2
                            return@l AsyncImage(url = url, scale = 1.0, content = { image ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    image.resizable().aspectRatio(contentMode = ContentMode.fill).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }, placeholder = { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Rectangle().fill(Theme.cardElevated).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }).Compose(composectx)
                        } else {
                            return@l Rectangle().fill(Theme.cardElevated).Compose(composectx)
                        }
                    } else {
                        return@l Rectangle().fill(Theme.cardElevated).Compose(composectx)
                    }
                }
                ComposeResult.ok
            }
        }
        .frame(width = 108.0, height = 60.0)
        .clipShape(RoundedRectangle(cornerRadius = 4.0, style = RoundedCornerStyle.continuous))
    }

    private fun compactButton(title: String, prominent: Boolean = false, action: () -> Unit): View {
        return Button(action = action) { ->
            ComposeBuilder { composectx: ComposeContext ->
                ZStack { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Capsule().fill(if (prominent) Theme.accent else Theme.cardElevated).Compose(composectx)
                        Text(title)
                            .font(Font.system(size = 12.0, weight = Font.Weight.bold))
                            .foregroundColor(if (prominent) Color.black else Color.white).Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .frame(height = 34.0)
                .frame(maxWidth = Double.infinity).Compose(composectx)
                ComposeResult.ok
            }
        }
    }

    constructor(player: PlayerModel, onClose: () -> Unit) {
        this.genreChips = arrayOf(
            "J-Pop",
            "Pop",
            "Lofi",
            "Hip-Hop",
            "Rock",
            "Electronic",
            "Indie",
            "R&B",
            "Jazz",
            "Synthwave",
            "Metal",
            "Acoustic"
        )
        this._player = skip.ui.Bindable(player)
        this.onClose = onClose
    }

    private constructor(copy: MutableStruct) {
        @Suppress("NAME_SHADOWING", "UNCHECKED_CAST") val copy = copy as ForYouView
        this._player = skip.ui.Bindable(copy.player)
        this.onClose = copy.onClose
        this.genreChips = copy.genreChips
    }

    override var supdate: ((Any) -> Unit)? = null
    override var smutatingcount = 0
    override fun scopy(): MutableStruct = ForYouView(this as MutableStruct)
}
