//
//  ConferenceName.swift
//  HackDifferent
//

import Foundation

/// Tells a conference by what it's called: "DEF CON 35", "THOTCON", "BSidesLV", "40C3". Reads whole words, so
/// "Second Saturday", "Silicon Slopes" and "Control Systems Night" aren't conferences.
enum ConferenceName {
    private static let words: Set<String> = [
        "con", "conf", "conference", "conferences", "convention", "summit", "congress", "ctf",
    ]

    /// Everyday words that end like a con's name.
    private static let notCons: Set<String> = [
        "icon", "silicon", "beacon", "falcon", "bacon", "deacon", "lexicon", "rubicon", "emoticon", "econ",
        "telecon", "neocon",
    ]

    static func matches(_ text: String) -> Bool {
        text.split(whereSeparator: { !$0.isLetter && !$0.isNumber }).contains { isConference(String($0)) }
    }

    private static func isConference(_ word: String) -> Bool {
        // "defcon35" is "defcon", but "40c3" needs its digits.
        let lowered = word.lowercased()
        if lowered.wholeMatch(of: /\d{2}c3/) != nil { return true }
        let name = String(lowered.reversed().drop(while: \.isNumber).reversed())
        // REcon is a conference; recon is a kind of work.
        if name == "recon" { return word.hasPrefix("REc") }
        return words.contains(name) || name.hasPrefix("bsides") || (name.hasSuffix("con") && !notCons.contains(name))
    }
}
