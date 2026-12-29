import Foundation
import UserNotifications

final class NotificationManager {
    static let shared = NotificationManager()
    private init() {}

    private let restTimerId = "qore.rest.timer"
    private let morningSleepId = "qore.reminder.morning"
    private let eveningStepsId = "qore.reminder.evening"

    func requestPermissionIfNeeded() async -> Bool {
        let center = UNUserNotificationCenter.current()
        let settings = await center.notificationSettings()
        if settings.authorizationStatus == .authorized { return true }
        return (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    func scheduleRestTimerFinished(inSeconds seconds: Int) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [restTimerId])
        let content = UNMutableNotificationContent()
        content.title = "Rest Complete"
        content.body = "Time for your next set."
        content.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: TimeInterval(max(1, seconds)), repeats: false)
        center.add(UNNotificationRequest(identifier: restTimerId, content: content, trigger: trigger))
    }

    func cancelRestTimer() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [restTimerId])
    }

    func syncReminders(_ prefs: ReminderPrefs) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [morningSleepId, eveningStepsId])

        if prefs.morningSleepEnabled {
            let content = UNMutableNotificationContent()
            content.title = "Morning Check-in"
            content.body = "Open Qore Health to review last night's sleep."
            content.sound = .default
            var comps = DateComponents()
            comps.hour = prefs.morningHour
            comps.minute = prefs.morningMinute
            let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: true)
            center.add(UNNotificationRequest(identifier: morningSleepId, content: content, trigger: trigger))
        }

        if prefs.eveningStepsEnabled {
            let content = UNMutableNotificationContent()
            content.title = "Evening Activity Check"
            content.body = "Check your daily steps and keep your streak alive."
            content.sound = .default
            var comps = DateComponents()
            comps.hour = prefs.eveningHour
            comps.minute = prefs.eveningMinute
            let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: true)
            center.add(UNNotificationRequest(identifier: eveningStepsId, content: content, trigger: trigger))
        }
    }
}
