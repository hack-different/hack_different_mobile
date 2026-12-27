//
//  AddToCalendarSheet.swift
//  HackDifferent
//

import EventKit
import EventKitUI
import SwiftUI

/// Apple's own event editor, filled in with a conference, session or meetup. The person picks the calendar and saves,
/// so the app never asks for calendar access.
struct AddToCalendarSheet: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var dismiss
    let event: ConferenceEvent

    func makeUIViewController(context: Context) -> EKEventEditViewController {
        let store = EKEventStore()
        let entry = EKEvent(eventStore: store)
        entry.fill(from: event)
        let editor = EKEventEditViewController()
        editor.eventStore = store
        editor.event = entry
        editor.editViewDelegate = context.coordinator
        return editor
    }

    func updateUIViewController(_ controller: EKEventEditViewController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(dismiss: dismiss) }

    @MainActor
    final class Coordinator: NSObject, @preconcurrency EKEventEditViewDelegate {
        private let dismiss: DismissAction

        init(dismiss: DismissAction) { self.dismiss = dismiss }

        func eventEditViewController(_ controller: EKEventEditViewController,
                                     didCompleteWith action: EKEventEditViewAction) {
            dismiss()
        }
    }
}

extension EKEvent {
    /// A conference's days go in as all-day; anything else at its hours, an hour long when it has no end.
    func fill(from event: ConferenceEvent, calendar: Calendar = .current) {
        guard let run = EventRun(start: event.startAt, end: event.endAt) else { return }
        title = event.name
        location = event.venue.map { [$0.name, $0.address].compactMap(\.self).joined(separator: ", ") }
        url = event.sourceUrl
        startDate = run.start
        if run.isMultiDay(calendar: calendar) {
            isAllDay = true
            endDate = calendar.date(byAdding: .day, value: run.dayCount(calendar: calendar) - 1, to: run.start)
        } else {
            endDate = run.end ?? run.start.addingTimeInterval(3600)
        }
    }
}
