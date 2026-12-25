# Feature: Explaining add-ons

**Status:** built. Part of 1.0.0. Checked live on the TV emulator on 2026-12-25: the three places on the empty Home and on the page of the add-ons, and "What are add-ons?" from the address field, with the focus on "Done" and back on the link afterwards. Still to be seen live: the setup, a title without a stream add-on, the page on the phone and the `stremio://` links.

**Goal:** Somebody who has never heard of add-ons understands within a minute what is missing, and knows what to search for.

## What a newcomer does not know today

The setup asks for an "Add-on address" and explains nothing. These are the questions, in the order in which they come up:

1. **Why is the app empty?** DodoStream is the player and the library. What there is to watch comes from add-ons.
2. **What do I need?** Two things: something that knows titles (movies, series, posters), and something that has streams to play them. Many add-ons do only one of the two. That is the trap: with titles alone everything looks finished until nothing plays.
3. **Where do I get one?** From its own website. They speak the open Stremio protocol, so the words to search for are "Stremio add-ons".
4. **How does it get in here?** Every add-on has an address. Its website shows it, often behind "Install" or "Copy link".
5. **Why does it want to be configured?** Some ask for languages or a sign-in on their website first, and give a personal address at the end.

## What we build

### 1. Show what is missing instead of explaining it

A small line-up with three places, **Titles, Streams, Subtitles**, each with its icon. A place fills with the logo of the add-on that brings it. An empty one is outlined, and subtitles are marked as optional. The app reads this from the manifests, so it is always right and needs no reading.

It stands in the second step of the setup, on the empty Home, on the page of the add-ons and on the profiles page of the phone, one for every profile, and disappears once titles and streams are there. A title without any stream add-on says "You have no add-on for streams yet" with the button "Install add-on" in place of today's "No add-on has streams for this".

### 2. One short page, "What are add-ons?"

Behind a quiet link beside the address field, in the app and on the phone. One line names what is needed: one add-on for titles and one for streams; subtitles are optional. Three steps with pictures follow, one sentence each:

1. **Find.** Add-ons are made by other people and have their own websites. Search the web for "Stremio add-ons".
2. **Copy.** Copy the address behind "Install" or "Copy link". Some want to be configured first.
3. **Paste.** Paste it here. One for titles and one for streams, and you can start.

Below: "DodoStream has no content of its own."

### 3. Let the install button of the websites work

"Install" on the website of an add-on is usually a `stremio://` link. On a phone or tablet it can open DodoStream, which asks "Install …?" and is done, without copying. The blueprint promises this; it is not built yet.

## Limits

- No names of add-ons, no list, no link, no search inside the app. Only the general term.
- Nothing suggests what kind of streams somebody should look for.
- No tour, and nothing that has to be clicked away.
