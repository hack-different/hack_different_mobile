//
//  AppModel.swift
//  HackDifferent
//

import AudienceKit
import AudienceKitUI
import Foundation
import Observation

/// Composition root for Hack Different.
/// Holds the `AudienceKitClient`, `AudienceCable`, `BrandStore`, `SessionStore`, `LocationService`, and shared data state.
@MainActor
@Observable
public final class AppModel {
    public enum Tab: Hashable, Sendable {
        case events
        case spaces
        case chat
        case gitHub
        case passes
        case profile
    }

    public let configuration: AppConfiguration
    public let client: AudienceKitClient
    public let cable: AudienceCable
    public let api: HackDifferentAPI
    public let brand: BrandStore
    public let session: SessionStore
    public let location: LocationService

    public var selectedTab: Tab = .events
    /// What's open on the Events tab.
    public var eventsPath: [ConferenceEvent] = []
    /// Why a door link didn't open its event, to say so.
    public var doorLinkError: String?
    /// A door code opened before signing in, kept until they have.
    private(set) var waitingDoorCode: String?

    public private(set) var venues: [Venue] = []
    public private(set) var events: [ConferenceEvent] = []
    public private(set) var locales: [AudienceLocale] = []
    public private(set) var admissions: [Admission] = []
    /// The community's GitHub organization, repositories and projects; nil until the audience has a GitHub App.
    public private(set) var gitHub: GitHubCommunity?
    public private(set) var isLoadingCatalog = false
    public private(set) var catalogError: String?

    public init(
        configuration: AppConfiguration = .fromBundle(),
        credentialStore: any CredentialStore = SessionStore.credentialStore
    ) {
        self.configuration = configuration
        let client = AudienceKitClient(
            configuration: configuration.audienceKitConfiguration,
            credentialStore: credentialStore
        )
        self.client = client
        self.cable = client.makeCable()
        let api = HackDifferentAPI(client: client, configuration: configuration)
        self.api = api
        self.brand = BrandStore(client: client)
        self.session = SessionStore(client: client, api: api, configuration: configuration)
        self.location = LocationService(client: client)

        AudienceUpdates.configure(session: client, appName: "Hack Different")
    }

    public func start() async {
        location.refreshIfAuthorized()

        async let brandingTask: Void = brand.loadBranding()
        async let sessionTask: Void = session.start()
        _ = await (brandingTask, sessionTask)

        if session.isSignedIn {
            await refreshCatalog()
        }
    }

    public func refreshCatalog() async {
        guard !isLoadingCatalog else { return }
        isLoadingCatalog = true
        catalogError = nil
        defer { isLoadingCatalog = false }

        location.refreshIfAuthorized()

        async let venuesResult: Result<[Venue], any Error> = {
            do { return .success(try await client.venues()) }
            catch { return .failure(error) }
        }()
        async let eventsResult: Result<[ConferenceEvent], any Error> = {
            do { return .success(try await api.upcomingEvents()) }
            catch { return .failure(error) }
        }()
        async let localesResult: Result<[AudienceLocale], any Error> = {
            do { return .success(try await client.locales()) }
            catch { return .failure(error) }
        }()
        async let admissionsResult: [Admission]? = try? api.admissions()
        async let gitHubResult: GitHubCommunity? = try? client.gitHubCommunity()

        let (vRes, eRes, lRes, aRes) = await (venuesResult, eventsResult, localesResult, admissionsResult)
        gitHub = await gitHubResult

        var errors: [String] = []

        switch vRes {
        case .success(let v):
            venues = v.filter { !$0.hidden }
        case .failure(let error):
            errors.append((error as? AudienceKitError)?.message ?? error.localizedDescription)
        }

        switch eRes {
        case .success(let e):
            events = e.filter { !$0.isCanceled }
        case .failure(let error):
            errors.append((error as? AudienceKitError)?.message ?? error.localizedDescription)
        }

        switch lRes {
        case .success(let l) where !l.isEmpty:
            locales = l
        case .success, .failure:
            var derived: [AudienceLocale] = []
            var seen = Set<String>()
            for venue in venues where !seen.contains(venue.locale.id) {
                seen.insert(venue.locale.id)
                derived.append(venue.locale)
            }
            for event in events {
                if let locale = event.locale, !seen.contains(locale.id) {
                    seen.insert(locale.id)
                    derived.append(locale)
                }
            }
            if !derived.isEmpty {
                locales = derived
            }
        }

        if let aRes {
            admissions = aRes
        }

        location.updateFallbackClosestLocale(venues: venues, locales: locales)

        if venues.isEmpty && events.isEmpty, let firstError = errors.first {
            catalogError = firstError
        }
    }

    // MARK: - Door codes

    /// Opens a link to the app. Only a private event's door link does anything.
    func open(_ url: URL) async {
        guard AppFeatures.doorCodes, let code = DoorCodeInput.code(in: url) else { return }
        await openDoorLink(code)
    }

    /// Opens a door link's event, or keeps its code until the person has signed in.
    func openDoorLink(_ code: String) async {
        guard session.isSignedIn else {
            waitingDoorCode = code
            return
        }
        waitingDoorCode = nil
        do {
            try await openDoor(code)
        } catch {
            doorLinkError = (error as? AudienceKitError)?.message ?? error.localizedDescription
        }
    }

    func openWaitingDoor() async {
        if let code = waitingDoorCode { await openDoorLink(code) }
    }

    /// Opens a private event with the code at its door and shows it on the Events tab.
    func openDoor(_ code: String) async throws {
        var entry = try await enterDoorCode(code)
        if entry.needsLocation {
            // This one opens only for people who are also there: say where they are, then ask again.
            try await location.checkIn()
            entry = try await enterDoorCode(code)
        }
        guard let event = entry.event else { throw DoorError(unopened: entry) }
        eventsPath = [ConferenceEvent(EventSummary(id: event.id, name: event.name))]
        selectedTab = .events
    }

    private func enterDoorCode(_ code: String) async throws -> DoorEntry {
        do {
            return try await client.enterDoorCode(code)
        } catch let error as AudienceKitError where error.code == "undefinedField" {
            throw DoorError.unavailable
        }
    }

    public func refreshAdmissions() async {
        if let updated = try? await api.admissions() {
            admissions = updated
        }
    }

    public func updateEventRSVP(_ state: RSVPState, for eventID: String) async throws {
        let confirmed = try await api.setRSVP(state, forEvent: eventID)
        if let index = events.firstIndex(where: { $0.id == eventID }) {
            let previous = events[index].rsvpState
            events[index].rsvpState = confirmed
            if previous != .attending && confirmed == .attending {
                events[index].rsvpCount += 1
            } else if previous == .attending && confirmed != .attending {
                events[index].rsvpCount = max(0, events[index].rsvpCount - 1)
            }
        }
    }
}

/// Why a door code that the API took didn't open anything.
enum DoorError: LocalizedError {
    case notThere, nothingOn, unavailable

    /// Why a right code showed no event: it still needs them there, or its event is over.
    init(unopened entry: DoorEntry) {
        self = entry.needsLocation ? .notThere : .nothingOn
    }

    var errorDescription: String? {
        switch self {
        case .notThere: "This event only opens for people who are there. Try the code again at the door."
        case .nothingOn: "Nothing is on there right now."
        case .unavailable: "Door codes aren't available yet."
        }
    }
}
