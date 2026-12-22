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
                                    fr: "Glissez ≡ pour réorganiser • ← supprimer • → ensuite",
                                    es: "Arrastra ≡ para ordenar • ← quitar • → siguiente",
                                    de: "≡ ziehen zum Sortieren • ← entfernen • → als Nächstes",
                                    ar: "اسحب ≡ لإعادة الترتيب • ← حذف • → التالي",
                                    zhHant: "拖曳 ≡ 排序 • ← 移除 • → 下一部播放",
                                    ko: "≡ 드래그하여 순서 변경 • ← 삭제 • → 다음 재생",
                                    ja: "≡ をドラッグして並べ替え • ← 削除 • → 次に再生"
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
                                            fr: "Lier YouTube à la TV (1 fois)",
                                            es: "Vincular YouTube al TV (una vez)",
                                            de: "YouTube mit TV verknüpfen (einmalig)",
                                            ar: "ربط YouTube بالتلفاز (مرة واحدة)",
                                            zhHant: "將 YouTube 連結至電視（僅需一次）",
                                            ko: "YouTube를 TV에 연결(1회)",
                                            ja: "YouTube をテレビに連携（初回のみ）"
                                        )
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(RemoteTheme.onSurface)

                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "YouTube на ТВ скрыл автоопределение. Чтобы показывались название видео и очередь, откройте на ТВ: YouTube → Настройки → Подключить по коду ТВ и введите 12 цифр:",
                                            en: "YouTube on TV hid auto-discovery. To see video titles and queue, open on TV: YouTube → Settings → Link with TV code and enter the 12 digits:",
                                            fr: "YouTube sur la TV a masqué la détection auto. Pour voir les titres et la file, ouvrez sur la TV : YouTube → Paramètres → Associer avec un code TV et saisissez les 12 chiffres :",
                                            es: "YouTube en el TV ocultó la detección automática. Para ver títulos y cola, abre en el TV: YouTube → Ajustes → Vincular con código de TV e ingresa los 12 dígitos:",
                                            de: "YouTube auf dem TV blendet die Auto-Erkennung aus. Für Videotitel und Warteschlange öffne am TV: YouTube → Einstellungen → Mit TV-Code verknüpfen und gib die 12 Ziffern ein:",
                                            ar: "أخفى YouTube على التلفاز الاكتشاف التلقائي. لعرض عناوين الفيديو وقائمة التشغيل، افتح على التلفاز: YouTube ← الإعدادات ← الربط برمز التلفاز وأدخل الـ 12 رقماً:",
                                            zhHant: "電視版 YouTube 隱藏了自動偵測。若要顯示影片標題與佇列，請在電視上開啟：YouTube → 設定 → 使用電視代碼連結，並輸入 12 位數字：",
                                            ko: "TV의 YouTube가 자동 검색을 숨겼습니다. 동영상 제목과 대기열을 보려면 TV에서 YouTube → 설정 → TV 코드로 연결을 열고 12자리 숫자를 입력하세요:",
                                            ja: "テレビ版 YouTube で自動検出が非表示になっています。動画タイトルとキューを表示するには、テレビで YouTube → 設定 → テレビコードでリンク を開き、12桁の数字を入力してください："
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
                                                    fr: "Lier la TV",
                                                    es: "Vincular TV",
                                                    de: "TV verknüpfen",
                                                    ar: "ربط التلفاز",
                                                    zhHant: "連結電視",
                                                    ko: "TV 연결",
                                                    ja: "テレビを連携"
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
                                            fr: "Lier avec le code TV",
                                            es: "Vincular con código de TV",
                                            de: "Mit TV-Code verknüpfen",
                                            ar: "الربط برمز التلفاز",
                                            zhHant: "使用電視代碼連結",
                                            ko: "TV 코드로 연결",
                                            ja: "テレビコードで連携"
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
                        AppLocaleManager.tr(
                            ru: "Готово",
                            en: "Done",
                            fr: "Terminé",
                            es: "Listo",
                            de: "Fertig",
                            ar: "تم",
                            zhHant: "完成",
                            ko: "완료",
                            ja: "完了"
                        )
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
                                fr: "Ensuite",
                                es: "Siguiente",
                                de: "Als Nächstes",
                                ar: "التالي",
                                zhHant: "下一部",
                                ko: "다음 재생",
                                ja: "次に再生"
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
