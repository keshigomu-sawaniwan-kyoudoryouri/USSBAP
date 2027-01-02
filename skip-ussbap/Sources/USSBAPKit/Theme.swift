import SwiftUI

enum Theme {
    static let background = Color(red: 0.035, green: 0.043, blue: 0.055)
    static let panel = Color(red: 0.055, green: 0.065, blue: 0.080)
    static let card = Color(red: 0.070, green: 0.082, blue: 0.100)
    static let cardElevated = Color(red: 0.095, green: 0.110, blue: 0.132)
    static let tabBar = Color(red: 0.040, green: 0.048, blue: 0.060)
    static let tabPill = Color(red: 0.130, green: 0.160, blue: 0.195)
    static let stroke = Color.white.opacity(0.09)
    static let hairline = Color.white.opacity(0.10)
    static let trackArtworkSize: CGFloat = 44
    static let trackArtworkCorner: CGFloat = 6
    static let trackRowSpacing: CGFloat = 12
    static let accent = Color(red: 0.16, green: 0.84, blue: 1.00)
    static let warn = Color(red: 1.00, green: 0.72, blue: 0.30)
    static let alert = Color(red: 1.00, green: 0.45, blue: 0.45)
    static let secondaryText = Color.white.opacity(0.72)
    static let tertiaryText = Color.white.opacity(0.55)
}

struct SectionLabel: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.system(size: 11, weight: .semibold, design: .monospaced))
            .tracking(2.5)
            .foregroundColor(Theme.secondaryText)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 8)
    }
}

struct DeckCard<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            content
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(Theme.card)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(Theme.stroke, lineWidth: 1)
        )
    }
}

struct DeckRow: View {
    let label: String
    let value: String
    var accent: Bool = false
    var valueColor: Color? = nil

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(label)
                .font(.system(size: 10, weight: .medium, design: .monospaced))
                .tracking(1.0)
                .foregroundColor(Theme.secondaryText)
            Spacer(minLength: 8)
            Text(value)
                .font(.system(size: accent ? 15.0 : 13.0, weight: accent ? .bold : .medium, design: .monospaced))
                .foregroundColor(valueColor ?? (accent ? Theme.accent : .white))
                .multilineTextAlignment(.trailing)
        }
    }
}

struct VerdictBadge: View {
    let verdict: PathVerdict

    private var color: Color {
        switch verdict {
        case .passthroughCandidate: return Theme.accent
        case .resampled: return Theme.warn
        case .processed: return Color(red: 0.72, green: 0.66, blue: 1.0)
        case .unknown: return Theme.secondaryText
        }
    }

    var body: some View {
        Text(verdict.label)
            .font(.system(size: 11, weight: .heavy, design: .monospaced))
            .tracking(1.2)
            .foregroundColor(color)
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(
                Capsule().fill(color.opacity(0.12))
            )
            .overlay(Capsule().stroke(color.opacity(0.45), lineWidth: 1))
    }
}

struct DeckButtonStyle: ButtonStyle {
    var prominent: Bool = false
    var tint: Color = Theme.accent

    func makeBody(configuration: Configuration) -> some View {
        // ZStack composition: Text.frame(...).background(RoundedRectangle)
        // does not render the shape in SkipUI's Compose backend.
        ZStack {
            RoundedRectangle(cornerRadius: 9, style: .continuous)
                .fill(prominent ? tint : tint.opacity(0.10))
            configuration.label
                .font(.system(size: 12, weight: .bold, design: .monospaced))
                .tracking(1.0)
                .foregroundColor(prominent ? Color.black : tint)
                .padding(.horizontal, 14)
                .padding(.vertical, 9)
        }
        .frame(maxWidth: .infinity)
        .overlay(
            RoundedRectangle(cornerRadius: 9, style: .continuous)
                .stroke(tint.opacity(0.5), lineWidth: prominent ? 0.0 : 1.0)
        )
        .opacity(configuration.isPressed ? 0.6 : 1.0)
    }
}

/// Shared hierarchy for tracks in search, library, playlists and the queue.
struct TrackRowLabels: View {
    let title: String
    let detail: String
    var current: Bool = false
    var titleLines: Int = 1

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(current ? Theme.accent : .white)
                .lineLimit(titleLines)
            Text(detail)
                .font(.system(size: 12))
                .foregroundColor(Theme.secondaryText)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
