import SwiftUI

struct YouTubeQueueSheet: View {
    let state: YouTubeQueueUiState
    let onPlayVideo: (YouTubeVideoItem) -> Void
    let onMoveItem: (Int, Int) -> Void
    let onMoveItemNext: (String) -> Void
    let onRemoveItem: (String) -> Void
    let onRefresh: () -> Void
    let onOpenSearch: () -> Void
    let onPairWithTvCode: (String) -> Void
    let onDismiss: () -> Void

    @State private var tvCodeInput: String = ""
    @State private var showManualCodeForm: Bool = false
    @FocusState private var isCodeFieldFocused: Bool

    @State private var localItems: [YouTubeVideoItem] = []
    @State private var draggingVideoId: String? = nil
    @State private var dragStartIndex: Int = -1
    @State private var dragCurrentIndex: Int = -1
    @State private var dragOffsetY: CGFloat = 0
    @State private var dragAnchorY: CGFloat = 0
    @State private var rowHeights: [String: CGFloat] = [:]

    private var displayedItems: [YouTubeVideoItem] {
        draggingVideoId != nil ? localItems : state.items
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                if !state.items.isEmpty {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(state.queueTitle ?? Strings.ytQueueSubtitleFallback)
                            .font(.caption)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                        if state.canEdit {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Тяните ≡ для порядка • ← удалить • → далее",
                                    en: "Drag ≡ to reorder • ← remove • → play next",
                                    kk: "Реттеу үшін ≡ тартыңыз • ← өшіру • → келесі",
                                    ky: "Иреттөө үчүн ≡ тартыңыз • ← өчүрүү • → кийинки",
                                    uz: "Tartiblaş uçun ≡ torting • ← öçiriş • → keyingi"
                                )
                            )
                            .font(.caption2)
                            .foregroundColor(RemoteTheme.primary)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                if let actionError = state.actionError, !actionError.isEmpty {
                    Text(actionError)
                        .font(.caption)
                        .foregroundColor(RemoteTheme.error)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }

                if state.isLoading {
                    Spacer()
                    ProgressView()
                    Spacer()
                } else if let error = state.error {
                    VStack(alignment: .leading, spacing: 10) {
                        Text(error)
                            .font(.subheadline)
                            .foregroundColor(RemoteTheme.error)
                        Button(Strings.actionRetry, action: onRefresh)
                            .buttonStyle(.borderedProminent)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Spacer()
                } else if state.items.isEmpty {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 12) {
                            if state.needsTvCode || showManualCodeForm {
                                let digitCount = tvCodeInput.filter(\.isNumber).count
                                VStack(alignment: .leading, spacing: 10) {
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Подключение YouTube к ТВ (1 раз)",
                                            en: "Link YouTube to TV (one-time)",
                                            kk: "YouTube-ты ТД-ға қосу (1 рет)",
                                            ky: "YouTube'ту ТВга туташтыруу (1 жолу)",
                                            uz: "YouTube'ni TVga ulaş (1 marta)"
                                        )
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(RemoteTheme.onSurface)

                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "YouTube на ТВ скрыл автоопределение. Чтобы показывались название видео и очередь, откройте на ТВ: YouTube → Настройки → Подключить по коду ТВ и введите 12 цифр:",
                                            en: "YouTube on TV hid auto-discovery. To see video titles and queue, open on TV: YouTube → Settings → Link with TV code and enter the 12 digits:",
                                            kk: "ТД-дағы YouTube автоанықтауды жасырды. Видео атауы мен кезекті көру үшін ТД-да ашыңыз: YouTube → Баптаулар → ТД коды арқылы қосу және 12 санды енгізіңіз:",
                                            ky: "ТВдагы YouTube автоаныктоону жашырды. Видеонун аты жана кезек көрүнүшү үчүн ТВда ачыңыз: YouTube → Жөндөөлөр → ТВ коду менен туташуу жана 12 санды киргизиңиз:",
                                            uz: "TVdagi YouTube avto-aniqlaşni yaşirdi. Video nomi va navbat körinişi uçun TVda oçing: YouTube → Sozlamalar → TV kodi bilan ulaş va 12 raqamni kiriting:"
                                        )
                                    )
                                    .font(.caption)
                                    .foregroundColor(RemoteTheme.onSurfaceVariant)

                                    TextField("123 456 789 012", text: $tvCodeInput)
                                        .keyboardType(.numberPad)
                                        .focused($isCodeFieldFocused)
                                        .disabled(state.isPairingTvCode)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 10)
                                        .background(RoundedRectangle(cornerRadius: 10).fill(RemoteTheme.surface))
                                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(RemoteTheme.outline, lineWidth: 1))

