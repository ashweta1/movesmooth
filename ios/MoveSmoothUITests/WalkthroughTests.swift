import XCTest

/// Taps through a whole trip the way a person would, on sample data, and saves a picture of each screen.
final class WalkthroughTests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments = ["-reset"]
        app.launch()
    }

    func testPlanAndFollowATrip() {
        picture("1-home")
        choose("Downtown Mountain View", in: "field-From")
        choose("Dandelion Chocolate, Valencia", in: "field-To")
        picture("2-ready")

        app.buttons["Show options"].tap()
        let options = app.buttons.matching(identifier: "option")
        XCTAssertTrue(options.firstMatch.waitForExistence(timeout: 10))
        XCTAssertGreaterThan(options.count, 1)
        picture("3-options")

        // The best balanced option goes by train, so it exercises every kind of step.
        options.firstMatch.tap()
        XCTAssertTrue(app.buttons["Track this trip"].waitForExistence(timeout: 5))
        picture("4-plan")
        app.buttons["Track this trip"].tap()
        answerPermissions()

        let confirm = app.buttons["confirm"]
        XCTAssertTrue(confirm.waitForExistence(timeout: 20))
        picture("5-trip")

        tapWhenVisible(app.buttons["12 min late"])
        XCTAssertTrue(app.staticTexts["Your times are updated."].waitForExistence(timeout: 5))
        app.swipeDown()
        picture("6-late")

        for step in 0 ..< 12 where confirm.label != "Finish" {
            tapWhenVisible(confirm)
            if step == 1 { app.swipeDown(); picture("7-next-step") }
        }
        XCTAssertEqual(confirm.label, "Finish")
        picture("8-arrived")
        confirm.tap()
        XCTAssertTrue(app.buttons["Show options"].waitForExistence(timeout: 5))
    }

    func testSettingsOpen() {
        app.buttons["Settings"].tap()
        XCTAssertTrue(app.staticTexts["Without a key, the app shows sample times."].waitForExistence(timeout: 5))
        picture("9-settings")
    }

    /// Reaches the real Google service with a made-up key, which proves the connection and the message work.
    func testWrongKeyIsExplained() {
        app.buttons["Settings"].tap()
        let key = app.secureTextFields.firstMatch
        XCTAssertTrue(key.waitForExistence(timeout: 5))
        key.tap()
        key.typeText("not-a-real-key")
        app.navigationBars.buttons.firstMatch.tap()
        choose("Downtown Mountain View", in: "field-From")
        choose("Dandelion Chocolate, Valencia", in: "field-To")
        app.buttons["Show options"].tap()
        let message = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Google didn't accept")).firstMatch
        XCTAssertTrue(message.waitForExistence(timeout: 20))
        picture("10-wrong-key")
    }

    private func choose(_ place: String, in field: String) {
        app.textFields[field].tap()
        let match = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", place)).firstMatch
        XCTAssertTrue(match.waitForExistence(timeout: 5), "No suggestion for \(place)")
        tapWhenVisible(match)
    }

    private func tapWhenVisible(_ element: XCUIElement) {
        for _ in 0 ..< 5 where !element.isHittable { app.swipeUp(velocity: .slow) }
        element.tap()
    }

    /// Notifications and location each show one system question.
    private func answerPermissions() {
        let system = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        for label in ["Allow", "Allow While Using App"] {
            let button = system.buttons[label]
            if button.waitForExistence(timeout: 8) { button.tap() }
        }
    }

    private func picture(_ name: String) {
        let shot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: shot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        // The simulator shares the Mac's disk, so the build can pick these up directly.
        let folder = URL(fileURLWithPath: "/tmp/movesmooth-shots")
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? shot.pngRepresentation.write(to: folder.appendingPathComponent("\(name).png"))
    }
}
