//
//  ReadableColors.swift
//  HackDifferent
//
//  Hack Different is dark-mode only. The system's dark indigo, blue and purple read at 2.8–4.8:1 on cards and on
//  their own tinted badges, under WCAG AA's 4.5:1 for text. These lighter tints keep each hue and measure at least
//  5:1 on secondarySystemBackground, tertiarySystemFill and an 18% wash of the system color over either.
//

import SwiftUI

extension Color {
    /// Text and icons in indigo (Discord, conference venues): 6.2:1 on cards.
    static let readableIndigo = Color(red: 0xA3 / 255, green: 0xA1 / 255, blue: 0xFF / 255)
    /// Text and icons in blue (meetups): 6.4:1 on cards.
    static let readableBlue = Color(red: 0x6C / 255, green: 0xB6 / 255, blue: 0xFF / 255)
    /// Text and icons in purple (conferences): 6.5:1 on cards.
    static let readablePurple = Color(red: 0xD6 / 255, green: 0x9B / 255, blue: 0xFF / 255)
}
