import XCTest
import Shared

private final class SmokeHaptics: NSObject, Haptics {
    func success() {}
    func warning() {}
    func error() {}
}

final class SharedSmokeTests: XCTestCase {
    private static var koinStarted = false

    override func setUp() {
        super.setUp()
        if !Self.koinStarted {
            KoinIosKt.doInitKoinIos(
                baseUrl: "http://127.0.0.1:4010/",
                appVersion: "0.1.0-smoke",
                qrDomains: ["inventar.ttpu.uz"],
                scanFeedback: SmokeHaptics()
            )
            Self.koinStarted = true
        }
    }

    func testLoginViewModelEmitsInitialStateOverSkieAsyncSequence() async {
        let scope = IosScreenScope()
        defer { scope.clear() }

        let vm = scope.login()
        var received: LoginUiState?
        for await state in vm.state {
            received = state
            break
        }

        let initial = try? XCTUnwrap(received, "Expected initial LoginUiState from SKIE AsyncSequence")
        XCTAssertEqual(initial?.stage, .credentials)
        XCTAssertEqual(initial?.username, "")
        XCTAssertEqual(initial?.password, "")
        XCTAssertEqual(initial?.isSubmitting, false)
        XCTAssertEqual(initial?.canSubmit, false)
        XCTAssertNil(initial?.error)
    }
}
