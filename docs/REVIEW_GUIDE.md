# Hack Different: App Review guide

This is what App Review needs to try every part of Hack Different on iPhone and iPad (and Google Play's review on
Android), step by step, signed in with an App Review code instead of anyone's own account.

Hack Different is the community app for the Hack Different hacker community: its conferences and meetups, the
hackerspaces and venues they happen at, live chat rooms for each, the community's Discord, and the community's open
source work on GitHub. It is built on AudienceKit (audience `2416ce6c-f28a-4460-8b6f-840f3c0027c9`).

## Before submitting

- In the Hack Different console (Settings › App Review), App Review is on and there is a current code. The code is
  never written in this repository: paste it into the Notes below where it says **[App Review code]**.
- Turn App Review off again once the review is over if the code shouldn't stay live.

## Notes for App Review

Paste this into App Store Connect › App Review Information › Notes (and Play Console › App access).

> Hack Different is the community app for a hacker and security community: its conferences and local meetups, the
> hackerspaces they happen at, a live chat room for each, the community's Discord, and the community's open source
> projects on GitHub. Everything is free: the app has no purchases.
>
> To review it, sign in with the App Review code:
>
> 1. On the sign-in screen, tap **Have an App Review code?**, enter **[App Review code]** and tap **Sign In**. It
>    signs in to a review account. (Sign in with Apple, Google, Discord and GitHub are also offered; each signs in or
>    creates an account with that provider.) Signing in means agreeing to the terms of use, which allow no abusive
>    or objectionable content; the sign-in screen says so under the buttons.
> 2. **Events** lists upcoming conferences and meetups, with filters by kind. Open one to see its venue, organizers
>    and speakers, and RSVP **Going** or **Interested**. Conferences sold elsewhere link to their ticket seller.
> 3. **Spaces** lists hackerspaces and conference venues, nearest first once location is allowed (location is
>    optional; the app works without it). Open one for its address, schedule and links.
> 4. **Chat** has a live room for each space, conference and region, plus the community's Discord. Open a room and
>    post a message.
> 5. Touch and hold any message from someone else: **Report message** sends it to the community's admins with a
>    reason (they act within 24 hours), **Report message and block sender** does both, and **Block** stops the two of
>    you seeing each other's messages.
> 6. **Projects** shows the community's GitHub organization: its public repositories and its GitHub Projects boards,
>    read-only. **Connect GitHub** (here or on Profile) signs in to GitHub in a web page, through the community's
>    GitHub App "hack-different-bot", so Projects can also show the issues and pull requests assigned to you. It only
>    reads; nothing is changed on GitHub. Connecting is optional and needs your own GitHub account.
> 7. **Profile** shows your RSVPs, **Connect Discord** and **Connect GitHub** (both optional, both read-only), the
>    terms of use, the privacy policy, **Sign Out** and **Delete Account**. Delete Account asks first, then deletes
>    the profile, messages, RSVPs and passes and signs out. Please don't delete the review account: other reviewers
>    sign in with it.

## What each step covers

| Step | Where | What to check |
| --- | --- | --- |
| 1. Sign in | Sign-in screen | Apple, Google, Discord and GitHub buttons, the terms notice, and "Have an App Review code?"; the code signs in. |
| 2. Events | Events tab | The list loads; an event opens with organizers and speakers; RSVP Going / Interested. |
| 3. Spaces | Spaces tab | Spaces load with and without location; one opens with its address and links. |
| 4. Chat | Chat tab | Rooms list; a room opens and a message posts. |
| 5. Safety | A chat room | Touch and hold: Report message (with reasons), Report and block, Block. |
| 6. Projects | Projects tab | Repositories and boards load; Connect GitHub opens GitHub's sign-in for hack-different-bot. |
| 7. Profile | Profile tab | RSVPs, Connect Discord, Connect GitHub, Terms, Privacy, Sign Out, Delete Account (asks first). |

## Answers to common review questions

- **Guideline 4.8 (Sign in with Apple):** Sign in with Apple is offered on the same screen as Google, Discord and
  GitHub, with equal prominence.
- **Guideline 1.2 (user-generated content):** signing in means agreeing to terms that allow no objectionable content or abusive users; chat has Report with reasons,
  Block, and admins who act on reports within 24 hours.
- **Guideline 5.1.1(v) (account deletion):** Profile › Delete Account deletes the account from inside the app.
- **Connect GitHub and Connect Discord** are optional, read-only account links. They are OAuth sign-ins in a web page
  run by GitHub and Discord; the app never sees the password.
- **Location** is optional and only orders spaces and events by distance.
- **Payments:** the iOS app has no purchases. Conference tickets are sold by the conference's own seller, outside
  the app.
