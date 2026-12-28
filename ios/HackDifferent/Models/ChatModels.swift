//
//  ChatModels.swift
//  HackDifferent
//

import AudienceKit
import Foundation

/// Identifies a live chat room on AudienceCable: either a Venue (hackerspace / con venue) or a Locale.
public enum ChatRoomTarget: Hashable, Sendable, Identifiable {
    case venue(id: String, name: String, subtitle: String?, discordLink: DiscordChannelLink?)
    case locale(id: String, name: String)

    public var id: String {
        switch self {
        case let .venue(id, _, _, _): "venue:\(id)"
        case let .locale(id, _): "locale:\(id)"
        }
    }

    public var recordID: String {
        switch self {
        case let .venue(id, _, _, _), let .locale(id, _): id
        }
    }

    public var displayName: String {
        switch self {
        case let .venue(_, name, _, _), let .locale(_, name): name
        }
    }

    public var subtitle: String? {
        switch self {
        case let .venue(_, _, subtitle, _): subtitle
        case .locale: "Regional Hacker Chat"
        }
    }

    public var discordLink: DiscordChannelLink? {
        switch self {
        case let .venue(_, _, _, discord): discord
        case .locale: nil
        }
    }

    /// The SDK's room for this target. IDs are sent lowercased, as the API stores them.
    public var room: ChatRoom {
        switch self {
        case let .venue(id, _, _, _): .venue(id: id.lowercased())
        case let .locale(id, _): .locale(id: id.lowercased())
        }
    }
}

extension ChatMessage {
    /// Who sent it, for display.
    public var senderName: String { name ?? "Hacker" }
}

extension ChatRosterPerson {
    /// Their name, for display.
    public var displayName: String { name ?? "Hacker" }
}

struct TribeChannel: Decodable, Identifiable {
    let name: String
    let tribeId: String
    let channel: String
    let channelId: String
    var id: String { tribeId }
    var url: URL { Self.discord(channelId) }

    static let commandGuide = discord("1559605631223079015").appendingPathComponent("1585198601636946110")
    static let tribeGuide = discord("1559622022705717300").appendingPathComponent("1585198604090605590")

    static func discord(_ channel: String) -> URL {
        URL(string: "https://discord.com/channels/1559605630417764485")!.appendingPathComponent(channel)
    }

    static let directory: [TribeChannel] = {
        guard let file = Bundle.main.url(forResource: "TribeChannels", withExtension: "json"),
              let data = try? Data(contentsOf: file) else { return [] }
        return (try? JSONDecoder().decode([TribeChannel].self, from: data)) ?? []
    }()

    func matches(_ search: String, selected: Set<String>?) -> Bool {
        guard selected?.contains(tribeId.lowercased()) ?? true else { return false }
        return search.isEmpty || "\(name) #\(channel)".localizedCaseInsensitiveContains(search)
    }

    static func invite(_ input: String) -> URL? {
        let code = input.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: #"^https://(?:www\.)?(?:discord\.gg/|discord\.com/invite/)"#,
                                  with: "", options: [.regularExpression, .caseInsensitive])
        guard code.range(of: #"^[a-zA-Z0-9_-]{1,100}$"#, options: .regularExpression) != nil else { return nil }
        return URL(string: "https://discord.gg/\(code)")
    }
}
