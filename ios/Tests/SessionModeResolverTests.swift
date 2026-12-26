import XCTest
@testable import SmartTVRemote

final class SessionModeResolverTests: XCTestCase {
    func testInitialModeBeforeConnect() {
        XCTAssertEqual(.classicRemote, SessionModeResolver.initialModeBeforeConnect(savedMode: nil))
        XCTAssertEqual(.classicRemote, SessionModeResolver.initialModeBeforeConnect(savedMode: .classicRemote))
        XCTAssertEqual(.classicRemote, SessionModeResolver.initialModeBeforeConnect(savedMode: .appContext))
        XCTAssertEqual(.classicRemote, SessionModeResolver.initialModeBeforeConnect(savedMode: .smartHub))
    }

    func testResolvesForLiveForegroundApp() {
        XCTAssertEqual(.classicRemote, SessionModeResolver.resolveForLiveForegroundApp(nil))
        XCTAssertEqual(.classicRemote, SessionModeResolver.resolveForLiveForegroundApp(""))
        XCTAssertEqual(.smartHub, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.home"))
        XCTAssertEqual(.classicRemote, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.livetv"))
        XCTAssertEqual(.classicRemote, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.hdmi1"))
        XCTAssertEqual(.appContext, SessionModeResolver.resolveForLiveForegroundApp("youtube.leanback.v4"))
        XCTAssertEqual(.appContext, SessionModeResolver.resolveForLiveForegroundApp("com.webos.app.browser"))
    }
}
