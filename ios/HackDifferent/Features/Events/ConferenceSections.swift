//
//  ConferenceSections.swift
//  HackDifferent
//

import AudienceKit
import SwiftUI

/// A label with its icon right beside its words. In a list, the system's own style lines icons up in a wide column,
/// which leaves gaps in badges and in a row's small print.
struct CompactLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.icon
            configuration.title
        }
    }
}

extension LabelStyle where Self == CompactLabelStyle {
    static var compact: CompactLabelStyle { CompactLabelStyle() }
}

/// One session on a conference's schedule: its hours and name.
struct SessionRow: View {
    let session: EventSummary
    let now: Date

    private var run: EventRun? { EventRun(start: session.startAt, end: session.endAt) }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 8) {
                if let run {
                    Text(run.hoursText())
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                    if run.isOn(at: now) {
                        Text("On now")
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(.green)
                    }
                }
            }
            Text(session.name ?? "Untitled Session")
                .font(.subheadline.weight(.semibold))
        }
        .accessibilityElement(children: .combine)
    }
}

/// Who's on stage at the venue now, and who follows.
struct StageNowSection: View {
    let stage: StageNow
    let venueName: String

    var body: some View {
        Section("On Stage at \(venueName)") {
            if let entry = stage.onNow {
                row(entry, label: "On now", color: .green)
                    .accessibilityIdentifier("event.stage.now")
            }
            ForEach(stage.upNext) { entry in
                row(entry, label: entry.id == stage.upNext.first?.id ? "Up next" : "Later", color: .secondary)
            }
        }
    }

    private func row(_ entry: LineupEntry, label: String, color: Color) -> some View {
        HStack(alignment: .firstTextBaseline) {
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(color)
                Text(entry.displayName)
                    .font(.subheadline.weight(.semibold))
                if let speakers = speakers(entry) {
                    Text(speakers)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            Spacer()
            if let startsAt = entry.startsAt {
                Text(startsAt, style: .time)
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(.secondary)
            }
        }
        .accessibilityElement(children: .combine)
    }

    /// Who's giving it, unless its title already is their names.
    private func speakers(_ entry: LineupEntry) -> String? {
        let names = entry.people.compactMap(\.name).filter { !$0.isEmpty }.formatted(.list(type: .and, width: .short))
        return names.isEmpty || names == entry.displayName ? nil : names
    }
}

/// Says once that the person is at the venue, so it takes their questions and votes.
struct CheckInButton: View {
    @Environment(AppModel.self) private var appModel

    let venueID: String
    let venueName: String

    @State private var isCheckingIn = false
    @State private var isHere = false
    @State private var problem: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Button {
                Task { await checkIn() }
            } label: {
                HStack {
                    Label(isHere ? "You're checked in" : "Check in at \(venueName)",
                          systemImage: isHere ? "checkmark.circle.fill" : "location.circle")
                    Spacer()
                    if isCheckingIn { ProgressView() }
                }
            }
            .disabled(isCheckingIn || isHere)
            .accessibilityIdentifier("event.checkIn")
            if let problem {
                Text(problem)
                    .font(.caption)
                    .foregroundStyle(.red)
            }
        }
    }

    private func checkIn() async {
        isCheckingIn = true
        problem = nil
        defer { isCheckingIn = false }
        do {
            let place = try await appModel.location.checkIn()
            isHere = place.venue?.id.lowercased() == venueID.lowercased()
            if !isHere { problem = "You don't seem to be at \(venueName) yet. Try again once you're inside." }
        } catch {
            problem = (error as? AudienceKitError)?.message ?? error.localizedDescription
        }
    }
}
