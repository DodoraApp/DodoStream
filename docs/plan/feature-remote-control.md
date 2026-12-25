# Feature: Remote control

**Status:** done as planned; the rows of Home left the plan. Part of 1.0.0.

**Goal:** Set up the TV from any phone, without installing anything on it.

Binding: [blueprint](../architecture/blueprint.md#phone-remote-about-update) and [data architecture](../architecture/data-architecture.md).

## What the user gets

1. The TV shows a QR code. The camera of any phone, iPhone included, opens a page in the browser.
2. The page has the add-ons and the profiles, laid out for the phone. What is changed there changes on the TV at once. Text is typed on the phone, so the TV needs no text field of its own for it.
3. The first start of a TV offers the code right away, beside the first profile. Later it is in the settings under "Remote setup".
4. The page always says which TV it is connected to ("Connected to Living room"). In place of the code the TV then says that a phone is connected, and can disconnect it. The list of settings says so, too.

Some add-ons have a setup page made by their developer, where the user picks languages or signs in and gets a personal address at the end. On the phone this page opens in another tab; the user copies the address and pastes it into ours.

The picture of the TV is not mirrored: it costs weak devices too much, and a TV layout is tiny on a phone.

## Scope

- Add-ons: find, install, use per profile, order, uninstall
- Profiles: add and change name and avatar; what is missing for each profile

**Not in this feature:** the other settings, because most are switches that are easy to reach with the remote; starting or controlling playback from the phone ([roadmap](../roadmap.md)), the order and names of the rows on Home, access from outside the home network, syncing two devices.

## How it works

A web server in the app delivers the page and the API behind it, so both always fit together. No service of ours and no internet connection is needed between phone and TV.

- The TV stays the only place with data. It checks addresses, manifests and PINs with the code it already has; the page only asks and shows.
- There is no switch: the server runs while the page with the QR code is open and the app is in front, and goes on while a phone is connected. The screen stays on for that time, because the screensaver would send the app to the back.
- It listens only at the address of the device in the home network and refuses requests that call it by any other name. After a break it comes back at the same address.
- The QR code holds a code of six digits, which is also on screen for typing. It is new after five minutes, lets one phone in and works once. Five wrong ones end the invitation until the page is opened again.
- The phone gets a key for it that cannot be guessed, in a cookie that no script can read and no other site can use. One phone is connected at a time, until one side disconnects or the phone has not asked for anything for ten minutes. A page in the background asks for nothing.
- A profile with a PIN asks for it on the phone, too.
- Adding an add-on on the phone starts it for nobody; which profile uses it is chosen on the add-ons screen. The TV keeps its add-ons page; it shows the places for whoever is watching.
- A new profile on the phone starts without add-ons and does not change who is watching; the phone never changes who is watching. Theme, language, PIN settings and deleting stay on the TV.
- From Android 17 the TV has to ask for access to the home network. The page that shows the QR code says why.

**The connection is not encrypted.** A browser accepts no certificate for an address in the home network without a warning. Therefore the page never receives the full address of an installed add-on, which may hold a personal key. It knows an add-on by its number, and gets the way to its setup page only when that is nothing but the host. A newly typed address can be read by somebody in the same network.

## The page

The page is plain HTML, CSS and JavaScript without a build step, in `core/designsystem/src/commonMain/composeResources/files/remote`. **It decides nothing.** The app describes the screen in finished words: rows, choices, buttons, and the action behind each. The page draws that and sends back the action that was pressed. It knows neither add-ons nor profiles, so another page of the app needs little or no new code in the browser.

- `GET /api/screen` is what is there right now. The page asks every few seconds while it is visible. On the add-ons screen the short "What are add-ons?" guide is folded away, and the row of a closed add-on shows no avatars; who uses it are the choices inside.
- The bottom bar starts with Profiles, then Add-ons; a new phone starts on Profiles, and stays there after the first profile is created. The profiles screen adds a profile and changes name, color and symbol; a locked profile asks for its PIN first. Each profile shows its own three places, so one sees what is missing for whom. The first profile on the phone uses the same form with name, color and symbol.
- `POST /api/act/…` does one action, with the text somebody typed. The answer says what to show: a problem, a notice with "Undo", or the row to open.
- `:core:data` has the server and the pairing and only carries both. `:shared` decides what is in them, with the same code that the pages on the TV use: what a line below an add-on says, what can be done with it, and what came of an address.
- Texts, icons, fonts and the colors of the theme come from the app.

## Alternatives that were left out

- **The page in Compose Multiplatform.** It was tried with the page for add-ons on a real Android phone. It started quickly, and typing and scrolling worked, but **pasting did not**: Compose reads the clipboard through an interface that browsers offer only to encrypted pages. Pasting an address is what the page is for. It would also have added about 4.8 MB.
- **The app on the phone instead of a page.** Encrypted, and an add-on's setup page could lead straight back into the app. But an iPhone could not be used at all, and the phone would need an installation.
- **A page on GitHub Pages that connects to the TV.** Browsers block a page loaded over HTTPS from calling an unencrypted address in the home network. Chrome can ask the user for permission; Safari, as far as known, cannot (not tested). Ways around it need a relay server or certificates for every TV, run by us for good. The page would also have to support every older version of the app.

## Slices

Each is one commit with its own proof.

1. Server, its lifetime and access to the home network
2. Pairing, the state on both devices and disconnecting
3. API for add-ons
4. The page for add-ons, after the trial with Compose
5. The first start: the code beside the setup, and the first profile on the phone
6. Profiles

**Proof:** Wrong, expired and reused secrets are refused. No answer and no log holds the full address of an add-on. Live on a TV with an Android phone and an iPhone, as part of the complete pass before the release ([Way to 1.0](release-1.0.md)).
