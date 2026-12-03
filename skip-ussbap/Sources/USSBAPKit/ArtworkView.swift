import SwiftUI

// MARK: - Artwork
struct ArtworkView: View {
    let track: Track
    var size: CGFloat? = nil
    var corner: CGFloat = 3

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let pixel = max(64.0, (size ?? side))

            ZStack {
                if let image = ArtworkCacheShared.image(for: track, maxPixel: pixel) {
                    Image(uiImage: image)
                        .resizable()
                        .aspectRatio(contentMode: ContentMode.fill)
                        .frame(width: geo.size.width, height: geo.size.height)
                        .clipped()
                } else {
                    LinearGradient(
                        colors: [
                            Color(hue: track.artworkHue, saturation: 0.18, brightness: 0.94),
                            Color(hue: track.artworkHue + 0.05, saturation: 0.34, brightness: 0.56)
                        ],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )

                    Circle()
                        .fill(Color.black.opacity(0.18))
                        .frame(width: side * 0.46)

                    Circle()
                        .stroke(Color.white.opacity(0.28), lineWidth: max(1.0, side * 0.012))
                        .frame(width: side * 0.31)

                    Circle()
                        .fill(Color.black.opacity(0.72))
                        .frame(width: side * 0.10)

                    Text(track.initial)
                        .font(.system(size: side * 0.14, weight: .bold, design: .serif))
                        .foregroundColor(.white.opacity(0.92))
                }
            }
            .frame(width: geo.size.width, height: geo.size.height)
        }
        .aspectRatio(1, contentMode: ContentMode.fit)
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: corner, style: .continuous))
    }
}

/// Artwork cache backed by the host platform. The Kotlin side decodes and
/// downsamples `track.artworkData` with a bounded LRU cache.
open class ArtworkCache {
    public static let shared = ArtworkCache()

    public init() {
    }

    open func image(for track: Track, maxPixel: CGFloat) -> UIImage? {
        nil
    }
}

/// The host replaces this object at startup.
public var ArtworkCacheShared: ArtworkCache = ArtworkCache()
