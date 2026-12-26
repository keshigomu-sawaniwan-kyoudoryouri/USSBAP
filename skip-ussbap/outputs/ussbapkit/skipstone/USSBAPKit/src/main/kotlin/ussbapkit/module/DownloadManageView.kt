package ussbapkit.module

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import skip.lib.*
import skip.lib.Set

import skip.ui.*
import skip.foundation.*
import skip.model.*

// MARK: - Download management

/// Manage stored downloads: select entries and delete the protected files.
internal class DownloadManageView: View {
    internal var player: PlayerModel
        get() = _player.wrappedValue
        set(newValue) {
            _player.wrappedValue = newValue
        }
    internal var _player: skip.ui.Bindable<PlayerModel>
    private lateinit var dismiss: DismissAction

    private var selected: Set<String>
        get() = _selected.wrappedValue.sref({ this.selected = it })
        set(newValue) {
            _selected.wrappedValue = newValue.sref()
        }
    private var _selected: skip.ui.State<Set<String>>
    private var confirming: Boolean
        get() = _confirming.wrappedValue
        set(newValue) {
            _confirming.wrappedValue = newValue
        }
    private var _confirming: skip.ui.State<Boolean>

    override fun body(): View {
        return ComposeBuilder { composectx: ComposeContext ->
            ScrollView(showsIndicators = false) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    VStack(alignment = HorizontalAlignment.leading, spacing = 12.0) { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            header.Compose(composectx)
                            transferStatus.Compose(composectx)

                            HStack(spacing = 8.0) { ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    Button(action = { ->
                                        if (selected.count == player.downloadList.count) {
                                            selected.removeAll()
                                        } else {
                                            selected = Set(player.downloadList.map { it -> it.id })
                                        }
                                    }, label = { ->
                                        ComposeBuilder { composectx: ComposeContext ->
                                            Text(if (selected.count == player.downloadList.count && !player.downloadList.isEmpty) "全解除" else "全選択")
                                                .font(Font.system(size = 13.0, weight = Font.Weight.bold))
                                                .foregroundColor(Color.white)
                                                .padding(Edge.Set.horizontal, 14.0)
                                                .padding(Edge.Set.vertical, 8.0)
                                                .background(Capsule().fill(Theme.cardElevated)).Compose(composectx)
                                            ComposeResult.ok
                                        }
                                    })
                                    .buttonStyle(PlainButtonStyle.plain)
                                    .disabled(player.downloadList.isEmpty).Compose(composectx)

                                    Spacer().Compose(composectx)

                                    val totalBytes = player.downloadList.reduce(initialResult = 0.0) { it, it_1 -> it + it_1.bytes }
                                    val megabytes = totalBytes / 1048576.0
                                    Text("${player.downloadList.count} 曲 · " + String(format = "%.1f MB", megabytes))
                                        .font(Font.system(size = 10.0, design = Font.Design.monospaced))
                                        .foregroundColor(Theme.tertiaryText).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            ForEach(player.downloadList) { item ->
                                ComposeBuilder { composectx: ComposeContext ->
                                    downloadRow(item).Compose(composectx)
                                    ComposeResult.ok
                                }
                            }.Compose(composectx)

                            if (player.downloadList.isEmpty) {
                                VStack(spacing = 6.0) { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        Text(LocalizedStringKey(stringLiteral = "ダウンロード済みの音源はありません"))
                                            .font(Font.system(size = 14.0, weight = Font.Weight.semibold))
                                            .foregroundColor(Color.white).Compose(composectx)
                                        Text(LocalizedStringKey(stringLiteral = "YouTube検索の各曲メニューからダウンロードすると、ここに表示されます。"))
                                            .font(Font.system(size = 11.0))
                                            .foregroundColor(Theme.secondaryText)
                                            .multilineTextAlignment(TextAlignment.center).Compose(composectx)
                                        ComposeResult.ok
                                    }
                                }
                                .frame(maxWidth = Double.infinity)
                                .padding(Edge.Set.vertical, 40.0).Compose(composectx)
                            }
                            ComposeResult.ok
                        }
                    }
                    .padding(Edge.Set.horizontal, 14.0)
                    .padding(Edge.Set.bottom, 24.0).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .background(Theme.background.ignoresSafeArea())
            .preferredColorScheme(ColorScheme.dark)
            .onAppear { -> player.fetchDownloadList() }
            .confirmationDialog({
                val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                str.appendLiteral("選択した")
                str.appendInterpolation(selected.count)
                str.appendLiteral("件を削除しますか?")
                LocalizedStringKey(stringInterpolation = str)
            }(), isPresented = Binding({ _confirming.wrappedValue }, { it -> _confirming.wrappedValue = it }), titleVisibility = Visibility.visible, actions = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(LocalizedStringKey(stringLiteral = "削除する")) { ->
                        val targets = player.downloadList.filter { it -> selected.contains(it.id) }
                        player.deleteDownloads(targets)
                        selected.removeAll()
                    }.Compose(composectx)
                    Button(LocalizedStringKey(stringLiteral = "キャンセル"), role = ButtonRole.cancel) { ->  }.Compose(composectx)
                    ComposeResult.ok
                }
            }, message = { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Text(LocalizedStringKey(stringLiteral = "削除した音源は元に戻せません。ライブラリからもなくなります。")).Compose(composectx)
                    ComposeResult.ok
                }
            }).Compose(composectx)
        }
    }

    @Composable
    @Suppress("UNCHECKED_CAST")
    override fun Evaluate(context: ComposeContext, options: Int): kotlin.collections.List<Renderable> {
        val rememberedselected by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Set<String>>, Any>) { mutableStateOf(_selected) }
        _selected = rememberedselected

        val rememberedconfirming by rememberSaveable(stateSaver = context.stateSaver as Saver<skip.ui.State<Boolean>, Any>) { mutableStateOf(_confirming) }
        _confirming = rememberedconfirming

        this.dismiss = EnvironmentValues.shared.dismiss

        return super.Evaluate(context, options)
    }

    private val transferStatus: View
        get() {
            return VStack(alignment = HorizontalAlignment.leading, spacing = 10.0) { ->
                ComposeBuilder { composectx: ComposeContext ->
                    if (!player.downloadProgress.isEmpty) {
                        DeckSectionTitle(text = "ダウンロード中").Compose(composectx)
                        ForEach(player.downloadProgress.keys.sorted(), id = { it }) { id ->
                            ComposeBuilder { composectx: ComposeContext ->
                                val progress: Double = player.downloadProgress[id] ?: 0.0
                                Text(player.downloadTitle(id)).foregroundColor(Color.white).lineLimit(1).Compose(composectx)
                                if (progress > 0.0) {
                                    ProgressView(value = progress).tint(Theme.accent).Compose(composectx)
                                } else {
                                    ProgressView().tint(Theme.accent).Compose(composectx)
                                }
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                    }
                    if (!player.downloadErrors.isEmpty) {
                        DeckSectionTitle(text = "ダウンロードできなかった曲").Compose(composectx)
                        ForEach(player.downloadErrors.keys.sorted(), id = { it }) { id ->
                            ComposeBuilder { composectx: ComposeContext ->
                                HStack { ->
                                    ComposeBuilder { composectx: ComposeContext ->
                                        VStack(alignment = HorizontalAlignment.leading, spacing = 3.0) { ->
                                            ComposeBuilder { composectx: ComposeContext ->
                                                Text(player.downloadTitle(id)).foregroundColor(Color.white).lineLimit(1).Compose(composectx)
                                                Text(player.downloadErrors[id] ?: "")
                                                    .font(Font.system(size = 11.0))
                                                    .foregroundColor(Theme.alert).Compose(composectx)
                                                ComposeResult.ok
                                            }
                                        }.Compose(composectx)
                                        Spacer().Compose(composectx)
                                        if (player.canRetryDownload(id)) {
                                            Button(LocalizedStringKey(stringLiteral = "再試行")) { -> player.retryDownload(id) }
                                                .foregroundColor(Theme.accent).Compose(composectx)
                                        }
                                        ComposeResult.ok
                                    }
                                }.Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)
                    }
                    ComposeResult.ok
                }
            }
        }

    private val header: View
        get() {
            return HStack { ->
                ComposeBuilder { composectx: ComposeContext ->
                    Button(action = { -> dismiss() }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Image(systemName = "xmark")
                                .font(Font.system(size = 15.0, weight = Font.Weight.semibold))
                                .foregroundColor(Color.white)
                                .frame(width = 40.0, height = 40.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .buttonStyle(PlainButtonStyle.plain).Compose(composectx)

                    Spacer().Compose(composectx)

                    Text(LocalizedStringKey(stringLiteral = "ダウンロード音源の管理"))
                        .font(Font.system(size = 18.0, weight = Font.Weight.semibold))
                        .foregroundColor(Color.white).Compose(composectx)

                    Spacer().Compose(composectx)

                    Button(action = { -> confirming = true }, label = { ->
                        ComposeBuilder { composectx: ComposeContext ->
                            Text(LocalizedStringKey(stringLiteral = "削除"))
                                .font(Font.system(size = 14.0, weight = Font.Weight.bold))
                                .foregroundColor(if (selected.isEmpty) Theme.tertiaryText else Theme.alert)
                                .frame(width = 56.0, height = 40.0).Compose(composectx)
                            ComposeResult.ok
                        }
                    })
                    .buttonStyle(PlainButtonStyle.plain)
                    .disabled(selected.isEmpty).Compose(composectx)
                    ComposeResult.ok
                }
            }
            .padding(Edge.Set.top, 4.0)
        }

    private fun downloadRow(item: DownloadInfo): View {
        return Button(action = { ->
            if (selected.contains(item.id)) {
                selected.remove(item.id)
            } else {
                selected.insert(item.id)
            }
        }, label = { ->
            ComposeBuilder { composectx: ComposeContext ->
                HStack(spacing = 10.0) { ->
                    ComposeBuilder { composectx: ComposeContext ->
                        Image(systemName = if (selected.contains(item.id)) "checkmark.circle.fill" else "circle")
                            .font(Font.system(size = 20.0, weight = Font.Weight.medium))
                            .foregroundColor(if (selected.contains(item.id)) Theme.accent else Theme.tertiaryText).Compose(composectx)

                        VStack(alignment = HorizontalAlignment.leading, spacing = 2.0) { ->
                            ComposeBuilder { composectx: ComposeContext ->
                                Text(item.title)
                                    .font(Font.system(size = 14.0, weight = Font.Weight.medium))
                                    .foregroundColor(Color.white)
                                    .lineLimit(1).Compose(composectx)
                                Text({
                                    val str = LocalizedStringKey.StringInterpolation(literalCapacity = 0, interpolationCount = 0)
                                    str.appendInterpolation(item.artist)
                                    str.appendLiteral(" · ")
                                    str.appendInterpolation(if (item.isVideo) "VIDEO" else "AUDIO")
                                    str.appendLiteral(" · ")
                                    str.appendInterpolation(item.sizeText)
                                    LocalizedStringKey(stringInterpolation = str)
                                }())
                                    .font(Font.system(size = 11.0))
                                    .foregroundColor(Theme.secondaryText)
                                    .lineLimit(1).Compose(composectx)
                                ComposeResult.ok
                            }
                        }.Compose(composectx)

                        Spacer().Compose(composectx)
                        ComposeResult.ok
                    }
                }
                .padding(Edge.Set.horizontal, 12.0)
                .padding(Edge.Set.vertical, 8.0)
                .background(RoundedRectangle(cornerRadius = 10.0, style = RoundedCornerStyle.continuous)
                    .fill(Theme.card)).Compose(composectx)
                ComposeResult.ok
            }
        })
        .buttonStyle(PlainButtonStyle.plain)
    }

    private constructor(player: PlayerModel, selected: Set<String> = setOf(), confirming: Boolean = false, privatep: Nothing? = null) {
        this._player = skip.ui.Bindable(player)
        this._selected = skip.ui.State(selected.sref())
        this._confirming = skip.ui.State(confirming)
    }

    constructor(player: PlayerModel): this(player = player, privatep = null) {
    }
}
