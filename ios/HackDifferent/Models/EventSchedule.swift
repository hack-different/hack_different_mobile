//
//  EventSchedule.swift
//  HackDifferent
//

import AudienceKit
import Foundation

/// When an event runs, as the app says it: a night by its time, a conference by its days.
struct EventRun: Hashable, Sendable {
    /// How long after midnight still counts as the night before, so a party that ends at 2 AM isn't two days long and
    /// a listing that ends at midnight doesn't take in the next day.
    private static let lateNight: TimeInterval = 6 * 3600

    let start: Date
    let end: Date?

    init?(start: Date?, end: Date?) {
        guard let start else { return nil }
        self.start = start
        self.end = end.flatMap { $0 > start ? $0 : nil }
    }

    /// Its last day, by a moment in it.
    private var lastDay: Date {
        guard let end else { return start }
        return max(start, end.addingTimeInterval(-Self.lateNight))
    }

    /// How many calendar days it covers.
    func dayCount(calendar: Calendar = .current) -> Int {
        let from = calendar.startOfDay(for: start), to = calendar.startOfDay(for: lastDay)
        return (calendar.dateComponents([.day], from: from, to: to).day ?? 0) + 1
    }

    func isMultiDay(calendar: Calendar = .current) -> Bool { dayCount(calendar: calendar) > 1 }

    /// Whether it's under way. One without an end never says so.
    func isOn(at now: Date) -> Bool {
        guard let end else { return false }
        return start <= now && now < end
    }

    /// "Day 2 of 4" or "Happening now" while it's under way; nil otherwise.
    func progress(at now: Date, calendar: Calendar = .current) -> String? {
        guard isOn(at: now) else { return nil }
        let days = dayCount(calendar: calendar)
        guard days > 1 else { return "Happening now" }
        let day = (calendar.dateComponents([.day], from: calendar.startOfDay(for: start),
                                           to: calendar.startOfDay(for: now)).day ?? 0) + 1
        return "Day \(min(day, days)) of \(days)"
    }

    /// For a row: "Aug 5 – 8, 2027" for several days, else its day and start time.
    func shortText(calendar: Calendar = .current) -> String {
        guard isMultiDay(calendar: calendar) else {
            return start.formatted(date: .abbreviated, time: .shortened)
        }
        return (start..<lastDay).formatted(Date.IntervalFormatStyle().month(.abbreviated).day().year())
    }

    /// For its page: the days with their weekdays, or the one day. Its hours are ``hoursText(calendar:)``.
    func dayText(calendar: Calendar = .current) -> String {
        guard isMultiDay(calendar: calendar) else {
            return start.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day().year())
        }
        return (start..<lastDay)
            .formatted(Date.IntervalFormatStyle().weekday(.abbreviated).month(.abbreviated).day().year())
    }

    /// "10:00 – 11:00 AM", or just when it starts without an end. Never dates: a party past midnight is
    /// "9:00 PM – 2:00 AM", where the system's own interval would spell out both days.
    func hoursText(calendar: Calendar = .current) -> String {
        let from = start.formatted(date: .omitted, time: .shortened)
        guard let end else { return from }
        guard calendar.isDate(start, inSameDayAs: end) else {
            return "\(from) – \(end.formatted(date: .omitted, time: .shortened))"
        }
        return (start..<end).formatted(date: .omitted, time: .shortened)
    }
}

/// A conference's sessions on one day.
struct ScheduleDay: Hashable, Sendable, Identifiable {
    /// The start of the day; nil for sessions without a time yet.
    let day: Date?
    let sessions: [EventSummary]

    var id: Date { day ?? .distantFuture }

    var title: String {
        day?.formatted(.dateTime.weekday(.wide).month(.abbreviated).day()) ?? "Time to be announced"
    }

    /// Sessions by the day they start, soonest first, the ones without a time last.
    static func days(of sessions: [EventSummary], calendar: Calendar = .current) -> [ScheduleDay] {
        Dictionary(grouping: sessions) { $0.startAt.map { calendar.startOfDay(for: $0) } }
            .map { day, sessions in
                ScheduleDay(day: day, sessions: sessions.sorted {
                    ($0.startAt ?? .distantFuture, $0.name ?? "") < ($1.startAt ?? .distantFuture, $1.name ?? "")
                })
            }
            .sorted { $0.id < $1.id }
    }
}

/// What a venue's running order says while an event is on: who's on now, and who follows.
struct StageNow: Hashable, Sendable {
    let onNow: LineupEntry?
    let upNext: [LineupEntry]

    var isEmpty: Bool { onNow == nil && upNext.isEmpty }

    init(_ lineup: VenueLineup?, limit: Int = 4) {
        let entries = (lineup?.entries ?? []).filter { !$0.isSinger }
        let onNow = entries.first { $0.id == lineup?.onStageID }
        let waiting = entries.filter { $0.state == .upcoming && $0.id != onNow?.id }
        // What advancing puts on next goes first, wherever it stands in the running order.
        let next = waiting.first { $0.id == lineup?.upNextID }
        self.onNow = onNow
        self.upNext = Array(((next.map { [$0] } ?? []) + waiting.filter { $0.id != next?.id }).prefix(limit))
    }
}

/// A private event's door code, from whatever someone gives the app: the door's link, scanned or pasted, this app's own
/// link, or the code typed by hand.
enum DoorCodeInput {
    /// The code in `https://<site>/door/<code>`, `hackdifferent://door/<code>` or a bare code; nil for anything else.
    static func code(in text: String) -> String? {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if let code = DoorCode.code(inScanned: trimmed) { return code }
        if let url = URL(string: trimmed), url.scheme != nil { return code(in: url) }
        return isCode(trimmed) ? trimmed : nil
    }

    static func code(in url: URL) -> String? {
        if let code = DoorCode.code(in: url) { return code }
        guard url.scheme?.lowercased() == "hackdifferent", url.host()?.lowercased() == "door" else { return nil }
        let parts = url.path().split(separator: "/")
        guard parts.count == 1 else { return nil }
        let code = String(parts[0])
        return isCode(code) ? code : nil
    }

    private static func isCode(_ text: String) -> Bool {
        text.wholeMatch(of: /[A-Za-z0-9]{6,64}/) != nil
    }
}
