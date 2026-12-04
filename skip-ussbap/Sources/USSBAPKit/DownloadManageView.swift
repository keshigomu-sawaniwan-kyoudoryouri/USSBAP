import SwiftUI

// MARK: - Download management

/// Manage stored downloads: select entries and delete the protected files.
struct DownloadManageView: View {
    @ObservedObject var player: PlayerModel
    @Environment(\.dismiss) private var dismiss

    @State private var selected: Set<String> = []
    @State private var confirming = false

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 12) {
                header

                HStack(spacing: 8) {
                    Button {
                        if selected.count == player.downloadList.count {
                            selected.removeAll()
                        } else {
                            selected = Set(player.downloadList.map { $0.id })
                        }
                    } label: {
                        Text(selected.count == player.downloadList.count && !player.downloadList.isEmpty
                             ? "全解除"
                             : "全選択")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(Theme.cardElevated))
                    }
                    .buttonStyle(.plain)
                    .disabled(player.downloadList.isEmpty)

                    Spacer()

                    Text("\(player.downloadList.count) 曲")
                        .font(.system(size: 10, design: .monospaced))
                        .foregroundColor(Theme.tertiaryText)
                }

                ForEach(player.downloadList) { item in
                    downloadRow(item)
                }

                if player.downloadList.isEmpty {
                    VStack(spacing: 6) {
                        Text("ダウンロード済みの音源はありません")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                        Text("YouTube検索の各曲メニューからダウンロードすると、ここに表示されます。")
                            .font(.system(size: 11))
                            .foregroundColor(Theme.secondaryText)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 40)
                }
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 24)
        }
        .background(Theme.background.ignoresSafeArea())
        .preferredColorScheme(.dark)
        .onAppear { player.fetchDownloadList() }
        .confirmationDialog("選択した\(selected.count)件を削除しますか?", isPresented: $confirming, titleVisibility: .visible) {
            Button("削除する") {
                let targets = player.downloadList.filter { selected.contains($0.id) }
                player.deleteDownloads(targets)
                selected.removeAll()
            }
            Button("キャンセル", role: .cancel) {}
        } message: {
            Text("削除した音源は元に戻せません。ライブラリからもなくなります。")
        }
    }

    private var header: some View {
        HStack {
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)

            Spacer()

            Text("ダウンロード音源の管理")
                .font(.system(size: 18, weight: .semibold))
                .foregroundColor(.white)

            Spacer()

            Button {
                confirming = true
            } label: {
                Text("削除")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundColor(selected.isEmpty ? Theme.tertiaryText : Theme.alert)
                    .frame(width: 56, height: 40)
            }
            .buttonStyle(.plain)
            .disabled(selected.isEmpty)
        }
        .padding(.top, 4)
    }

    private func downloadRow(_ item: DownloadInfo) -> some View {
        Button {
            if selected.contains(item.id) {
                selected.remove(item.id)
            } else {
                selected.insert(item.id)
            }
        } label: {
            HStack(spacing: 10) {
                Image(systemName: selected.contains(item.id) ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 20, weight: .medium))
                    .foregroundColor(selected.contains(item.id) ? Theme.accent : Theme.tertiaryText)

                VStack(alignment: .leading, spacing: 2) {
                    Text(item.title)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(.white)
                        .lineLimit(1)
                    Text("\(item.artist) · \(item.isVideo ? "VIDEO" : "AUDIO") · \(item.sizeText)")
                        .font(.system(size: 11))
                        .foregroundColor(Theme.secondaryText)
                        .lineLimit(1)
                }

                Spacer()
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(Theme.card)
            )
        }
        .buttonStyle(.plain)
    }
}
