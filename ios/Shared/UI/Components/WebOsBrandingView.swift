import SwiftUI

struct BrandHeaderTitle: View {
    let detectedBrand: String?

    private var resolvedBrand: String? {
        let oem = BrandConfig.brandName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !oem.isEmpty { return oem }
        let det = detectedBrand?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return det.isEmpty ? nil : det
    }

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            if let brand = resolvedBrand {
                Text(brand)
                    .font(.system(size: 18, weight: .heavy))
                    .tracking(0.6)
                    .foregroundColor(RemoteTheme.onBackground)
                    .lineLimit(1)
                    .layoutPriority(1)
                Text(Strings.platformLabelRemote)
                    .font(.system(size: 14, weight: .regular))
                    .foregroundColor(RemoteTheme.onSurfaceVariant)
                    .lineLimit(1)
            } else {
                Text(BrandConfig.appDisplayName)
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(RemoteTheme.onBackground)
                    .lineLimit(1)
            }
        }
        .fixedSize(horizontal: true, vertical: false)
    }
}

struct BrandSplashOverlay: View {
    let brandName: String?
    let isSearching: Bool

    @State private var entranceScale: CGFloat = 0.86
    @State private var entranceAlpha: Double = 0.0
    @State private var glowPulse: Bool = false

    private var cleanBrand: String? {
        let oem = BrandConfig.brandName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !oem.isEmpty { return oem }
        let det = brandName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return det.isEmpty ? nil : det
    }

    var body: some View {
        let primary = RemoteTheme.primary
        let secondary = RemoteTheme.secondary

        ZStack {
            LinearGradient(
                colors: [RemoteTheme.splashTop, RemoteTheme.splashMid, RemoteTheme.splashBottom],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

            RadialGradient(
                colors: [primary.opacity(glowPulse ? 0.50 : 0.26), Color.clear],
                center: .center,
                startRadius: 10,
                endRadius: 210
            )
            .ignoresSafeArea()

            VStack(spacing: 0) {
                Canvas { context, size in
                    let strokeWidth: CGFloat = 4
                    let frameW = size.width * 0.78
                    let frameH = size.height * 0.54
                    let left = (size.width - frameW) / 2
                    let top = size.height * 0.18
                    let rect = CGRect(x: left, y: top, width: frameW, height: frameH)
                    let gradient = Gradient(colors: [primary, secondary])

                    let framePath = Path(roundedRect: rect, cornerRadius: 14)
                    context.stroke(
                        framePath,
                        with: .linearGradient(gradient, startPoint: CGPoint(x: left, y: top), endPoint: CGPoint(x: left + frameW, y: top + frameH)),
                        lineWidth: strokeWidth
                    )

                    var stand = Path()
                    stand.move(to: CGPoint(x: size.width * 0.34, y: top + frameH + 10))
                    stand.addLine(to: CGPoint(x: size.width * 0.66, y: top + frameH + 10))
                    context.stroke(
                        stand,
                        with: .linearGradient(gradient, startPoint: CGPoint(x: size.width * 0.34, y: 0), endPoint: CGPoint(x: size.width * 0.66, y: 0)),
                        style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round)
                    )

                    var arc = Path()
                    let arcCenter = CGPoint(x: size.width * 0.5, y: top + frameH * 0.52)
                    arc.addArc(
                        center: arcCenter,
                        radius: size.width * 0.17,
                        startAngle: .degrees(215),
                        endAngle: .degrees(325),
                        clockwise: false
                    )
                    context.stroke(
                        arc,
                        with: .color(secondary),
                        style: StrokeStyle(lineWidth: strokeWidth * 0.85, lineCap: .round)
                    )
                }
                .frame(width: 92, height: 92)

                Spacer().frame(height: 14)

                Text(cleanBrand ?? "SMART TV")
                    .font(.system(size: 36, weight: .heavy))
                    .tracking(5)
                    .foregroundColor(.white)

                Spacer().frame(height: 6)

                Text(Strings.splashSubtitle)
                    .font(.system(size: 13, weight: .medium))
                    .tracking(4)
                    .foregroundColor(RemoteTheme.onSurfaceVariant)
            }
            .scaleEffect(entranceScale)
            .opacity(entranceAlpha)
            .padding(.horizontal, 24)

            VStack {
                Spacer()
                let caption: String = {
                    if isSearching { return Strings.splashSearching }
                    if let brand = cleanBrand { return "\(brand) Smart TV" }
                    return BrandConfig.appDisplayName
                }()
                Text(caption)
                    .font(.system(size: 12, weight: .medium))
                    .tracking(1)
                    .foregroundColor(Color(hex: 0xCBD5E1))
                    .padding(.horizontal, 16)
                    .padding(.vertical, 6)
                    .background(Capsule().fill(Color.white.opacity(0.06)))
                    .overlay(Capsule().stroke(Color.white.opacity(0.12), lineWidth: 1))
                    .opacity(entranceAlpha)
                    .padding(.bottom, 44)
            }
        }
        .onAppear {
            withAnimation(.easeOut(duration: 0.48)) {
                entranceAlpha = 1.0
            }
            withAnimation(.easeOut(duration: 0.62)) {
                entranceScale = 1.0
            }
            withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: true)) {
                glowPulse = true
            }
        }
    }
}

struct TvInputSourceIcon: View {
    var size: CGFloat = 20
    var lineWidth: CGFloat = 1.9

    var body: some View {
        TvInputSourceShape()
            .stroke(style: StrokeStyle(lineWidth: lineWidth, lineCap: .round, lineJoin: .round))
            .frame(width: size * 1.15, height: size * 0.9)
    }
}

private struct TvInputSourceShape: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        let w = rect.width
        let h = rect.height
        let r = min(w, h) * 0.14
        let midY = rect.midY
        let gapHalf = h * 0.24

        // Outer TV frame open on the left middle (matching Material Icons Input)
        path.move(to: CGPoint(x: rect.minX, y: midY - gapHalf))
        path.addLine(to: CGPoint(x: rect.minX, y: rect.minY + r))
        path.addQuadCurve(
            to: CGPoint(x: rect.minX + r, y: rect.minY),
            control: CGPoint(x: rect.minX, y: rect.minY)
        )
        path.addLine(to: CGPoint(x: rect.maxX - r, y: rect.minY))
        path.addQuadCurve(
            to: CGPoint(x: rect.maxX, y: rect.minY + r),
            control: CGPoint(x: rect.maxX, y: rect.minY)
        )
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - r))
        path.addQuadCurve(
            to: CGPoint(x: rect.maxX - r, y: rect.maxY),
            control: CGPoint(x: rect.maxX, y: rect.maxY)
        )
        path.addLine(to: CGPoint(x: rect.minX + r, y: rect.maxY))
        path.addQuadCurve(
            to: CGPoint(x: rect.minX, y: rect.maxY - r),
            control: CGPoint(x: rect.minX, y: rect.maxY)
        )
        path.addLine(to: CGPoint(x: rect.minX, y: midY + gapHalf))

        // Arrow entering from the left into the interior
        let tipX = rect.minX + w * 0.64
        let shaftStartX = rect.minX - w * 0.04
        let headSize = h * 0.24

        path.move(to: CGPoint(x: shaftStartX, y: midY))
        path.addLine(to: CGPoint(x: tipX, y: midY))

        path.move(to: CGPoint(x: tipX - headSize, y: midY - headSize))
        path.addLine(to: CGPoint(x: tipX, y: midY))
        path.addLine(to: CGPoint(x: tipX - headSize, y: midY + headSize))

        return path
    }
}
