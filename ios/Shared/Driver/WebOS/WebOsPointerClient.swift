import Foundation

final class WebOsPointerClient: NSObject, URLSessionWebSocketDelegate, @unchecked Sendable {
    private let session: URLSession
    private let onReadyChanged: (Bool) -> Void
    private let lock = NSLock()

    private var socketTask: URLSessionWebSocketTask?
    private var isOpen: Bool = false
    private var pingTask: Task<Void, Never>?

    init(session: URLSession, onReadyChanged: @escaping (Bool) -> Void) {
        self.session = session
        self.onReadyChanged = onReadyChanged
        super.init()
    }

    func connect(socketPath: String) {
        close()
        guard let url = URL(string: socketPath) else { return }
        let task = session.webSocketTask(with: url)
        task.delegate = self
        lock.lock()
        socketTask = task
        isOpen = false
        lock.unlock()
        task.resume()
        receiveLoop(for: task)
    }

    @discardableResult
    func sendButton(_ name: String) -> Bool {
        sendPayload("type:button\nname:\(name)\n\n")
    }

    @discardableResult
    func move(dx: Int, dy: Int, drag: Bool = false) -> Bool {
        sendPayload("type:move\ndx:\(dx)\ndy:\(dy)\ndown:\(drag ? 1 : 0)\n\n")
    }

    @discardableResult
    func click() -> Bool {
        sendPayload("type:click\n\n")
    }

    @discardableResult
    func scroll(dx: Int, dy: Int) -> Bool {
        sendPayload("type:scroll\ndx:\(dx)\ndy:\(dy)\n\n")
    }

    private func sendPayload(_ text: String) -> Bool {
        lock.lock()
        let task = socketTask
        let ready = isOpen
        lock.unlock()
        guard let task, ready else { return false }
        task.send(.string(text)) { [weak self] error in
            if error != nil {
                self?.handleFailure(for: task)
            }
        }
        return true
    }

    func close() {
        pingTask?.cancel()
        pingTask = nil
        lock.lock()
        let task = socketTask
        socketTask = nil
        isOpen = false
        lock.unlock()
        task?.cancel(with: .normalClosure, reason: nil)
        onReadyChanged(false)
    }

    private func handleFailure(for task: URLSessionWebSocketTask) {
        lock.lock()
        let isCurrent = (socketTask === task)
        if isCurrent {
            isOpen = false
            socketTask = nil
        }
        lock.unlock()
        if isCurrent {
            pingTask?.cancel()
            pingTask = nil
            task.cancel(with: .goingAway, reason: nil)
            onReadyChanged(false)
        }
    }

    private func startPingLoop(for task: URLSessionWebSocketTask) {
        pingTask?.cancel()
        pingTask = Task.detached(priority: .utility) { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 20_000_000_000)
                guard !Task.isCancelled else { break }
                guard let self else { break }
                let isCurrent = self.lock.withLock { self.socketTask === task && self.isOpen }
                guard isCurrent else { break }
                task.sendPing { [weak self] error in
                    if error != nil {
                        self?.handleFailure(for: task)
                    }
                }
            }
        }
    }

    private func receiveLoop(for task: URLSessionWebSocketTask) {
        task.receive { [weak self] result in
            guard let self else { return }
            switch result {
            case .success:
                self.receiveLoop(for: task)
            case .failure:
                self.handleFailure(for: task)
            }
        }
    }

    func urlSession(
        _ session: URLSession,
        webSocketTask: URLSessionWebSocketTask,
        didOpenWithProtocol protocol: String?
    ) {
        lock.lock()
        let isCurrent = (socketTask === webSocketTask)
        if isCurrent {
            isOpen = true
        }
        lock.unlock()
        if isCurrent {
            startPingLoop(for: webSocketTask)
            onReadyChanged(true)
        }
    }

    func urlSession(
        _ session: URLSession,
        webSocketTask: URLSessionWebSocketTask,
        didCloseWith closeCode: URLSessionWebSocketTask.CloseCode,
        reason: Data?
    ) {
        lock.lock()
        let isCurrent = (socketTask === webSocketTask)
        if isCurrent {
            isOpen = false
            socketTask = nil
        }
        lock.unlock()
        if isCurrent {
            pingTask?.cancel()
            pingTask = nil
            onReadyChanged(false)
        }
    }
}
