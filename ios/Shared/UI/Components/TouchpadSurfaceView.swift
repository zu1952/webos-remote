import SwiftUI
import UIKit

struct TouchpadSurfaceView: View {
    let pointerReady: Bool
    var pointerTitle: String? = nil
    var sensitivity: Double = 1.4
    var swipeMode: Bool = false
    var onSwipeKey: ((RemoteKey) -> Void)? = nil
    let onMove: (Int, Int) -> Void
    let onClick: () -> Void
    let onScroll: (Int, Int) -> Void
    var height: CGFloat = 210

    @State private var lastTranslation: CGSize = .zero
    @State private var accX: Double = 0
    @State private var accY: Double = 0
    @State private var lastScrollTranslation: CGSize = .zero
    @State private var scrollAccY: Double = 0
    @GestureState private var isPointerDragging: Bool = false
    @GestureState private var isScrollDragging: Bool = false

    private let swipeThreshold: Double = 44
    private let swipeScrollThreshold: Double = 36

    var body: some View {
        let resolvedTitle = pointerTitle ?? Strings.touchpadMagicRemote
        let isActive = pointerReady || swipeMode
        let pixelScale = max(1.0, Double(UIScreen.main.scale))

        HStack(spacing: 0) {
            ZStack {
                Color.clear
                VStack(spacing: 6) {
                    Image(systemName: "computermouse.fill")
                        .font(.system(size: 24))
                        .foregroundColor(isActive ? RemoteTheme.primary : RemoteTheme.onSurfaceVariant)
                    Text(
                        swipeMode
                        ? Strings.touchpadSwipeTitle
                        : (pointerReady ? resolvedTitle : Strings.touchpadConnecting)
                    )
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(RemoteTheme.onSurface)
                    Text(swipeMode ? Strings.touchpadSwipeHint : Strings.touchpadCursorHint)
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 12)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
            .onTapGesture {
                Haptics.tap()
                onClick()
            }
            .highPriorityGesture(
                DragGesture(minimumDistance: 6)
                    .updating($isPointerDragging) { _, state, _ in
                        state = true
                    }
                    .onChanged { value in
                        let deltaX = value.translation.width - lastTranslation.width
                        let deltaY = value.translation.height - lastTranslation.height
                        lastTranslation = value.translation

                        if swipeMode, let swipeCb = onSwipeKey {
                            accX += deltaX
                            accY += deltaY
                            if abs(accX) >= swipeThreshold || abs(accY) >= swipeThreshold {
                                let key: RemoteKey
                                if abs(accX) >= abs(accY) {
                                    key = accX > 0 ? .right : .left
                                } else {
                                    key = accY > 0 ? .down : .up
                                }
                                Haptics.tap()
                                swipeCb(key)
                                accX = 0
                                accY = 0
                            }
                        } else {
                            accX += deltaX * pixelScale * sensitivity
                            accY += deltaY * pixelScale * sensitivity
                            let dx = Int(accX.rounded())
                            let dy = Int(accY.rounded())
                            if dx != 0 || dy != 0 {
                                onMove(dx, dy)
                                accX -= Double(dx)
                                accY -= Double(dy)
                            }
                        }
                    }
                    .onEnded { _ in
                        lastTranslation = .zero
                        accX = 0
                        accY = 0
                    }
            )
            .onChange(of: isPointerDragging) { active in
                if !active {
                    lastTranslation = .zero
                    accX = 0
                    accY = 0
                }
            }

            Rectangle()
                .fill(RemoteTheme.outline.opacity(0.5))
                .frame(width: 1)

            ZStack {
                RemoteTheme.surface.opacity(0.55)
                VStack(spacing: 4) {
                    Image(systemName: "arrow.up.arrow.down")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                    Text(Strings.touchpadScroll)
                        .font(.caption2)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                }
                .padding(4)
            }
            .frame(width: 58)
            .frame(maxHeight: .infinity)
            .contentShape(Rectangle())
            .highPriorityGesture(
                DragGesture(minimumDistance: 2)
                    .updating($isScrollDragging) { _, state, _ in
                        state = true
                    }
                    .onChanged { value in
                        let deltaY = value.translation.height - lastScrollTranslation.height
                        lastScrollTranslation = value.translation

                        if swipeMode, let swipeCb = onSwipeKey {
                            scrollAccY += deltaY
                            if abs(scrollAccY) >= swipeScrollThreshold {
                                let key: RemoteKey = scrollAccY > 0 ? .down : .up
                                Haptics.tap()
                                swipeCb(key)
                                scrollAccY = 0
                            }
                        } else {
                            scrollAccY += deltaY * pixelScale
                            let step = Int((scrollAccY / 10.0).rounded())
                            if step != 0 {
                                onScroll(0, -step * 25)
                                scrollAccY -= Double(step) * 10.0
                            }
                        }
                    }
                    .onEnded { _ in
                        lastScrollTranslation = .zero
                        scrollAccY = 0
                    }
            )
            .onChange(of: isScrollDragging) { active in
                if !active {
                    lastScrollTranslation = .zero
                    scrollAccY = 0
                }
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: height)
        .background(RemoteTheme.surfaceVariant)
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .stroke(RemoteTheme.outline, lineWidth: 1)
        )
    }
}
