//
//  ConferenceTests.swift
//  HackDifferentTests
//

import AudienceKit
import EventKit
import Foundation
@testable import HackDifferent
import Testing

@Suite("Conferences: names, dates, schedules, the stage and door codes")
struct ConferenceTests {
    private let calendar = Calendar.current

    /// A time on a day of August 2027, on this machine's clock.
    private func august(_ day: Int, _ hour: Int = 9, _ minute: Int = 0) -> Date {
        calendar.date(from: DateComponents(year: 2027, month: 8, day: day, hour: hour, minute: minute))!
    }

    private func defCon(sessions: [EventSummary] = [], links: [SocialLink] = []) -> ConferenceEvent {
        ConferenceEvent(id: "dc35", name: "DEF CON 35", startAt: august(5), endAt: august(8, 18),
                        sessions: sessions, socialLinks: links)
    }

    // MARK: Names

    @Test("Conferences by name", arguments: [
        "DEF CON 35", "defcon35", "THOTCON 0xF", "BSidesLV", "BSides Salt Lake City", "40C3", "REcon", "ShmooCon",
        "Hacker Summit", "Security Conference 2027", "Chaos Communication Congress",
    ])
    func conferenceNames(name: String) {
        #expect(ConferenceName.matches(name))
    }

    @Test("Everyday names with \"con\" in them aren't conferences", arguments: [
        "Second Saturday Open House", "Silicon Slopes Meetup", "Control Systems Night", "Icon Design Workshop",
        "Conversation Hour", "Recon Village Planning", "Falcon Firmware Night", "Console Hacking",
    ])
    func everydayNames(name: String) {
        #expect(!ConferenceName.matches(name))
        #expect(ConferenceEvent(id: "1", name: name).kind == .meetup)
    }

    @Test("An event with sessions is a conference, and its sessions aren't")
    func kindFromTheSchedule() {
        let talk = EventSummary(id: "t1", name: "Conference Badge Talk", startAt: august(5, 10))
        #expect(ConferenceEvent(id: "1", name: "Summer Gathering", sessions: [talk]).kind == .conference)

        let session = ConferenceEvent(talk, partOf: defCon().summary)
        #expect(session.kind == .meetup)
        #expect(session.badgeLabel == "Session")
        #expect(session.parentEvent?.name == "DEF CON 35")
        #expect(session.venueDisplayName.isEmpty)
    }

    // MARK: Dates

    @Test("A conference runs for days, and says which one it is")
    func multiDay() throws {
        let run = try #require(EventRun(start: august(5), end: august(8, 18)))
        #expect(run.dayCount() == 4)
        #expect(run.isMultiDay())
        #expect(run.progress(at: august(4)) == nil)
        #expect(run.progress(at: august(5, 9)) == "Day 1 of 4")
        #expect(run.progress(at: august(6, 12)) == "Day 2 of 4")
        #expect(run.progress(at: august(8, 18)) == nil)
        #expect(run.shortText().contains("5"))
        #expect(run.shortText().contains("8"))
    }

    @Test("A night that ends after midnight is one night")
    func lateNight() throws {
        let party = try #require(EventRun(start: august(6, 21), end: august(7, 2)))
        #expect(!party.isMultiDay())
        #expect(party.progress(at: august(7, 1)) == "Happening now")
        // Its hours only: no dates, though it crosses midnight.
        let hours = [party.start, august(7, 2)].map { $0.formatted(date: .omitted, time: .shortened) }
        #expect(party.hoursText() == hours.joined(separator: " – "))
        #expect(!party.hoursText().contains("2027"))

        // Listings that end at midnight don't take in the next day.
        let listed = try #require(EventRun(start: august(5, 0), end: august(9, 0)))
        #expect(listed.dayCount() == 4)
    }

    @Test("An event without a usable end never says it's on")
    func noEnd() throws {
        #expect(EventRun(start: nil, end: august(5)) == nil)
        for end in [nil, august(4)] {
            let run = try #require(EventRun(start: august(5), end: end))
            #expect(run.end == nil)
            #expect(run.progress(at: august(5, 10)) == nil)
            #expect(run.dayCount() == 1)
            #expect(run.hoursText() == run.start.formatted(date: .omitted, time: .shortened))
        }
    }

    // MARK: Schedule

    @Test("Sessions list by day, soonest first, unscheduled ones last")
    func scheduleDays() {
        let days = ScheduleDay.days(of: [
            EventSummary(id: "tba", name: "Surprise"),
            EventSummary(id: "fri-late", name: "Party", startAt: august(6, 21)),
            EventSummary(id: "thu", name: "Badges", startAt: august(5, 10)),
            EventSummary(id: "fri-early", name: "Keynote", startAt: august(6, 9)),
        ])
        #expect(days.map { $0.sessions.map(\.id) } == [["thu"], ["fri-early", "fri-late"], ["tba"]])
        #expect(days.last?.title == "Time to be announced")
        #expect(ScheduleDay.days(of: []).isEmpty)
    }

