import MoveSmoothCore
import UserNotifications

/// "10 minutes to go", "leave now", "get off next" and "your trip changed".
@MainActor
final class TripAlerts: NSObject, UNUserNotificationCenterDelegate {
    static let shared = TripAlerts()

    private let center = UNUserNotificationCenter.current()
    private var lastInstruction: Instruction?
    private let leaveIds = ["leave-soon", "leave-now"]

    func setUp() { center.delegate = self }

    func askPermission() async {
        _ = try? await center.requestAuthorization(options: [.alert, .sound])
    }

    func update(from before: TripSession?, to session: TripSession?) {
        guard let session else {
            center.removeAllPendingNotificationRequests()
            lastInstruction = nil
            return
        }
        scheduleLeaving(before, session)

        let guidance = Guide.shared.guidanceFor(session: session, now: session.updatedAt)
        if guidance.instruction != lastInstruction, guidance.instruction == .getOffNext || (guidance.instruction == .arrived && before != nil) {
            send("step", guidance.headline(session: session), guidance.detail(session: session))
        }
        lastInstruction = guidance.instruction

        if let reason = session.replanReason, before?.replanReason == nil {
            send("replan", reason.message(), "Tap to see new options from where you are.")
        }
    }

    /// iOS delivers these on time even if the app has been closed.
    private func scheduleLeaving(_ before: TripSession?, _ session: TripSession) {
        let leaveAt = session.stage == .beforeLeaving ? session.plan.leaveAt : nil
        let previous = before?.stage == .beforeLeaving ? before?.plan.leaveAt : nil
        guard leaveAt != previous || before?.plan.id != session.plan.id else { return }
        center.removePendingNotificationRequests(withIdentifiers: leaveIds)
        guard let leaveAt else { return }
        for (id, at) in zip(leaveIds, [leaveAt - 10 * 60_000, leaveAt]) where at > .now {
            let guidance = Guide.shared.guidanceFor(session: session, now: at)
            let wait = max(1, at.asDate.timeIntervalSinceNow)
            send(id, guidance.headline(session: session), guidance.detail(session: session), after: wait)
        }
    }

    private func send(_ id: String, _ title: String, _ body: String, after seconds: TimeInterval? = nil) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        content.interruptionLevel = .active
        let trigger = seconds.map { UNTimeIntervalNotificationTrigger(timeInterval: $0, repeats: false) }
        center.add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
    }

    /// Show alerts even while the app is open.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter, willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound]
    }
}