                                    if let pairingError = state.pairingError {
                                        Text(pairingError)
                                            .font(.caption)
                                            .foregroundColor(RemoteTheme.error)
                                    }

                                    Button {
                                        onPairWithTvCode(tvCodeInput)
                                    } label: {
                                        HStack {
                                            if state.isPairingTvCode {
                                                ProgressView()
                                                    .tint(RemoteTheme.onPrimary)
                                            }
                                            Text(
                                                AppLocaleManager.tr(
                                                    ru: "Подключить",
                                                    en: "Link TV",
                                                    kk: "Қосу",
                                                    ky: "Туташтыруу",
                                                    uz: "Ulaş"
                                                )
                                            )
                                            .fontWeight(.semibold)
                                        }
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 44)
                                        .background(RoundedRectangle(cornerRadius: 12).fill(RemoteTheme.primary))
                                        .foregroundColor(RemoteTheme.onPrimary)
                                        .opacity((state.isPairingTvCode || digitCount < 9) ? 0.45 : 1.0)
                                    }
                                    .buttonStyle(.plain)
                                    .disabled(state.isPairingTvCode || digitCount < 9)
                                }
                                .padding(14)
                                .background(RoundedRectangle(cornerRadius: 16).fill(RemoteTheme.surfaceVariant))

                                Button(action: onOpenSearch) {
                                    Text(Strings.ytQueueFindVideo)
                                        .fontWeight(.semibold)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 44)
                                        .background(RoundedRectangle(cornerRadius: 12).fill(RemoteTheme.secondaryContainer))
                                        .foregroundColor(RemoteTheme.onSurface)
                                }
                                .buttonStyle(.plain)
                            } else {
                                Text(Strings.ytQueueEmpty)
                                    .font(.subheadline)
                                    .foregroundColor(RemoteTheme.onSurfaceVariant)

                                Button(Strings.ytQueueFindVideo, action: onOpenSearch)
                                    .buttonStyle(.borderedProminent)
                                    .tint(RemoteTheme.primary)

                                Button {
                                    showManualCodeForm = true
                                } label: {
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Привязать по коду ТВ",
                                            en: "Link with TV code",
                                            kk: "ТД кодымен қосу",
                                            ky: "ТВ коду менен кошуу",
                                            uz: "TV kodi bilan ulaş"
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else {
                    ScrollView {
                        VStack(spacing: 10) {
                            ForEach(Array(displayedItems.enumerated()), id: \.element.id) { index, item in
                                let isCurrent = (item.videoId == state.currentVideoId)
                                let isUpNext = (item.videoId == state.upNextVideoId && !isCurrent)
                                let badge: String? = isCurrent
                                    ? Strings.ytQueueBadgePlaying
                                    : (isUpNext ? Strings.ytQueueBadgeUpNext : nil)
                                let currIdx = displayedItems.firstIndex { $0.videoId == state.currentVideoId }
                                let isAlreadyNext = (currIdx != nil && index == (currIdx! + 1))
                                let isDragging = (draggingVideoId == item.videoId)

                                QueueSwipeableRowView(
                                    item: item,
                                    highlighted: isCurrent,
                                    badgeText: badge,
                                    canEdit: state.canEdit,
                                    canRemove: displayedItems.count > 1,
                                    canPlayNext: !isCurrent && !isAlreadyNext,
                                    canReorder: state.canEdit && !isCurrent,
                                    isDragging: isDragging,
                                    isAnyDragging: draggingVideoId != nil,
                                    onTap: {
                                        if !isCurrent {
                                            onPlayVideo(item)
                                        }
                                    },
                                    onMoveNext: {
                                        withAnimation(.easeInOut(duration: 0.22)) {
                                            onMoveItemNext(item.videoId)
                                        }
                                    },
                                    onRemove: {
                                        withAnimation(.easeOut(duration: 0.2)) {
                                            onRemoveItem(item.videoId)
                                        }
                                    },
                                    onReorderChanged: { locationY in
                                        handleDragChanged(videoId: item.videoId, locationY: locationY)
                                    },
                                    onReorderEnded: {
                                        handleDragEnded()
                                    },
                                    onMeasuredHeight: { height in
                                        if height > 0 {
                                            rowHeights[item.videoId] = height
                                        }
                                    }
                                )
                                .offset(y: isDragging ? dragOffsetY : 0)
                                .scaleEffect(isDragging ? 1.02 : 1.0)
                                .zIndex(isDragging ? 10 : 0)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    .scrollDisabled(draggingVideoId != nil)
                    .coordinateSpace(name: "queueScrollContent")
                }
            }
            .padding(16)
            .background(RemoteTheme.background)
            .navigationTitle(Strings.ytQueueTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if !state.isLoading {
                        Button(action: onRefresh) {
                            Image(systemName: "arrow.clockwise")
                        }
                        .accessibilityLabel(Strings.cdRefreshQueue)
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.actionClose, action: onDismiss)
                }
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button(
                        AppLocaleManager.tr(ru: "Готово", en: "Done", kk: "Дайын", ky: "Даяр", uz: "Tayyor")
                    ) {
                        isCodeFieldFocused = false
                    }
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func handleDragChanged(videoId: String, locationY: CGFloat) {
        guard state.canEdit else { return }
        if draggingVideoId == nil {
            localItems = state.items
            guard let idx = localItems.firstIndex(where: { $0.videoId == videoId }) else { return }
            Haptics.longPress()
            draggingVideoId = videoId
            dragStartIndex = idx
            dragCurrentIndex = idx
            dragOffsetY = 0
            dragAnchorY = locationY
            return
        }

        guard draggingVideoId == videoId else { return }
        dragOffsetY = locationY - dragAnchorY

        let spacing: CGFloat = 10
        if dragOffsetY > 0 && dragCurrentIndex < localItems.count - 1 {
            let nextId = localItems[dragCurrentIndex + 1].videoId
            let step = (rowHeights[nextId] ?? 84) + spacing
            if dragOffsetY > step * 0.55 {
                localItems.swapAt(dragCurrentIndex, dragCurrentIndex + 1)
                dragAnchorY += step
                dragOffsetY = locationY - dragAnchorY
                dragCurrentIndex += 1
                Haptics.tap()
            }
        } else if dragOffsetY < 0 {
            let minIndex = (localItems.first?.videoId == state.currentVideoId) ? 1 : 0
            if dragCurrentIndex > minIndex {
                let prevId = localItems[dragCurrentIndex - 1].videoId
                let step = (rowHeights[prevId] ?? 84) + spacing
                if -dragOffsetY > step * 0.55 {
                    localItems.swapAt(dragCurrentIndex, dragCurrentIndex - 1)
                    dragAnchorY -= step
                    dragOffsetY = locationY - dragAnchorY
                    dragCurrentIndex -= 1
                    Haptics.tap()
                }
            }
        }
    }

    private func handleDragEnded() {
        let start = dragStartIndex
        let end = dragCurrentIndex
        if start >= 0 && end >= 0 && start != end {
            onMoveItem(start, end)
        }
        draggingVideoId = nil
        dragStartIndex = -1
        dragCurrentIndex = -1
        dragOffsetY = 0
        dragAnchorY = 0
        localItems = []
    }
}

private struct QueueRowHeightKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = nextValue()
    }
}

private struct SwipeDragState: Equatable {
    var offsetX: CGFloat = 0
    var locked: Bool = false
}

private struct QueueSwipeableRowView: View {
    let item: YouTubeVideoItem
    let highlighted: Bool
    let badgeText: String?
    let canEdit: Bool
    let canRemove: Bool
    let canPlayNext: Bool
    let canReorder: Bool
    let isDragging: Bool
    let isAnyDragging: Bool
    let onTap: () -> Void
    let onMoveNext: () -> Void
    let onRemove: () -> Void
    let onReorderChanged: (CGFloat) -> Void
    let onReorderEnded: () -> Void
    let onMeasuredHeight: (CGFloat) -> Void

    @GestureState private var swipeState = SwipeDragState()
    @State private var lastGestureEndedAt: Date = .distantPast

    var body: some View {
        ZStack {
            if swipeState.offsetX < -6 {
                HStack {
                    Spacer()
                    HStack(spacing: 6) {
                        Text(Strings.actionDelete)
                            .font(.caption.weight(.semibold))
                            .foregroundColor(.white)
                        Image(systemName: "trash.fill")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(.white)
                    }
                    .padding(.trailing, 16)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .fill(Color(hex: 0xDC2626))
                )
            } else if swipeState.offsetX > 6 {
                HStack {
                    HStack(spacing: 6) {
                        Image(systemName: "text.insert")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(.white)
                        Text(
                            AppLocaleManager.tr(
                                ru: "Далее",
                                en: "Play next",
                                kk: "Келесі",
                                ky: "Кийинки",
                                uz: "Keyingi"
                            )
                        )
                        .font(.caption.weight(.semibold))
                        .foregroundColor(.white)
                    }
                    .padding(.leading, 16)
                    Spacer()
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .fill(Color(hex: 0x16A34A))
                )
            }

            YouTubeVideoRowView(
                item: item,
                highlighted: highlighted,
                badgeText: badgeText,
                trailingPadding: canReorder ? 34 : 0,
                interactiveButton: false,
                onTap: onTap
            )
            .onTapGesture {
                guard !isDragging,
                      !isAnyDragging,
                      !swipeState.locked,
                      swipeState.offsetX == 0,
                      Date().timeIntervalSince(lastGestureEndedAt) > 0.35 else { return }
                Haptics.tap()
                onTap()
            }
            .overlay(alignment: .trailing) {
                if canReorder {
                    Image(systemName: "line.3.horizontal")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                        .frame(width: 34, height: 64)
                        .contentShape(Rectangle())
                        .padding(.trailing, 4)
                        .onTapGesture {}
                        .highPriorityGesture(
                            DragGesture(minimumDistance: 2, coordinateSpace: .named("queueScrollContent"))
                                .onChanged { value in
                                    guard swipeState.offsetX == 0 else { return }
                                    onReorderChanged(value.location.y)
                                }
                                .onEnded { _ in
                                    lastGestureEndedAt = Date()
                                    onReorderEnded()
                                }
                        )
                }
            }
            .offset(x: isDragging ? 0 : swipeState.offsetX)
            .animation(.interactiveSpring(response: 0.25, dampingFraction: 0.82), value: swipeState.offsetX)
        }
        .clipped()
        .background(
            GeometryReader { geo in
                Color.clear
                    .preference(key: QueueRowHeightKey.self, value: geo.size.height)
            }
        )
        .onPreferenceChange(QueueRowHeightKey.self) { height in
            onMeasuredHeight(height)
        }
        .simultaneousGesture(
            DragGesture(minimumDistance: 16)
                .updating($swipeState) { value, state, _ in
                    guard canEdit, !isAnyDragging else { return }
                    let tx = value.translation.width
                    let ty = value.translation.height
                    if !state.locked {
                        guard abs(tx) > 12, abs(tx) > abs(ty) * 1.15 else { return }
                        if (tx < 0 && !canRemove) || (tx > 0 && !canPlayNext) { return }
                        state.locked = true
                    }
                    if tx < 0 && canRemove {
                        state.offsetX = max(tx, -240)
                    } else if tx > 0 && canPlayNext {
                        state.offsetX = min(tx, 180)
                    } else {
                        state.offsetX = 0
                    }
                }
                .onEnded { value in
                    let tx = value.translation.width
                    let ty = value.translation.height
                    if abs(tx) > 12 || abs(ty) > 12 {
                        lastGestureEndedAt = Date()
                    }
                    guard canEdit, !isAnyDragging, abs(tx) > abs(ty) * 0.85 else { return }
                    if tx <= -85 && canRemove {
                        Haptics.longPress()
                        onRemove()
                    } else if tx >= 85 && canPlayNext {
                        Haptics.longPress()
                        onMoveNext()
                    }
                }
        )
    }
}
