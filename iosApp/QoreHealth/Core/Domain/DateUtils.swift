import Foundation

enum DateUtils {
    private static let isoDateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd"
        return f
    }()

    private static let shortMonthDayFormatter: DateFormatter = {
        let f = DateFormatter()
        f.setLocalizedDateFormatFromTemplate("MMMd")
        return f
    }()

    private static let weekdayShortFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "EEE"
        return f
    }()

    private static let greetingDateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.setLocalizedDateFormatFromTemplate("EEEMMMd")
        return f
    }()

    private static let timeFormatter: DateFormatter = {
        let f = DateFormatter()
        f.timeStyle = .short
        f.dateStyle = .none
        return f
    }()

    private static let monthYearFormatter: DateFormatter = {
        let f = DateFormatter()
        f.setLocalizedDateFormatFromTemplate("MMMMyyyy")
        return f
    }()

    static func nowEpochMs() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000.0)
    }

    static func date(fromEpochMs ms: Int64) -> Date {
        Date(timeIntervalSince1970: Double(ms) / 1000.0)
    }

    static func isoDateString(from date: Date = Date(), timeZone: TimeZone = .current) -> String {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = timeZone
        f.dateFormat = "yyyy-MM-dd"
        return f.string(from: date)
    }

    static func date(fromIso iso: String, timeZone: TimeZone = .current) -> Date? {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = timeZone
        f.dateFormat = "yyyy-MM-dd"
        return f.date(from: iso)
    }

    static func offsetIsoDate(_ baseIso: String, byDays days: Int, timeZone: TimeZone = .current) -> String? {
        guard let d = date(fromIso: baseIso, timeZone: timeZone) else { return nil }
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        guard let next = cal.date(byAdding: .day, value: days, to: d) else { return nil }
        return isoDateString(from: next, timeZone: timeZone)
    }

    static func localEpochDateIso(_ localEpochSeconds: Int64) -> String {
        let d = Date(timeIntervalSince1970: TimeInterval(localEpochSeconds))
        return isoDateString(from: d, timeZone: TimeZone(secondsFromGMT: 0)!)
    }

    static func shortMonthDay(iso: String) -> String {
        guard let d = date(fromIso: iso) else { return iso }
        return shortMonthDayFormatter.string(from: d)
    }

    static func shortMonthDay(epochMs: Int64) -> String {
        shortMonthDayFormatter.string(from: date(fromEpochMs: epochMs))
    }

    static func weekdayShort(iso: String) -> String {
        guard let d = date(fromIso: iso) else { return iso }
        return weekdayShortFormatter.string(from: d)
    }

    static func greetingDate(_ date: Date = Date()) -> String {
        greetingDateFormatter.string(from: date)
    }

    static func timeString(epochMs: Int64) -> String {
        timeFormatter.string(from: date(fromEpochMs: epochMs))
    }

    static func monthYearLabel(_ date: Date = Date()) -> String {
        monthYearFormatter.string(from: date)
    }

    static func timeGreeting(_ date: Date = Date()) -> String {
        let hour = Calendar.current.component(.hour, from: date)
        switch hour {
        case 5..<12: return "Good morning"
        case 12..<17: return "Good afternoon"
        case 17..<22: return "Good evening"
        default: return "Good night"
        }
    }

    static func timeGreetingSymbol(_ date: Date = Date()) -> String {
        let hour = Calendar.current.component(.hour, from: date)
        switch hour {
        case 5..<12: return "sunrise.fill"
        case 12..<17: return "sun.max.fill"
        case 17..<22: return "sunset.fill"
        default: return "moon.stars.fill"
        }
    }

    static func timeGreetingSubtitle(_ date: Date = Date()) -> String {
        let hour = Calendar.current.component(.hour, from: date)
        switch hour {
        case 5..<12: return "Fresh start — ready for today."
        case 12..<17: return "Keep your momentum going."
        case 17..<22: return "Winding down your day."
        default: return "Rest up and recharge for tomorrow."
        }
    }

    static func formatDurationMinutes(_ totalMinutes: Int) -> String {
        let m = max(0, totalMinutes)
        let h = m / 60
        let rem = m % 60
        if h == 0 { return "\(rem)m" }
        if rem == 0 { return "\(h)h" }
        return "\(h)h \(rem)m"
    }

    static func formatDistanceKm(_ meters: Double) -> String {
        let km = max(0, meters) / 1000.0
        return String(format: "%.1f km", km)
    }

    static func formatSteps(_ value: Int) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        return formatter.string(from: NSNumber(value: value)) ?? "\(value)"
    }

    static func relativeTime(epochMs: Int64?) -> String {
        guard let epochMs else { return "Never" }
        let deltaSec = max(0, Int((nowEpochMs() - epochMs) / 1000))
        if deltaSec < 60 { return "Just now" }
        let min = deltaSec / 60
        if min < 60 { return "\(min)m ago" }
        let hr = min / 60
        if hr < 24 { return "\(hr)h ago" }
        let days = hr / 24
        return "\(days)d ago"
    }
}
