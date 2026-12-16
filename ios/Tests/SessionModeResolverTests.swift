import XCTest
@testable import SmartTVRemote

final class SessionModeResolverTests: XCTestCase {
    func testInitialModeBeforeConnect() {
        XCTAssertEqual(.smartHub, SessionModeResolver.initialModeBeforeConnect(savedMode: nil))
        XCTAssertEqual(.classicRemote, SessionModeResolver.initialModeBeforeConnect(savedMode: .classicRemote))
        XCTAssertEqual(.appContext, SessionModeResolver.initialModeBeforeConnect(savedMode: .appContext))
    }

    func testResolvesForLiveForegroundApp() {
        XCTAssertEqual(.smartHub, SessionModeResolver.resolveForLiveForegroundApp(nil))
        XCTAssertEqual(.smartHub, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.home"))
        XCTAssertEqual(.classicRemote, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.livetv"))
        XCTAssertEqual(.appContext, SessionModeResolver.resolveForLiveForegroundApp("youtube.leanback.v4"))
        XCTAssertEqual(.appContext, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.browser"))
    }
}
