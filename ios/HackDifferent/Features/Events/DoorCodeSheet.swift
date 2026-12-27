//
//  DoorCodeSheet.swift
//  HackDifferent
//

import AudienceKit
import SwiftUI

/// Opens a private event with the code at its door, typed or pasted with its whole link.
struct DoorCodeSheet: View {
    @Environment(AppModel.self) private var appModel
    @Environment(\.dismiss) private var dismiss

    @State private var text = ""
    @State private var isOpening = false
    @State private var problem: String?

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Code or link", text: $text)
                        .font(.body.monospaced())
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .submitLabel(.go)
                        .onSubmit { Task { await open() } }
                        .accessibilityIdentifier("doorCode.field")
                } footer: {
                    if let problem {
                        Text(problem).foregroundStyle(.red)
                    } else {
                        Text("The code is on the sign at the door. Capital letters matter. Some events also check that you're there.")
                    }
                }
            }
            .navigationTitle("Door Code")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    if isOpening {
                        ProgressView()
                    } else {
                        Button("Open") { Task { await open() } }
                            .disabled(DoorCodeInput.code(in: text) == nil)
                    }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private func open() async {
        guard !isOpening else { return }
        guard let code = DoorCodeInput.code(in: text) else {
            problem = "That isn't a door code."
            return
        }
        isOpening = true
        problem = nil
        defer { isOpening = false }
        do {
            try await appModel.openDoor(code)
            dismiss()
        } catch {
            problem = (error as? AudienceKitError)?.message ?? error.localizedDescription
        }
    }
}
