# 白い熊 SimpleX — changelog

The fork’s own releases, newest on top. Upstream’s history is upstream’s `CHANGELOG.md`.

## 7.2.0-beta.0+005 — unreleased

### 白い熊 SimpleX
- Share-pill editor: violet is no longer among the swatches; eight remain. A pill that has it keeps it.
- Share dialog: a mail with a fixed receiver shows the direct targets too when it carries a file or a text; the target gets the files, or without files the text, never the address. Only an empty mail shows none.
- Share dialog: a file out of such a mail goes to the direct target with its own type, not as “message/rfc822”.

## 7.2.0-beta.0+004 — 2026-12-31

### 白い熊 SimpleX
- **Access to all files is asked for at the start**: every start from the launcher checks it once, on the first screen that is free (after the first-run pages, the app lock and any alert; never over a call, the lock screen or a share). Without it, a dialog asks at once: “Grant” opens Android’s page for this app, “Not now” goes on with Android’s picker and asks again at the next start. There is no “do not ask again” any more.
- The UI page, section “File dialog”, shows whether the access is granted; a tap grants it.
- Share dialog: a pill held with a still finger and let go opens its menu.
- Filters: a chip held with a still finger and let go says what it does, instead of switching its filter.
- The glyphs of the share-pill editor are read aloud as “Icon 1”, “Icon 2” … in the app’s language.

## 7.2.0-beta.0+003 — 2026-12-31

### 白い熊 SimpleX
- **Our own share dialog, for every share**: a text, a file of a chat, the diagnostics. Every app that takes what is shared is an outlined pill with its own icon, two columns on a wide screen. Hold and move a pill to change the order; hold and let go for its menu: edit, to the top, to the bottom, reset the order, hide the app. “Add…” is always last: it adds a destination inside another 白い熊 app (a Jami chat, a paired device) as a pill of its own, and brings hidden apps back. The list fades at its ends, with a scroll grip and a floating count; Cancel floats over it.
- **The editor of a share pill**: a live preview of the pill, its name, its icon (the app’s own, one of 25 glyphs, the icon of any installed app — searched by name or app ID, with 族 for the sister apps — or any picture through the file dialog), its colour (swatches, or any colour with red, green and blue sliders, a hex field and the pill itself as the preview), and whether the colour goes to the frame and the text too. Order, hidden apps, destinations and edits travel in the UI export.
- The UI page has a new section **Share dialog** with the dialog’s colours.
- File dialog: while the filters of a search are open on a low screen, the head, the path and the storage bar step aside, so that the list keeps its room. A tap on “Name” takes the tags out of the search, and the next tap on “Tags” brings them back.
- Japanese for every new string.

## 7.2.0-beta.0+002 — 2026-12-31

### 白い熊 SimpleX
- File dialog search: a name with two sub-tags of one tag (“a_b a_c”) counts once for “a”, as in 白い熊 書類管理.
- The build no longer stops every Gradle daemon on the machine before it starts.

## 7.2.0-beta.0+001 — 2026-12-31

### 白い熊 SimpleX
- **Our own file dialog, for every disk operation**: saving a received file, a database archive, a theme or a UI export; opening a file to send, pictures and videos from the gallery, a profile picture, a wallpaper, a theme, a database or migration archive, a font, an own avatar or a UI import; choosing the export directory of the UI page or of the diagnostics. It is the house dialog of all 白い熊 apps: almost the whole screen, in three forms (save, open, choose a directory), with five looks of the list (columns, one column, compact, tiles, large tiles), the order and the hidden files remembered, the places menu (storages, directories used last, a typed path), a scroll grip, and a search through the open directory and everything below it, by name, by tags or by a regular expression, with the house filters over what is found.
- It needs access to all files; the first time, the app asks for it. Where it is refused, Android's picker is used as before.
- The UI page has a new section **File dialog**: the tag list of the search (an Org file all apps share) and the dialog's colours.
- Japanese for every new string.

## 7.2.0-beta.0+000 — 2026-12-30

Built on upstream **v7.2.0-beta.0** (rebased from v7.1.10; a pre-release). The build counter starts again at `+000`, and from this build the version is named after upstream's release tag (`7.2.0-beta.0`), not after its version literal (`7.2-beta.0`).

### 白い熊 SimpleX
- **Smaller app, shrunk by R8**: upstream now shrinks and obfuscates the release code with R8, and this build does the same, our own code included.
- The build takes the Haskell core from upstream's renamed release asset `simplex-aarch64.apk` (`simplex.apk` for older tags).
- Our changes follow upstream's reworked code: the bubble text colour now also applies to “Read more”; the accent border stays on every alert dialog, including upstream's new link-handling dialogs; the chat list's filter head keeps upstream's new search for local chats by SimpleX name; the call pill, the sender avatar and the bubble frame follow upstream's new chat layout setting (classic or terminal); the unread filter counts the chats that upstream's own “Unread” filter shows.
- The new upstream badge banners on the chat list (support ended, renewal) are left out too, with the other “Support SimpleX” pitches.
- Japanese for all 124 strings upstream added.
- The IME-commit-race fix stays: upstream's text field still compares against a stale compose state.

