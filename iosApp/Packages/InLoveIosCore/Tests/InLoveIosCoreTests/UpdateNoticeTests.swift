import XCTest
@testable import InLoveIosCore

final class UpdateNoticeTests: XCTestCase {

    private func v(_ text: String) -> VersionText {
        VersionText(text)!
    }

    func testShouldShowNoticeWithInt() {
        XCTAssertTrue(shouldShowNotice(installed: 1, store: 3, minVersion: 2, dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: 2, store: 3, minVersion: 2, dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: 3, store: 3, minVersion: 2, dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: 1, store: nil, minVersion: 2, dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: 1, store: 1, minVersion: 2, dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: 1, store: 3, minVersion: 2, dismissedFor: 2))
        XCTAssertTrue(shouldShowNotice(installed: 1, store: 3, minVersion: 2, dismissedFor: 1))
    }

    func testShouldShowNoticeWithVersionText() {
        XCTAssertTrue(shouldShowNotice(installed: v("1.0"), store: v("1.2"), minVersion: v("1.1"), dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: v("1.1.0"), store: v("1.2"), minVersion: v("1.1"), dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: v("1.0"), store: nil, minVersion: v("1.1"), dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: v("1.0"), store: v("1.0.9"), minVersion: v("1.1"), dismissedFor: nil))
        XCTAssertFalse(shouldShowNotice(installed: v("1.0"), store: v("1.2"), minVersion: v("1.1"), dismissedFor: v("1.1.0")))
        XCTAssertTrue(shouldShowNotice(installed: v("1.0"), store: v("1.2"), minVersion: v("1.1"), dismissedFor: v("1.0.5")))
    }

    func testIsDue() {
        let now: Int64 = 10 * noticePeriodMs
        XCTAssertTrue(isDue(lastMs: nil, nowMs: now))
        XCTAssertTrue(isDue(lastMs: now - noticePeriodMs, nowMs: now))
        XCTAssertFalse(isDue(lastMs: now - noticePeriodMs + 1, nowMs: now))
        XCTAssertTrue(isDue(lastMs: now + 1, nowMs: now))
    }

    func testVersionTextOrderingAndEquality() {
        XCTAssertTrue(v("1.1.0") > v("1.0.1"))
        XCTAssertTrue(v("1.10") > v("1.9"))
        XCTAssertEqual(v("1.1"), v("1.1.0"))
        XCTAssertEqual(v("1.1").hashValue, v("1.1.0").hashValue)
        XCTAssertNotNil(VersionText("1.1.0.0"))
    }

    func testVersionTextRejectsMalformedInput() {
        for bad in ["1.a", "", "1..2", "-1", " 1", "1.0.0.0.0", String(repeating: "9", count: 30) + ".0"] {
            XCTAssertNil(VersionText(bad), bad)
        }
    }
}
