//
//  ChatHubScreen.swift
//  HackDifferent
//

import AudienceKit
import SwiftUI

struct ChatHubScreen: View {
    @Environment(AppModel.self) private var appModel
    @Environment(\.openURL) private var openURL
    @State private var customDiscordInvite = ""
    @State private var showingDiscordPrompt = false

    @State private var query = ""
    @State private var mineOnly = false
    @State private var mine: Set<String>?
    @State private var loadFailed = false

    private var search: String { query.trimmingCharacters(in: .whitespacesAndNewlines) }

    private func matches(_ string: String) -> Bool {
        search.isEmpty || string.localizedCaseInsensitiveContains(search)
    }

    private var eventDiscordLinks: [DiscordChannelLink] {
        var seen = Set<String>()
        return appModel.events.compactMap(\.discordLink).filter {
            $0.webURL.scheme == "https" &&
                ["discord.com", "discord.gg", "www.discord.com", "www.discord.gg"].contains($0.webURL.host?.lowercased() ?? "") &&
                matches($0.title) && seen.insert($0.id).inserted
        }
    }

    private var eventRooms: [ChatRoomTarget] {
        guard !search.isEmpty else { return [] }
        var seen = Set<String>()
        return appModel.events.compactMap { event in
            guard matches(event.name), let venue = event.venue, seen.insert(venue.id).inserted else { return nil }
            return .venue(id: venue.id, name: venue.name, subtitle: event.name, discordLink: event.discordLink)
        }
    }

    private var tribeRooms: some View {
        Section {
            if appModel.session.currentUser != nil {
                Toggle("My tribes only", isOn: $mineOnly)
                    .task(id: mineOnly) {
                        guard mineOnly else { return }
                        loadFailed = false
                        mine = nil
                        do {
                            let tribes = try await appModel.client.tribes()
                            guard !Task.isCancelled else { return }
                            mine = Set(tribes.mine.map { $0.tag.id.lowercased() })
                        } catch {
                            if !Task.isCancelled { loadFailed = true }
                        }
                    }
            }
            let rooms = TribeChannel.directory.filter { $0.matches(search, selected: mineOnly ? mine : nil) }
            if mineOnly && mine == nil {
                if loadFailed {
                    Text("Couldn’t load your tribes. Turn the filter off and on to retry.")
                } else {
                    ProgressView("Loading tribes…")
                }
            } else if rooms.isEmpty {
                Text("No matching tribe channels.").foregroundStyle(.secondary)
            } else {
                ForEach(rooms) { room in
                    Link(destination: room.url) {
                        HStack {
                            Label(room.name, systemImage: "number")
                            Spacer()
                            Image(systemName: "arrow.up.right").font(.caption)
                        }
                    }
                }
            }
        } header: {
            Text("Tribes on Discord")
        } footer: {
            Text("These channels are public to the server. Filtering here doesn’t assign a Discord role.")
        }
    }