    // MARK: Stage

    @Test("The stage shows who's on, then who the host puts on next")
    func stageNow() {
        let lineup = VenueLineup(venueID: "v", venueName: "LVCC", entries: [
            LineupEntry(id: "done", title: "Opening", state: .done),
            LineupEntry(id: "on", title: "Keynote", state: .on),
            LineupEntry(id: "later", title: "Lockpicking", state: .upcoming),
            LineupEntry(id: "singer", role: .singer, title: "Karaoke", state: .upcoming),
            LineupEntry(id: "next", title: "Badge Talk", state: .upcoming),
        ], onStageID: "on", upNextID: "next")
        let stage = StageNow(lineup)
        #expect(stage.onNow?.id == "on")
        #expect(stage.upNext.map(\.id) == ["next", "later"])
        #expect(StageNow(lineup, limit: 1).upNext.map(\.id) == ["next"])
        #expect(StageNow(nil).isEmpty)
    }

    // MARK: Links

    @Test("Its own chats and albums come from its links")
    func communityLinks() {
        let event = defCon(links: [
            SocialLink(id: "1", handle: "defcon", provider: "discord", url: "https://discord.gg/defcon"),
            SocialLink(id: "2", handle: "#dc:matrix.org", provider: "matrix", url: "https://matrix.to/#/#dc:matrix.org"),
            SocialLink(id: "3", handle: "dc35", provider: "flickr", url: "https://flickr.com/photos/dc35"),
            SocialLink(id: "4", handle: "defcon", provider: "mastodon", url: "https://defcon.social/@defcon"),
        ])
        #expect(event.communityChats.map(\.id) == ["1", "2"])
        #expect(event.photoAlbums.map(\.id) == ["3"])
        #expect(event.discordLink?.webURL == URL(string: "https://discord.gg/defcon"))
    }

    // MARK: Calendar

    @Test("A conference goes into the calendar as whole days, a talk at its hours")
    func calendarEntry() {
        let store = EKEventStore()
        let conference = EKEvent(eventStore: store)
        conference.fill(from: defCon())
        #expect(conference.title == "DEF CON 35")
        #expect(conference.isAllDay)
        #expect(calendar.isDate(conference.startDate, inSameDayAs: august(5)))
        #expect(calendar.isDate(conference.endDate, inSameDayAs: august(8)))

        let talk = EKEvent(eventStore: store)
        talk.fill(from: ConferenceEvent(id: "t", name: "Badge Talk", startAt: august(5, 10)))
        #expect(!talk.isAllDay)
        #expect(talk.endDate == august(5, 11))
    }

    // MARK: Door codes

    @Test("Door codes come from the door's link, the app's link or by hand")
    func doorCodeInput() {
        #expect(DoorCodeInput.code(in: " https://hackdiffe.rent/door/AbCd3fGh\n") == "AbCd3fGh")
        #expect(DoorCodeInput.code(in: "hackdifferent://door/AbCd3fGh") == "AbCd3fGh")
        #expect(DoorCodeInput.code(in: "AbCd3fGh") == "AbCd3fGh")
        for other in ["", "short", "two words here", "https://hackdiffe.rent/events/AbCd3fGh",
                      "hackdifferent://event/AbCd3fGh", "hackdifferent://door/AbCd3fGh/x"] {
            #expect(DoorCodeInput.code(in: other) == nil)
        }
    }

    @Test("A door link opened before signing in keeps its code")
    @MainActor
    func waitingDoor() async {
        let model = AppModel(credentialStore: InMemoryCredentialStore())
        await model.openDoorLink("AbCd3fGh")
        #expect(model.waitingDoorCode == "AbCd3fGh")
        #expect(model.doorLinkError == nil)
        #expect(model.eventsPath.isEmpty)
    }

    @Test("Door codes are on: the app's own door link is taken, and other links are left alone")
    @MainActor
    func doorLinks() async throws {
        let model = AppModel(credentialStore: InMemoryCredentialStore())
        await model.open(try #require(URL(string: "hackdifferent://event/AbCd3fGh")))
        #expect(model.waitingDoorCode == nil)
        await model.open(try #require(URL(string: "hackdifferent://door/AbCd3fGh")))
        #expect(model.waitingDoorCode == "AbCd3fGh")
    }

    @Test("A right code that shows no event says why")
    func unopenedDoor() {
        #expect(DoorError(unopened: DoorEntry(event: nil, venue: nil, needsLocation: true)) == .notThere)
        #expect(DoorError(unopened: DoorEntry(event: nil, venue: nil, needsLocation: false)) == .nothingOn)
    }
}
