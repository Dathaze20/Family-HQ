# Family HQ 🏠

### [⬇ Download Family HQ for Android](https://github.com/Dathaze20/Family-HQ/releases/latest/download/FamilyHQ.apk)

<sub>or [scan a QR code](#install) · [Features](#what-it-does-today)</sub>

**A parent-first family command center for Android.** Kids check off real routines on their own profile, earn real dollars, and save toward real-life rewards. Parents approve the work, run the house, and see everything live on their own phones.

No wall screen. No extra hardware. No subscription. Just the phones the family already has.

[![Build APK](https://github.com/Dathaze20/Family-HQ/actions/workflows/build-apk.yml/badge.svg)](https://github.com/Dathaze20/Family-HQ/actions/workflows/build-apk.yml)

---

## Install

**[→ Download FamilyHQ.apk](https://github.com/Dathaze20/Family-HQ/releases/latest/download/FamilyHQ.apk)**

Or point your phone's camera at this:

<img src="docs/qr-download.png" width="180" alt="QR code to download Family HQ for Android">

No GitHub login is needed. The download is always the newest version. Open it when it finishes to install.

Because the app comes from GitHub and not the Play Store, Android asks first:

- **"Install unknown apps"**: allow it for your browser (or Files app), then go back and tap the download again.
- **"App blocked to protect your device"** (Google Play Protect): tap **More details → Install anyway**.

**Joining the family on a second phone:** open Family HQ, sign in with that person's own Google account, choose **Join a family**, and type the family code shown on the first phone under **Menu → Family**.

After that the app keeps itself up to date: it offers each new version by itself, no re-download needed.

---

## Why this exists

Mornings fall apart in small ways: socks that never go on, a bed left unmade, clothes put on before breakfast and dirty by 7. Timers stress kids out, digital badges bore them, and most chore apps are either a game that never ends or a bank account with chores bolted on.

Family HQ takes a different line:

- **One step at a time.** A kid sees a single big card, reads it or has it read aloud, does it, and taps Done.
- **Real money, real rewards.** Steps pay in dollars and cents. The wallet fills toward things kids can actually go do: the park, a favorite meal, a trip to the dollar store.
- **Parents approve.** Nothing pays until Mom or Dad checks it. Approving is one tap, or one tap for the whole day.
- **Works for any family.** Every step, amount and profile is set by the parents. Nothing about one family is built into the code.

## What it does today

| | |
|---|---|
| **Profile circles** | A "Who's here?" screen of round profile pictures, like a TV streaming app. Kids tap straight in. Parents are protected by a 4-digit PIN. |
| **Kid home** | Everything on one screen, no scrolling: wallet, goal bar, what to do right now, and a tile for every room. |
| **Missions** | Morning and afternoon routines plus extra paid jobs, one card at a time: emoji, clear instructions, read-aloud button and a huge Done button. |
| **Photo proof** | Parents mark steps like "make your bed" as needing a photo. The kid takes it with the camera from inside the app (no gallery), and the parent sees it with a check that the camera's own time matches. |
| **Ready to Go** | A free checklist before leaving the house: backpack, homework, water, snacks. Coat and hat only show when it's actually cold. |
| **Weather** | A picture and a word, not numbers: the clothes to wear glow, and it reads itself out loud. Free Open-Meteo data, no account. |
| **Calendar** | Appointments, school days and days off that the whole family sees, with US holidays filled in by themselves. |
| **Kitchen** | Fridge, freezer and pantry. Tap anything that's running low and it lands on the shared shopping list. |
| **Drawing board** | A live family board: draw on one phone, it shows up on the other. |
| **Voice** | Kids tap the mic and ask "what's the weather?", "how much money do I have?", "what's next?" or "when is Christmas?". |
| **Seasons** | Snow, leaves, petals or fireflies drift in the background, and a banner counts down to the next holiday. |
| **Wallet** | Each kid's balance in real dollars, plus what is still waiting for a parent's OK. |
| **Goal Board** | Real rewards with a photo and a price: the park, a favorite meal, a store trip. Tap one to see exactly which jobs close the gap today, and how many more mornings it takes. Kids pick a goal and watch the bar fill; switching goals never loses money. |
| **Approvals** | Every checked-off step lands in the parent's queue. Approve pays it, reject sends it back to do again. |
| **Spent and Bonus** | Record a purchase or add a bonus. The money history is append-only, so every balance can be traced. |
| **Routine editor** | Morning, afternoon, jobs and Ready to Go: add or remove steps, set what each one earns, and switch photo proof on or off. |
| **Rewards editor** | Parents add rewards with a real photo and price, see who is saving for what and who can already afford it, and cash a reward in with one tap. |
| **Two parents, live** | Sign in with Google on each parent's phone. The second parent joins with a 6-character family code. Changes sync instantly. |
| **Updates itself** | Checks GitHub Releases on its own and offers new versions with a one-tap banner. There's also an update button on the profile screen and in the parent menu. |
| **Feels good to use** | Dark, neon control-center look, spring animations, and crisp haptics on every tap. |

## Coming next

- Home screen widget
- Backup and export
- AR, later

## How it works

- **Kotlin + Jetpack Compose + Material 3**, built on the same skeleton as [Page Wallpaper](https://github.com/Dathaze20/Android-home-screen-widget).
- **Firebase Authentication** (Google sign-in through Android Credential Manager) and **Cloud Firestore** for live sync. Everything fits the free Spark plan.
- **Money is integer cents.** No floating point ever touches a balance.
- **Security rules** in [`firestore.rules`](firestore.rules): only a family's signed-in parents can read or write it, joining requires the family code, and money entries can never be edited or deleted.
- **Profile photos** are small compressed JPEGs stored in Firestore, so no paid Storage bucket is needed.

### Data layout

```
users/{uid}                       which family a parent belongs to
joinCodes/{CODE}                  code -> family
families/{fid}                    name, join code, parent accounts
families/{fid}/members/{id}       profile circles
families/{fid}/tasks/{id}         routine steps
families/{fid}/rewards/{id}       real things to save for
families/{fid}/completions/{id}   checked-off steps, pending until approved
families/{fid}/ledger/{id}        append-only money history
```

## Install and updates

Download the newest `family-hq-vX.Y.Z.apk` from [Releases](https://github.com/Dathaze20/Family-HQ/releases/latest) and tap it.
After that the app keeps itself current: it checks for new releases on its own and shows an
**Update ready** banner. One tap downloads the update and Android asks to confirm the install.

## Setting up your own copy

1. Create a Firebase project. Turn on **Authentication → Google** and create a **Firestore** database.
2. Create a release keystore and store it as the secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
   `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`. Put its SHA-256 in `release.yml` (`EXPECTED_CERT_SHA256`).
3. Add an Android app in Firebase with package `io.github.dathaze20.familyhq` and your keystore's SHA-1.
4. Download `google-services.json` and store its contents as the repository secret `GOOGLE_SERVICES_JSON`.
5. Paste [`firestore.rules`](firestore.rules) into **Firestore → Rules** and publish.
6. Push a tag like `v1.0.0`. The **Release** workflow tests, builds, signs and publishes the APK.

The config file is never committed. A checkout without it still builds and opens on a setup screen.

## Credits

The family-portal idea was sparked by NetworkChuck's Skylight build, [The Burrow](https://github.com/theNetworkChuck/the-burrow) (MIT). Family HQ is a separate, phone-first app written from scratch.

---

Built by [Abel Arroyo](https://github.com/Dathaze20). If Family HQ helps your family, you can [buy me a coffee](https://buymeacoffee.com/dathaze20j).
