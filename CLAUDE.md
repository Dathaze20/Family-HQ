# Family HQ: notes for Claude sessions

Read this first. It carries the decisions made while planning, so a new session can pick up
without re-asking.

## What this is

A parent-first family command center for Android. Kids check off routines on their own profile,
earn real dollars, and save toward real-life rewards. Parents approve the work and run the house.
Built for one family first, but every task, amount, reward and profile is parent-editable so it
can later serve any family (and possibly be sold). Keep it "Google Play ready" even though it is
sideloaded for now.

## Decisions already made (do not reopen without the owner)

- Native Kotlin + Jetpack Compose APK, not a PWA. Must work on any Android phone and screen size.
- Firebase Auth (Google sign-in, parents only) + Firestore. Set up once, no server to maintain.
  Configured from `google-services.json` read in `app/build.gradle.kts`; no google-services plugin.
- Kids never sign in. They tap profile circles (TV-style "Who's here?") on a parent-signed-in phone.
  Parent circles are PIN-locked.
- Money is integer cents everywhere. Approving a step writes an append-only ledger entry.
- Points are real dollars. Rewards are real-life things (park, favorite food, dollar-store trip),
  not digital badges. Kids think digital rewards are corny; streaks may exist quietly for parents.
- Every check-off is pending until a parent approves.
- No timers in kids' routines. One step at a time, read-aloud button, crisp haptics, no cartoon sounds.
- Look: dark, bright neon accents, professional but kid-friendly, "feels like a 2027 app".
  Everything should fit on one screen without scrolling where possible; the owner runs a larger
  font size, so test layouts at about 1.2x font scale.
- Parent area navigates with a menu at the top left (drawer), like the owner's other apps.
- Outing/behavior mode: deliberately left out for now.
- AR: later, not now.

## Roadmap (next phases, in rough order)

1. (Done) Goal Board and parent Rewards section.
2. Photo proof for key steps (bed made, floor clear, dressed): in-app camera only (no gallery),
   app-stamped time, EXIF as a background second check, optional Gemini pre-check, parent decides.
   Firestore docs, small JPEGs (no paid Storage bucket).
3. Family calendar: appointments, special school days (pajama day), days off, holidays. Kids see it.
4. Visual weather (top right, no numbers): animated scene plus the clothes needed (coat, hat).
   Open-Meteo, no key. Location set by the parents, never hard-coded.
5. Seasonal and holiday theming that changes automatically.
6. Ready to Go checklist: bag, homework, water, juice, snacks, hat, coat.
7. Fridge view and shared grocery list.
8. Family drawing board (idea credited to NetworkChuck's The Burrow; written fresh in Compose).
9. Afternoon routine, homework, extra paid jobs (feed the cat, clean the closet).
10. Home screen widget, backup/export. (In-app updater: done.)
11. Voice: "what's next?" and "how much do I have?".

## Conventions

- Build and test happen in GitHub Actions (`.github/workflows/build-apk.yml`); the owner works from
  his phone. Keep the build green and read failures from the run's annotations.
- Pure logic lives in `data/` with unit tests in `app/src/test`. Keep Firebase out of those files.
- `firestore.rules` must be updated alongside any new collection, and the owner pastes it into
  the Firebase console.
- No family members' names, ages or personal details in code, docs or commit messages.
- Releases: push a tag `vX.Y.Z` (minor and patch under 100). `release.yml` signs with the private
  key in GitHub Secrets, pins its certificate, and publishes `family-hq-vX.Y.Z.apk`. The app's
  updater (`update/`) finds it by itself. Never change the signing key: phones would refuse updates.
- The Build APK workflow's artifact is a throwaway-key test build, not for installing.