### Upstream SimpleX Chat 7.2.0-beta.0
From upstream's release notes: “Improved group moderation. Playback speed for voice messages. ‘Read more’ for long messages. Mobile apps download and storage size reduced. Performance and stability improvements.”
- **Block group members** for a set time or forever. A blocked member cannot rejoin or reconnect while blocked (#8073).
- **“Read more”**: long messages are folded, with a full-screen view (#8553, #8629).
- **Voice message playback speed**: faster or slower (#8465).
- **Message priority**: edits can arrive as new messages, and editing has a time limit (#8314).
- **The chat stays in place** while new messages arrive below; LIVE now sits left of the time, and a bell shows in the unread mark (#8483).
- **Faster**: less work for each received message, command and chat row; the chat list and account picker are built only while shown; images are decoded once while they stay in memory; the core loads the chat list, switches profiles and pages through long chats faster (#8466, #8490, #8496, #8331).
- **SimpleX names**: looking up a name, with alerts about registering it (#8220, #8475, #8535).
- **Database backups** are deleted after 7 days and shown in the database settings (#8514).
- **Security**: names of received files and links are checked before they are opened (#8187); short link types are validated, and contact info is shown for long addresses and rejected contacts (#8184).
- **Links**: wallet addresses (`bitcoin:`, `ethereum:`) are shown as links; `simplex:` links work without the slash (#8342, #8306, #8380). The “Open web link” alert has a copy icon (#8509). Markdown files are copied with their line breaks, and the whole file with one button (#8269).
- **Fixes**: a voice message in a saved draft keeps its recording (#8650); new messages are applied in order with other chat events (#8683); events of a cancelled file transfer no longer cause errors (#8575); fixes for channel relays (#8239, #8633, #8636, #8645).
- **Core 7.2.0.1** (simplexmq 7.2.0.2), built with GHC 9.14.2 (#8446); faster database encryption using OpenSSL's ARM assembly (#8579); less memory for agent and session IDs (#8611).
- **Smaller app**: 22.9 MB less, shrunk and obfuscated by R8 (#8594).
- Desktop, iOS, the names store, the MCP plugin, CI and docs: many changes that do not affect this app.
- Version literals: Android 7.2-beta.0 (421), desktop 193.

## 7.1.10+002 — 2026-12-30

Built on upstream **v7.1.10**, the same base as `7.1.10+000`. Build `+001` (the screenshot link) is part of this one.

### 白い熊 SimpleX

#### Call screens — the poster
- The look shared by every sister app with calls (白い熊, 2026-12-30, first built in 臨電話). The caller's picture is a **poster**: whole, never cropped, no frame; it runs to the edges and fades into the black ground, with the name over its faded lower end. No picture: a round stand-in. From 600 dp wide (or on its side) the picture stands at the left, and name and buttons in a pane at the right.
- The text, in order: the name; **which app the call is in** — the app's own launcher icon and name; the profile the call came in on (only when there is more than one); the status, which becomes the **running time** once connected (SimpleX showed none). The encryption and connection line follows, small.
- **Ringing** (the full-screen call over the lock screen, when “Accept” is chosen there): Silence, Message (declines and opens the conversation), On speaker (answers on the speaker); beneath them Decline (left, red `#D50000`) and Answer (right, green `#00A550`), 78 dp, by a tap. SimpleX cannot block a contact, so Block is left out.
- **Running**: Mute, Speaker, Video, More; End alone beneath, red. SimpleX has no keypad and no hold. More holds switch camera, the audio outputs beyond earpiece and speaker, and the conversation. A control that is on is filled in the accent with a black icon; off is outlined.
- The small call panel inside the app names the app too, and its Decline and Answer are filled red and green.
- UI page → **Call screens**: every colour (ground, name, app, profile, status, labels, controls off and on, Answer, Decline/End, handset) and the sizes of name, app line, status, Answer/Decline/End, the running controls and the small ringing buttons. They travel with the export.
- Privacy settings are unchanged: with “Show” on the lock screen (upstream's default) the caller is still not named until the app is opened, and a hidden notification preview hides name and picture.

#### Screenshots remember the conversation
- From build `+001`, see below.

### Upstream SimpleX Chat 7.1.10
- Nothing new: the base is still 7.1.10.

## 7.1.10+001 — 2026-12-29

Built on upstream **v7.1.10**, the same base as `7.1.10+000`.

### 白い熊 SimpleX

#### Screenshots remember the conversation
- New automation method `screen_state` on `content://shiroikuma.simplex.automation`: when 自由作業盤 takes a screenshot, the app tells it which conversation is open — `kind` `conversation`, the name as the header shows it, and a link that opens that conversation again. **Never any message text.** The list of chats, settings, an info sheet, a call or the lock screen answer `ERROR:…` (no link); a conversation of a hidden profile or one held incognito answers only `private` `true`.
- The link `shiroikuma-simplex://chat?user=<profile id>&chat=<chat id>` opens through the main window, so the app lock asks first; a profile or conversation that is gone opens the list of chats, and a hidden profile is never switched to by a link. It only opens — it can send nothing and needs no token.

## 7.1.10+000 — 2026-12-19

Built on upstream **v7.1.10** (rebased from v7.1.8; upstream's v7.1.9 lies between). The build counter starts again at `+000`.

### 白い熊 SimpleX
- No change of ours in this sync; the 72 commits of the fork came over without a conflict. The IME-commit-race fix stays: upstream's text field still compares against a stale compose state.

### Upstream SimpleX Chat 7.1.9 – 7.1.10
- **Groups and channels**: fixes in the core for group members, channel rosters, joining and accepting members, and message batching (#8601). They reach this app through the core library lifted from upstream's release APK.
- **Core version 7.1.7.0** (#8606).
- **Badges in Play builds**: “Buy in browser” and the badge investor offer are hidden in Google Play builds, and the hidden offer is also hidden from screen readers (#8563). This app is the F-Droid (`foss`) build, so nothing changes in it.
- iOS only: the share extension closes from the locked alert instead of crashing (#8586).
- Version literals: Android 7.1.10 (409), desktop 181; flatpak release entries.

## 7.1.8+020 — 2026-12-16

Built on upstream **v7.1.8**, the same base as `7.1.8+018`. Build `+019` was a step of this one and was not released.

### 白い熊 SimpleX

#### The chat list
- **The chat list stands at the top on one pane too, newest chat first**, with the toolbar and the filter head above it — as with two panes and as in Jami. With the one-hand UI the list used to be turned over: newest at the bottom, toolbar and head at the bottom. The one-hand setting still puts a chat's own toolbar at the bottom.

#### UI export
- **The export carries every role colour and the page's section order** (part “App colors”): the colours set on the swatch rows came back as defaults after an import, and the section order went back to the built-in one. An import applies the colours at once. Which sections are open is still left out on purpose. Older exports import as before.

### Upstream SimpleX Chat 7.1.8
- Nothing new: the base is still 7.1.8.

## 7.1.8+018 — 2026-12-16

Built on upstream **v7.1.8**, the same base as `7.1.8+013`. Builds `+014` to `+017` were the steps of this one line of work and were not released.

### 白い熊 SimpleX

#### Filters on the chat list and the new chat sheet
- **One filter head, the black-yellow “Filters” look** (as in 白い熊 自由作業盤), replaces upstream's tag row and its round unread and favourites buttons. From the top: the search field with “found / total” and a ✕ that clears every filter; a share bar of the exclusive kinds; a row with only what is on, as tokens with ✕, or the pinned filters as thin chips; and a fold-under with one line per group, “All” / “Less” and “Clear”. Filtering is live; there is no Apply.
- **The chat list combines filters**: the type (contacts, groups, channels, businesses, notes) is exclusive; “show only” (unread, favourites, groups with reports) narrows further; 白い熊's own lists add any list that is on. Upstream allows one filter at a time.
- **The new chat sheet** filters the kind of contact (contacts, requests, to accept, cards, and the archived ones while a search is typed) and shows only favourites or unread.
- **Chips are dragged**: held and carried, a chip moves; carried into the row it is pinned, carried out unpinned; group lines are reordered by their heading. Order and pins are kept per screen and travel in the UI page's export.
- With the one-hand UI the head sits at the bottom and is mirrored. Measures and colours are on the UI page, new section “Filters”.

#### The chat page, after 白い熊 GNU Jami
- **Two panes on a wide screen** (600 dp and more, the unfolded phone): the chat list on the left, the open chat on the right, with “No selected chat” until one is opened. The open chat's row is filled grey (#888888), as in Jami. A **drag bar** on the split, a thin line with a yellow 6 × 72 dp handle, sets the list's width (25–60 %, 40 % by default); the width is kept when the finger lifts. With two panes the list stands at the top even with the one-hand UI.
- **A big header at the top of a chat**: a large picture (56 dp, settable 36–96 dp), the name in large type, and a status line — connected in green, connecting, not connected or waiting, and the encryption (“quantum resistant e2e” or “e2e encrypted”) for a contact, the member count for a group. Call and ⋮ stay at the right. It stays at the top with the one-hand UI.
- **The search field is always shown**, framed under the header; “Search” left the ⋮ menu. Back clears a search first.
- **The message field is a pill**: a rounded frame with the icons inside, no dividers.
- **The encryption notice is one framed line** (“Quantum resistant e2e encryption”); a tap shows the full text. The feature icons stay on their own line below it, as a separate chat item.
- **A call is one line in a thin pill** of its own colour — red when missed or rejected, green while connecting or talking, yellow when ended — with the icon, what happened (“Missed call”, “Call ended”), the duration and the time.
- **The chat list as Jami draws it**: the last message's preview is yellow instead of a fixed grey and takes one line; the masks icon of an incognito chat sits beside the unread badge instead of on a third line; the dividing lines are thin (1 dp), in Jami's dimmer yellow, and start at the text.
- **Jami's measured sizes** as defaults: message times 18 sp (were 12 sp), chat names in the list 26 sp (were 18.5 sp), message line spacing 1.18 (was 1.38); frames 1.5 dp.
- **The font**: Ubuntu, the font Jami bundles, is the default (Light, Regular, Medium, copied from 白い熊 GNU Jami). UI page → Font also offers the phone's own font, SimpleX's Inter and imported fonts, and a new “Text weight” row (300, 400, 500, 700). The chat list's previews follow the chosen font and weight instead of a fixed Inter.
- **On the UI page**: Chat view → “Page layout” has a switch for each of these and sliders for the list's width, the header picture, the time size, the line spacing and the list's name size; Lists has three new colours (last message, dividing line, open chat background). Everything travels in the UI export. English and Japanese.

### Upstream SimpleX Chat 7.1.8
- Nothing new: the base is still 7.1.8.

## 7.1.8+013 — 2026-12-14

Built on upstream **v7.1.8**, the same base as `7.1.8+000`. Builds `+001` to `+012` were the steps of this one line of work and were not released.

### 白い熊 SimpleX

#### Whose message it is, at a glance
Outlined bubbles on the left and on the right were hard to tell apart. The rule is the one of 白い熊 GNU Jami.

- **Every message carries its sender's avatar on its outer side border**: a contact's or a group member's on the left border, one's own on the right, a quarter of the way from the top to the middle of the message. The avatars there are always round. On a message lower than the avatar it stands in the middle.
- **On every kind of message**: text, files, pictures, videos, quoted and forwarded messages. Beside a message without a frame — an emoji, a voice message, a call entry, a deleted message, a group invitation — the avatar stands next to it instead of on it.
- **The text of a bubble moves in** on the avatar's side, so the avatar covers none of it; the time and the sender's name at the bottom follow.
- **In a group every message of a member has the avatar**, not only the first of a run; the separate avatar column at the left is gone for messages and stays for events. A tap on a member's avatar still opens the member's page.
- **A picture of one's own that never leaves the phone**: UI page → “Chat bubbles” → “My picture on my messages” → “Choose my picture”. It marks one's own messages in every chat, incognito ones included; it is a setting of this device, not part of the profile, and no contact receives it. The picture is chosen in the system's file browser, not in the gallery; after that it is moved with one finger and zoomed with two until the circle shows the wanted cutout. It can be removed again there, and it travels with the UI page's export of the bubble settings. English and Japanese.
- Without such a picture one's own avatar is the profile picture, in a group the picture of one's membership; in an incognito chat it is the placeholder.
- Notes to self, channel posts, events and the terminal layout are unchanged.
- **The profile picture is chosen the same way**: “Your current profile” has a “Choose a picture” pill that opens the system's file browser and then the move-and-zoom cutout, instead of the camera / gallery sheet. That picture is part of the profile and is sent to the contacts on “Save and notify contacts”, as before.
- **Every avatar is a circle**, everywhere in the app — the chat list, the top of a chat, the profile picker, the profile page — instead of upstream's rounded square. The shape is no longer a setting: the “Avatar corner radius” slider is gone from the UI page, and the slider in SimpleX's own appearance settings has no effect any more.

#### An avatar of one's own making for a contact or a member
- **One character in a font of one's choice** — a kanji in a heavy Sumō face, say — can stand for a contact or a group member: the contact's page (“Avatar on this device”, beside the chat theme) or the member's page. The page takes a character, lists the imported fonts and imports a new one; every change is kept at once, and an empty field or “Remove this avatar” brings the person's own picture back.
- **The size of the character** is set with a slider (50 % to 200 %; beyond the circle it is cut by the circle), and **the circle around it** can be switched off.
- It is drawn in the accent colour inside a thin outlined circle, and it replaces that person's picture wherever the app shows it: the chat list, the top of the chat, the border of every message, the sender line at the bottom of a bubble, member lists.
- It is a setting of this device only: nothing is sent, and the other side sees no difference. English and Japanese.

### Upstream SimpleX Chat 7.1.8
- Nothing new: the base is still 7.1.8.

## 7.1.8+000 — 2026-12-12

Built on upstream **v7.1.8** (from v7.1.7).

### 白い熊 SimpleX

#### Japanese
- The string upstream added is translated (“登録を受け付けています。”), and the three it reworded follow the new wording: “SimpleX名を取得” without “(ベータ版)”, “登録は12月12日に始まります。”, and the message about a name that is registered but not added to a profile. The seven strings of the name sale countdown that upstream removed are gone from our Japanese too. The Japanese translation stays complete.

#### Fixes & behavior
- No change of the fork's own against 7.1.7+002: the black-yellow look, the UI page, the IME fix and the automation contract carry over unchanged.

### Upstream SimpleX Chat 7.1.8
- “What’s new” says when names registration opens: the SimpleX public names entry reads “Registration opens December 12.” and changes by itself to “Registration is open.” from 2026-12-12 18:00 UTC (#8525).
- “Get SimpleX name” is no longer marked “(BETA)”; the message about an unconfirmed name is reworded; the unused strings of the name sale countdown are removed.
- Desktop: no hang on Linux when a web font has no family (#8531) — nothing changes on Android.
- Version 7.1.8: Android 405, desktop 179, iOS 377.

Upstream’s release notes:

> New in v7.1-7.1.8:
>
> New security audit by Trail of Bits! The report and our comments about fixes will be published soon: https://simplex.chat/blog/20261121-simplex-chat-security-audit-trail-of-bits-security-process.html
>
> Please ask your contacts to upgrade.
>
> Supporter badges: larger files, available for longer.
>
> SimpleX public names: sale starts on December 12.
>
> Safer channels: add moderators and sign every message.
>
> Flat layout and markdown: enable in Appearance settings.

## 7.1.7+002 — 2026-12-08

Built on upstream **v7.1.7**, as 7.1.7+001. The app itself is unchanged; this build proves the fork’s new build and numbering.

### 白い熊 SimpleX

#### Packaging
- The version code is now a plain number kept in the repository (`apps/multiplatform/shiroikuma.properties`, version code 4030002 for this build), one higher with every build; it continues from 4030001, so every earlier build is upgraded in place. The signing key is unchanged.
- The build is one tracked script, `scripts/shiroikuma/build.sh`: it lifts the core libraries from upstream’s official release, builds, checks the baked version, signs with the password from a file kept out of the repository, and never overwrites an earlier APK.
- This changelog moved out of upstream’s `CHANGELOG.md` into its own file, `CHANGELOG-shiroikuma.md`; upstream’s file is upstream’s text again.
- The GitHub repository is now `ShiroiKuma0/shiroikuma-simplex` (formerly `simplex-chat`; the old address redirects). The copies of upstream’s branches and the old `shiroikuma-v*` snapshot tags are gone from it; every release tag stays.

### Upstream SimpleX Chat 7.1.7
- Nothing new against 7.1.7+001.

## 7.1.7+001 — 2026-12-08

Built on upstream **v7.1.7** (from v7.1.6).

### 白い熊 SimpleX

#### Japanese
- The one string upstream added is translated (“名前の登録先：”). The Japanese translation stays complete.

#### Fixes & behavior
- No change of the fork's own against 7.1.6+001: the black-yellow look, the rebuilt UI page, “App language”, the IME fix and the automation contract carry over unchanged.

### Upstream SimpleX Chat 7.1.7
- The SimpleX name screen says where names are registered, with a link to simplex.domains, and no longer shows the countdown to the sale.
- When StrongBox fails to create the key, Android falls back to the default keystore.
- The core hides the symbols of its bundled zstd; the core libraries are taken from the official 7.1.7 release.

## 7.1.6+001 — 2026-12-02

Built on upstream **v7.1.6** (from v7.1.5).

### 白い熊 SimpleX

#### Japanese
- The three strings upstream added for unregistered names are translated: the “name not registered” note, “simplex.domains を開く” and “名前を登録する方法”. The Japanese translation stays complete.

#### Fixes & behavior
- No change of the fork's own against 7.1.5+003: the black-yellow look, the rebuilt UI page, “App language”, the IME fix and the automation contract carry over unchanged.

#### Packaging
- The signing key and certificate are unchanged, so this build installs over every earlier one. The keystore password is no longer written in the repository; the build reads it from a file outside it.

### Upstream SimpleX Chat 7.1.6
- The core loads on Android 8 again.
- SimpleX names use “.simplex” by default.
- A name that is not registered now offers a link to simplex.domains, where it can be looked up and registered.
- Core 7.1.6.0 (simplexmq 7.1.1.1); the core libraries are taken from the official 7.1.6 release.

## 7.1.5+003 — 2026-11-29

Built on upstream **v7.1.5**.

### 白い熊 SimpleX

#### Fixes & behavior
- **The app starts again.** 7.1.5+002 crashed at launch, on a black screen: SimpleX parses its theme files while its preferences are still being set up, the new colour roles asked for those preferences at that moment, and the set-up called itself until the app died. A role now answers with its default until the preferences exist.
- Nothing else changed against 7.1.5+002, whose notes below describe the black-yellow look, the rebuilt UI page, “App language” and the complete Japanese translation. **Use this build instead of 7.1.5+002.**

## 7.1.5+002 — 2026-11-29

Built on upstream **v7.1.5** (from v7.1.0-beta.9: the 7.1 final and its five point releases, among them the core loading on Android 8 and the security-audit note in “What's new”). The intermediate builds 7.1.4+001 and 7.1.5+001 were never released.

### 白い熊 SimpleX

#### The black-yellow look, applied in full
- **Every colour is a settable role of its own.** About 75 roles — a button's frame, label and ground; a dialog's ground, frame, title and text; a switch's outline and dot, on and off; a menu's ground, frame, row frame, label, divider and each icon colour; selection marks; section cards; the page's own parts — each shown as a swatch row in the section of the item it colours, with ↺ to put it back. A role follows the four foundation colours until it is set apart.
- **SimpleX's own screens follow too.** Every entry of the app's colour scheme, its named colours (SimpleX blue and green, the warning orange and yellow, indigo), the red of errors and deleting, the connected-status dot, text over pictures and video, scrims and the notification accent are roles in a “Screens” section. The connected-status dot is heavy green by default instead of pure green.
- **Every button is an outlined pill, never filled:** the main action of a block has a 3 dp frame and a bold label, every other action 1.25 dp; one that deletes lends its red to frame and label. Bare-text buttons are gone, dialog buttons included. Floating buttons are outlined rings.
- **Every switch is the outlined switch:** an outlined track with a solid dot, right and accent when on, left and an opaque darker yellow when off.
- **Every menu row is a full-width pill** with its icon inside at the left, coloured by what the row does (call and connect green, message blue, a person light blue, copy and share orange, block rose, delete red), a › where the row opens something, and a clear 1 dp divider between groups. This covers all 34 pop-up and long-press menus.
- **Dialogs** have their own ground, frame, title and text colours; the rows of a button-list dialog are full-width pills.
- **List rows:** the icon of every row that can be pressed is coloured by what the row does.
- Check boxes and radio buttons stay selection marks, in roles of their own.
- The window is black before the app draws (it was dark grey).

#### The 白い熊 Simplex UI page, rebuilt
- **A chip index on top:** one small chip per section, each with its section's icon. A tap unfolds the section and scrolls to it; a long press drags the chip, the chips reorder live under the finger and the sections follow.
- **Every section folds** and starts folded; order and fold state are remembered and travel in the export.
- **Section icons in seven colours, each with one meaning** — the base, controls, words, the frame, reaching out, warning, a brief flash — the same icon and colour on heading and chip. The seven are settable.
- Rows are only as tall as their content, every row has an icon sized by its label, explanations are in dim gold behind a thin left rule, and action rows are pills that hug their label.
- **Maintenance:** “Reset section order” and “Reset all colours”.

#### App language — the first section
- A “Language: …” pill opens a picker: 日本語 and English as two pills that never scroll, and under them one framed box that scrolls, with “System default” first and the rest by their own names — each with its flag, its country and its tag.
- **The list is short:** Japanese, English, and only the languages in which SimpleX is translated to four fifths or more — Arabic, Catalan, Czech, German, Spanish, Persian, French, Hungarian, Indonesian, Italian, Latvian, Dutch, Polish, Portuguese (Portugal), Romanian, Russian, Turkish, Ukrainian, Vietnamese, Chinese simplified and traditional. The dropdown on the Appearance screen offers the same list. A language chosen earlier that is no longer listed stays in force.

#### Japanese — complete
- Every string of the fork is translated: the UI page, the role names, Diagnostics, the Export / Import panel and the notifications.
- The 353 SimpleX strings that upstream's Japanese translation lacked are translated as well, so no screen shows English between Japanese lines.

#### Packaging
- The APK also carries the Portuguese (Portugal), traditional Chinese and Latvian translations that upstream ships in its sources but leaves out of the package.
- Two scripts keep the fork in step after a rebase: `scripts/shiroikuma/apply_imports.py` points upstream's screens at the fork's buttons, icons and colour roles by their import lines, and `scripts/shiroikuma/check_ja.py` compares the string key sets.

#### Not themed
- Toasts are drawn by the system. The call screen's off-white over video and the QR code keep fixed colours.

## 7.1-beta.9+008 — 2026-11-13

Built on upstream **v7.1.0-beta.9**.

### 白い熊 SimpleX

#### Calls — one tap instead of two
- **A tap on the call button in a chat starts an audio call at once.** It used to open a menu asking audio or video first.
- **A long press on the call button opens that audio/video menu.** A video call is started from there.

#### UI & theming
- **The audio/video menu items are outlined pills:** never filled, a thin accent frame, label and icon in the accent colour, both the same width.
- The menu is only as wide as its pills instead of spanning 250 dp.

## 7.1-beta.9+007 — 2026-11-08

Built on upstream **v7.1.0-beta.9**.

### 白い熊 SimpleX

#### Fixes & behavior — staying alive on EMUI
- **Keep-alive door for an external watchdog.** EMUI was found killing the app with no exit record and dropping its WorkManager job, so the in-app 15-minute watchdog never ran (the app lay dead from 08:51 to 14:12, missing a call and a message). A new exported broadcast, `shiroikuma.simplex.action.KEEP_ALIVE`, lets a watchdog app such as 白い熊 自由作業盤 wake it.
  - It starts the background service only when the app's own settings want it running.
  - It has no permission and no token.
  - It answers `OFF`, `ALIVE`, `STARTED` or `ERROR:<reason>`, both as the ordered-broadcast result and to the caller's `reply_action` in `reply_package` with `reply_id`.

#### Diagnostics — a new section on the 白い熊 Simplex UI page
- **Four recordings, each behind its own switch and all off by default:**
  - **Service life-cycle:** process and service start and stop, every restart path, and each previous process's exit record — or the lack of one, which is itself the evidence of an EMUI kill.
  - **Device and power:** standby bucket, battery-optimisation exemption, background restriction, Doze, power save, and screen on/off.
  - **Connectivity and relays:** network changes and losses, whether the core accepted the new network, and relay subscription status.
  - **Messages and calls:** every received message and call with how late it arrived, and why a notification was or was not shown.
- **Files:** one `.txt` per kind per day in `Android/data/shiroikuma.simplex/files/diag/`, capped at 16 MB a day. They are never `.log`, because EMUI's nightly clean-up deletes `.log` files under `Android/data`. The old always-on `service-trace.log` is moved in on the first start.
- **Recording notification:** an ongoing notification shows while anything records. Its **Mark** action writes a numbered marker line; **Turn all off** stops every recording.
- **Recorded data:**
  - a stored summary: files, size and time span;
  - **Keep for** 0–30 days, where 0 keeps everything;
  - **Export** into a dated subdirectory of a directory you pick, first offered at `/sdcard/tmp`;
  - **Share** to another app;
  - **Purge**, behind a warning that lists every kind and day it will delete.

#### Chat list
- **Who wrote last:** the preview begins with a yellow **↗** when the last message is yours and a grey **↙** when it was received. Chat events carry no arrow.
- **Delivery status at a glance:** when the last message is yours, its tick sits beside the time. It is the same glyph, size, thickness and colours as in the bubble, drawn by the same code.

#### UI
- Switches on the 白い熊 Simplex UI page are drawn in the accent colour when on, instead of Material grey.
- **Every row you tap to do something is now a full-width outlined pill**, with its explanation beneath:
  - **›** marks a row that opens something.
  - A thick frame and bold label mark the main action of a section.
  - The pills are Reset to default, Add font, and Diagnostics Export, Share and Purge (Purge in red).
  - Regenerate (automation token) became a small pill instead of bare text.

`7.1-beta.9+003` to `+006` were intermediate builds and were never published.

## 7.1-beta.9+002 — 2026-11-02

Built on upstream **v7.1.0-beta.9** (rebased from v7.1.0-beta.0: 424 upstream commits, among them upstream's supporter-badge store, the terminal chat layout for bot chats, reworked bubble insets and the moko-resources 0.27.1 upgrade). Every fork feature carries over, and so does the IME-commit-race fix — the bug is still present upstream.

### 白い熊 SimpleX

#### Removed — donation and badge pitches
- **Chat list:** the blue “Support SimpleX / Get badge + better files” banner is gone, together with everything sharing its banner slot — the paid-badge renewal reminders and the crowdfunding “get stake” banner (also removed from the onboarding cards).
- **Settings:** no “Support SimpleX” badge row, no “Support the project” section (contribute / rate / star on GitHub), no crowdfunding “Invest” section.
- **Large-file alert:** states the maximum file size only — no “Support SimpleX” button, no “you need a supporter badge” wording.
- **Links removed** from message info (“Support SimpleX to send larger files that stay available longer”), What's New (“get a badge”) and the alert shown when tapping a contact's badge (the factual note that the contact supports SimpleX stays).

#### Rebase onto the new upstream layout
- **Delivery ticks:** upstream's new tall status icon for sent/received is replaced by the fork's configurable tick (size, thickness, colour, glyph); the space reserved beside the message text scales with the tick size through upstream's new spacing helper.
- **Message bubbles:** bubble background, border and per-direction text colour, and the sender name + avatar under received bubbles, re-applied onto upstream's rewritten bubble layout; the border is not drawn in upstream's new terminal layout, where bubbles have no background.
- **Call icons:** the scaled (default 2×) call icons re-applied inside upstream's new meta wrapper.
- The 白い熊 Simplex UI page adopts the wildcard resource import that moko-resources 0.27.1 requires.

`7.1-beta.9+001` (the bare rebase, without the purge) was an intermediate build and was never published.

## 7.1-beta.0+007 — 2026-11-02

Built on upstream **v7.1.0-beta.0**.

### 白い熊 SimpleX

#### Fixes & behavior — background notifications
- **The background service now restarts after the system stops it.** Upstream's restart paths — `START_STICKY`, the `onDestroy` broadcast to `AutoRestartReceiver`, the periodic `ServiceStartWorker`, the boot and app-update receivers — all end in one worker that started the service only when the saved state was `STARTED`. But `onDestroy` saves `STOPPED` on every destruction, the system (EMUI) stopping the service included, so after such a stop every restart attempt found `STOPPED` and did nothing: messages arrived only once the app was opened again. The worker now decides from the settings — service mode chosen and allowed by the battery exemption, chat not stopped, onboarding complete, database usable.
- **Watchdog every 15 minutes** (was every 3 hours; 15 minutes is WorkManager's minimum): if the service should be running and is not, it is started.
- **Every process start brings the service up**, whatever started the process — alarm, worker, broadcast, boot, content provider — and re-schedules the watchdog.
- A `START_STICKY` restart by the system (null intent) now marks the service as wanted again.
- The restart alarm set when the app is swiped from recents now carries the `START` action (without it the restarted service ignored the request) and is a `getForegroundService` pending intent, as Android 8+ requires for a foreground service.
- A refused `startForegroundService` (e.g. `ForegroundServiceStartNotAllowedException`) is caught and recorded instead of being lost.

#### Diagnostics
- **Service trace file**: process start, service create / start / destroy, task removal, every receiver and every watchdog run are logged with timestamps to `Android/data/shiroikuma.simplex/files/service-trace.log` (capped at 256 KB with one rotated copy), readable with `adb shell cat` — EMUI's logcat keeps only ERROR lines.

## 7.1-beta.0+006 — 2026-09-14

Built on upstream **v7.1.0-beta.0**.

### 白い熊 SimpleX

#### UI
- **Every alert dialog now has a yellow border.** On the black-yellow theme a dialog's surface is the same colour as the dimmed screen behind it, so a dialog such as the background-service notice (「通知の常時受信」) floated as bare text with no visible edge at all. All thirteen dialog builders — the eight in the shared alert manager, which every delete-message, leave-group, clear-chat, contact-request, time-picker and similar dialog in the app funnels through, and the five Android service notices (background service, battery optimisation, system-restricted, restricted-in-call, service disabled), which build their dialogs directly — now draw the same 2 dp accent border, in the dialog's 25 dp rounded shape, that the export/import result dialogs already had.
- **Every pop-up menu has the same border**: the long-press message menu and the reaction picker, the chat-list item menus, the chat-view toolbar menus, member, tag and server menus, the attachment menu in the message box, and the drop-down pickers on settings rows. The border is drawn in the popup's own rounded shape and lands exactly on its clipped edge.
- The border colour is the **accent**, so it follows whatever accent is set on the 白い熊 Simplex UI page rather than being hard-coded yellow.

`7.1-beta.0+005` was an intermediate build carrying only the dialog half; it was never published.

## 7.1-beta.0+004 — 2026-09-05

Built on upstream **v7.1.0-beta.0**.

**No functional change from `7.1-beta.0+3`** — the application code is identical. This build exists to adopt the family-wide build-counter format.

### 白い熊 SimpleX

#### Versioning
- The build counter is now **zero-padded to three digits** in the version name, and therefore in the APK filename and in this tag: `7.1-beta.0+004` rather than `7.1-beta.0+3`. Unpadded counters sort lexicographically wrong — `+10` lands before `+3` — which buries the newest build in the middle of a directory listing, of the phone's file manager, and of the release list. The version *code* is unchanged in form and keeps the plain integer (`3690004`): the padding is text, the code is arithmetic.
- Everything already released keeps its name. `7.1-beta.0+1` and `7.1-beta.0+3` are not renamed or retagged, so padded names will sort before those older ones until they age out.

## 7.1-beta.0+3 — 2026-09-04

Built on upstream **v7.1.0-beta.0**.

### 白い熊 SimpleX

#### 保存復元 automation — contract v2
- **The authorization token is now optional, and off by default.** Automation ships enabled instead of closed, and 「Use authorization token?」 is an extra a caller may be asked for rather than the gate. A pasted secret cannot survive a wipe, which is exactly the situation this feature exists to recover from. A token sent to the app when it is not asking for one is **ignored, never refused** — callers keep sending tokens configured long ago, and refusing them would turn one switch into half a backup batch mysteriously failing. Both checks now live in a single function so "disabled" and "bad token" cannot drift apart.
- **A data door: this app can be backed up *with its data* and restored onto a wiped phone.** A content provider exposes `describe` / `export` / `import` / `cancel`. The archive moves through a **file descriptor the caller opens** rather than a path, so the backup stays inside the caller's own encryption and integrity checks instead of landing beside them; long transfers run in a foreground service and report progress as they go.
- **The door identifies its caller instead of trusting a secret**: an exact package name (never a prefix — a name can be claimed while the real package is absent, which is precisely the clean-phone case), the uid the kernel reports, and a **pinned signing certificate**. `import` is reachable **only** here and never by broadcast, because an import overwrites the app's data.
- Capability discovery is published in the manifest, so a companion app can tell whether this app can be backed up **without waking it** — a frozen app cannot be asked anything.

#### Fixes
- **Every automation reply this fork sent was being discarded silently.** The manifest declared a `<queries>` element that named no package, and on Android 11+ package visibility is what makes a targeted broadcast resolve at all — so the export ran, wrote its archive correctly, and was never heard by the app that asked for it. Both callers are now named. The same visibility also gates the identity checks the new data door performs.
- **A restore could report success over settings that were never written.** Preferences are persisted through a library whose default is an asynchronous write, and the caller force-stops this app the moment it hears success — so an import now flushes synchronously *before* replying.
- **A repeated backup request could kill the app.** Once a service has been started in the foreground it must say so whatever it then decides; a request carrying an already-handled job id returned early without doing that, which the platform punishes by killing the process.
- **A slow backup could be mistaken for a dead app.** Progress was only sent when the export had something new to report, but the destination is a descriptor the *caller* drains — a single write can block for as long as the reader is slow. Progress now also beats on a timer, independently of the work.

## 7.1-beta.0+1 — 2026-08-14

Built on upstream **v7.1.0-beta.0**.

### 白い熊 SimpleX

#### Packaging
- Upstream split the Android app into `google` (Play Billing, bundle-only) and `foss` (APK, default) product flavors in 7.1, and added a task-graph guard that rejects a release APK containing Play Billing. This build is the **`foss`** variant — no Play dependencies — assembled via `:android:assembleFossRelease`; the build tooling and the README build instructions were updated to match.

#### Rebase
- All 25 downstream commits replayed onto `v7.1.0-beta.0`. The IME-commit-race fix is **still required**: upstream did not touch `PlatformTextField.android.kt` between 7.0.0 and 7.1.0-beta.0, and the stale-snapshot `setText` that wipes IME commits is present verbatim.

## 7.0+2 — 2026-07-29

Built on upstream **v7.0.0**.

### 白い熊 SimpleX

#### 保存復元 headless export
- The automation contract now *states which categories should start ticked*, so a caller no longer has to guess a sensible default selection.
- A running export can be **cancelled from outside**. The archive is written under a temporary name and only claims its real filename once complete, so a cancelled run leaves the backup directory exactly as it found it — never a half-written file that looks finished.
- The cancel check runs between the copy buffers of the chat-database stream, not merely between categories, so aborting a multi-gigabyte export takes effect in milliseconds instead of playing out to the end.

## 7.0-beta.6+12 — 2026-07-29

Built on upstream **v7.0.0-beta.6**.

### 白い熊 SimpleX

#### UI
- Untinted surfaces: stock lifts "raised" dark surfaces by mixing text color into the background, which on a black/yellow theme comes out olive-green. Every surface is now pure black, separated by a rounded yellow border instead — profile sheet, settings cards, app bars, one-hand chooser.
- The muted color carrying timestamps, delivery dots, date headers and toolbar icons changed from translucent yellow (`#99ffff00`, effectively `#999900` over black) to opaque `#FFFF00`.
- The **bottom** bar is 50% taller than stock — and only the bottom one — with its avatar and new-chat button scaled to match, for one-handed use on a foldable.
- Long-press shortcuts into the UI page fire at 250 ms instead of the platform default, without making message menus trigger accidentally.
- **Private notes** is hidden from the chat list unless explicitly switched on.
- **Delivery tick glyphs**: each indicator's *shape* is now selectable — single, double or triple tick, dot, tick in a circle, up arrow, clock, exclamation mark, or hidden. The picker previews every option at the configured size, color and thickness, drawn by the same code the chat footer uses. Delivered defaults to a **dot** rather than a second tick, with a dot-size multiplier (1–5 in tenths).

## 7.0-beta.6+3 — 2026-07-25

Built on upstream **v7.0.0-beta.6**.

### 白い熊 SimpleX

#### 保存復元 headless state export (automation contract)
- The full UI export now runs **headlessly** on a token-gated broadcast, so an automation task can back the app up without touching the phone. The token lives on the UI page, is copied with a tap, and is regenerable; the feature is off by default and nothing responds until the switch is on.
- The app writes exactly one ZIP wherever the caller names, reports progress in real counts (`区分 3/8 — Chat bubbles`, or `512 MB / 4.2 GB` while streaming the chat database), and replies with the written path and its exact size.
- Categories are selectable by id, down to sub-options such as the font files alone.
- Replies are always sent as a fresh broadcast with `FLAG_INCLUDE_STOPPED_PACKAGES`, because EMUI drops Binders and severs the ordered-result channel.
- `MANAGE_EXTERNAL_STORAGE` is declared so the contract's absolute `path` extra works.
- Export filenames moved to the family convention `shiroikuma-simplex_<timestamp>.zip`; the previous `shiroikuma-simplex-ui_` prefix is still recognised on import.

## 7.0-beta.5+3 — 2026-07-24

Built on upstream **v7.0.0-beta.5**.

### 白い熊 SimpleX

#### Export / Import
- **Accounts** became an export/import category: the archive embeds the full SimpleX chat-database archive — all profiles, contacts and messages — making one export a complete portable backup. Importing it replaces the database after an explicit confirmation.

## 7.0-beta.5+2 — 2026-07-24

Built on upstream **v7.0.0-beta.5**.

### 白い熊 SimpleX

#### The 白い熊 Simplex UI page
- A single settings page — first item in Settings, also reachable by long-pressing the cog, the avatar, the chat menu or the new-chat button — collecting every appearance control in one place: global background/text/accent/secondary colors applied after theme resolution, an external `.ttf`/`.otf` font replacing Inter app-wide with a size slider, chat-list name color and avatar roundness, per-direction bubble background/text/border colors with border width, corner roundness, tail toggle and sender-row sizing, date-header styling, and call-icon scale. Every control has a live preview; colors are picked in an RGBA slider editor with one-tap recent-color presets.
- Styled kxkb-fashion: bold yellow headings underlined exactly as wide as their text, sections split by hairline rules.

#### Export / Import
- Pick an export directory once and the page shows your latest export whenever it opens. Export writes a ZIP (manifest + one JSON per category + your font files) one-tap into that directory; import restores any selection of categories — App colors, Font, Chat list, Chat bubbles, Chat view, Delivery ticks — from any exported archive, with a restart-now option to apply everything.

## 7.0-beta.2+1 — 2026-07-03

Built on upstream **v7.0.0-beta.2**. First published fork release.

### 白い熊 SimpleX

#### The reason the fork exists — dictionary keyboards actually work
- Stock SimpleX for Android has a Compose snapshot race in its message field: when an IME *commits* text — tapping a suggestion, autocorrect-on-space, selecting a CJK candidate — the app's state sync fires with a value captured before the commit, decides the `EditText` has diverged, and calls `setText` with the stale text, **wiping the keyboard's commit**. Dictionary-based keyboards (Multiling O and friends) constantly lose words as a result.
- The fix re-reads the fresh compose state *inside* the `AndroidView` update lambda, so the divergence check sees what the IME just wrote; adds a composing-region guard so an active multi-step composition is never destroyed by `setText`; and declares `TYPE_TEXT_FLAG_AUTO_CORRECT` on the input type. Android analogue of upstream's iOS-only fix in PR #4045 — the bug is still present upstream.

#### Delivery ticks
- Sent/delivered indicators are scalable from 1× to 15×, with configurable stroke thickness and an individual color each. They are redrawn as true vector strokes on a Canvas, so they stay crisp at any size instead of plateauing at the stock icon's intrinsic resolution.

#### Identity & packaging
- `applicationId` `shiroikuma.simplex` and a matching FileProvider authority, so the fork installs **side-by-side** with official SimpleX Chat from F-Droid. The Kotlin/Java namespace stays `chat.simplex.app`.
- App name `白い熊 SimpleX`; launcher icon restyled into the fork's black/yellow scheme — the SimpleX hashmark traced in yellow on black, faithful to upstream's geometry.
- APKs are `arm64-v8a` only, versioned `<upstream>+<build>` with version codes (`upstream code × 10000 + build`) that always sort above the corresponding upstream build.
- Issue templates de-branded to point at this fork rather than upstream.