    var body: some View {
        let venues = appModel.venues.filter {
            matches([$0.name, $0.locale.name, $0.locale.label].compactMap { $0 }.joined(separator: " "))
        }
        let locales = appModel.locales.filter {
            matches(([$0.name, $0.label].compactMap { $0 } + ($0.cityNames ?? [])).joined(separator: " "))
        }
        return NavigationStack {
            List {
                if search.isEmpty {
                    Section("Hack Different") {
                        Link("Open #general", destination: TribeChannel.discord("1559605631223079015"))
                        Link("Community rules", destination: TribeChannel.discord("1559621020237832314"))
                        Link("Join the server", destination: URL(string: "https://discord.gg/nUZC4aCM9r")!)
                        Button("Use another invite") { showingDiscordPrompt = true }
                        DisclosureGroup("Ask Hacky") {
                            Link("Pinned command guide", destination: TribeChannel.commandGuide)
                            Link("Pinned tribe directory", destination: TribeChannel.tribeGuide)
                            Text("Try /help for a walkthrough or /rules for guidelines. Use /whatis for a private lookup and /wtfis to share the answer.")
                            Text("Copy a message link and use /report in that channel. Reviewers can see who reported it.")
                        }
                    }
                }
                tribeRooms.id(appModel.session.currentUser?.id)
                if !eventRooms.isEmpty {
                    Section("Event venue chats") {
                        ForEach(eventRooms) { room in
                            NavigationLink(value: room) {
                                VStack(alignment: .leading) {
                                    Text(room.subtitle ?? room.displayName)
                                    Text(room.displayName).font(.caption).foregroundStyle(.secondary)
                                }
                            }
                        }
                    }
                }
                if !eventDiscordLinks.isEmpty {
                    Section("Event Discords") {
                        ForEach(eventDiscordLinks) { link in
                            Link(link.title, destination: link.webURL)
                        }
                    }
                }

                // Venue & Con Live Chat Rooms (AudienceCable)
                Section {
                    if venues.isEmpty {
                        Text(search.isEmpty ? "No venues loaded yet." : "No matching venues.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(venues) { venue in
                            let category = SpaceCategory.classify(tags: venue.tags, name: venue.name)
                            let target = ChatRoomTarget.venue(
                                id: venue.id,
                                name: venue.name,
                                subtitle: category == .conferenceVenue ? "Conference Venue Room" : "Hackerspace Room",
                                discordLink: nil
                            )
                            NavigationLink(value: target) {
                                HStack(spacing: 12) {
                                    Image(systemName: category == .conferenceVenue ? "person.3.sequence.fill" : "cpu.fill")
                                        .font(.title3)
                                        .foregroundStyle(.tint)
                                        .frame(width: 32)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(venue.name)
                                            .font(.subheadline.weight(.semibold))
                                        Text(venue.locale.name ?? venue.locale.label ?? "Live Room")
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                }
                                .padding(.vertical, 2)
                            }
                            .accessibilityIdentifier("chat.row")
                        }
                    }
                } header: {
                    Text("Hackerspace & Conference Rooms")
                } footer: {
                    Text("Each hackerspace and conference venue hosts its own real-time AudienceKit chat room.")
                }

                // Regional Locale Chat Rooms
                if !locales.isEmpty {
                    Section("Regional Hacker Rooms") {
                        ForEach(locales) { locale in
                            let name = locale.name ?? locale.label ?? "Regional Chat"
                            let target = ChatRoomTarget.locale(id: locale.id, name: name)
                            NavigationLink(value: target) {
                                Label {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(name)
                                            .font(.subheadline.weight(.semibold))
                                        if let cities = locale.cityNames, !cities.isEmpty {
                                            Text(cities.joined(separator: ", "))
                                                .font(.caption)
                                                .foregroundStyle(.secondary)
                                                .lineLimit(1)
                                        }
                                    }
                                } icon: {
                                    Image(systemName: "globe.americas.fill")
                                        .foregroundStyle(.teal)
                                }
                            }
                            .accessibilityIdentifier("chat.row")
                        }
                    }
                }
            }
            .navigationTitle("Chat")
            .searchable(text: $query, prompt: "Tribes, events, venues or cities")
            .onChange(of: appModel.session.currentUser?.id) {
                mineOnly = false
                mine = nil
            }
            .refreshable {
                await appModel.refreshCatalog()
            }
            .navigationDestination(for: ChatRoomTarget.self) { target in
                RoomChatScreen(room: target)
            }
            .alert("Join Con or Space Discord", isPresented: $showingDiscordPrompt) {
                TextField("Invite code or URL (e.g. defcon)", text: $customDiscordInvite)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                Button("Cancel", role: .cancel) {
                    customDiscordInvite = ""
                }
                Button("Open in Discord") {
                    if let url = TribeChannel.invite(customDiscordInvite) { openURL(url) }
                    customDiscordInvite = ""
                }
                .disabled(TribeChannel.invite(customDiscordInvite) == nil)
            } message: {
                Text("Enter a Discord invite code or URL for your conference or hackerspace.")
            }
        }
    }
}
