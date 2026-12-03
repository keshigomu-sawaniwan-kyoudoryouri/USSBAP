import SwiftUI

/// Scroll offset of the content inside a `ScrollView`, reported in the
/// global coordinate space (SkipUI resolves only global frames).
struct ScrollOffsetPreferenceKey: PreferenceKey {
    static var defaultValue: CGFloat = 0

    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = nextValue()
    }
}

/// Hides the bar while the content scrolls down and brings it back on an
/// upward scroll (or when the content is back at the top).
private struct CollapsibleBarModifier: ViewModifier {
    @Binding var isHidden: Bool
    @State private var lastOffset: CGFloat = 0
    @State private var baseOffset: CGFloat?

    func body(content: Content) -> some View {
        content.onPreferenceChange(ScrollOffsetPreferenceKey.self) { minY in
            if baseOffset == nil { baseOffset = minY }
            let offset = minY - (baseOffset ?? minY)
            let delta = offset - lastOffset
            lastOffset = offset

            if offset > -2 {
                setHidden(false)
            } else if delta < -6, offset < -28 {
                setHidden(true)
            } else if delta > 6 {
                setHidden(false)
            }
        }
    }

    private func setHidden(_ hidden: Bool) {
        guard hidden != isHidden else { return }
        withAnimation(Animation.easeOut(duration: 0.18)) {
            isHidden = hidden
        }
    }
}

extension View {
    func observeScrollOffset(isHidden: Binding<Bool>) -> some View {
        modifier(CollapsibleBarModifier(isHidden: isHidden))
    }
}

/// Back bar used by the drill-down screens. It stays pinned over the content
/// and slides away while scrolling down.
struct CollapsibleBackBar: View {
    let backTitle: String
    let title: String
    let onBack: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            Button(action: onBack) {
                HStack(spacing: 5) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 14, weight: .bold))
                    Text(backTitle)
                        .font(.system(size: 13, weight: .semibold))
                        .lineLimit(1)
                }
                .foregroundColor(.white)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(
                    Capsule().fill(Theme.cardElevated)
                )
                .overlay(
                    Capsule().stroke(Theme.stroke, lineWidth: 1)
                )
            }
            .buttonStyle(.plain)

            Spacer(minLength: 6)

            Text(title)
                .font(.system(size: 11, weight: .medium, design: .monospaced))
                .foregroundColor(Theme.secondaryText)
                .lineLimit(1)
                .truncationMode(.middle)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 6)
        .frame(maxWidth: .infinity)
        .background(Theme.tabBar)
        .overlay(alignment: Alignment.bottom) {
            Rectangle()
                .fill(Theme.hairline)
                .frame(height: 1)
        }
    }
}
