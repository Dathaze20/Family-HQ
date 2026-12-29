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
- Layout: use `FitText` (ui/Feel.kt) for any label that could overflow, size emoji and circles
  from `BoxWithConstraints`, and give wide screens their own arrangement. Celebrate wins with
  `LocalCelebrate` (confetti plus floating money) and `Haptics.celebrate()`.
- Parent area navigates with a menu at the top left (drawer), like the owner's other apps.
- Outing/behavior mode: deliberately left out for now.
- AR: later, not now.

## Roadmap

Done: Goal Board and Rewards; photo proof (camera only, app time plus EXIF check, parent decides);
family calendar with automatic US holidays; visual weather with what to wear (Open-Meteo, place set
by parents in Family); seasonal backdrop and holiday banners; Ready to Go checklist (cold gear hides
on warm days); afternoon routine and extra paid jobs; kitchen (fridge, freezer, pantry) feeding a
shopping list; live family drawing board; voice questions (weather, money, what's next, what's
coming up); in-app updater with a button on the profile screen and in the parent menu; school vs
no-school days (weekends, closing holidays, Day off events with an end date for breaks) with a free
Fun routine on days off; per-step parent voice notes (AAC in the task doc, family-private).

Still to do:
1. Home screen widget.
2. Full backup and restore (the money history CSV export is done).
3. Recurring calendar events; editing rewards in place.
4. Optional Gemini pre-check of proof photos.
5. AR, later.

## Conventions

- Build and test happen in GitHub Actions (`.github/workflows/build-apk.yml`); the owner works from
  his phone. Keep the build green and read failures from the run's annotations.
- Pure logic lives in `data/` with unit tests in `app/src/test`. Keep Firebase out of those files.
- `firestore.rules` must be updated alongside any new collection, and the owner pastes it into
  the Firebase console. `rules-test/rules.test.js` runs the rules in the Firestore emulator on every
  change (Security rules workflow): add a test for any new money or access rule.
- Money rules: payments use id `pay_<completionId>` and must match an approved check-off in the same
  write; approved check-offs are final; profiles are archived, never deleted; spends can't exceed
  the balance in the app.
- No family members' names, ages or personal details in code, docs or commit messages.
  That includes examples, comments and tests: use made-up names like Robin and made-up dates.
- Releases: raise `version.txt` (X.Y.Z, minor and patch under 100) and push to main. `release.yml`
  builds, signs and publishes `vX.Y.Z` and creates the tag itself (a pushed tag also works). `release.yml` signs with the private
  key in GitHub Secrets, pins its certificate, and publishes `family-hq-vX.Y.Z.apk`. The app's
  updater (`update/`) finds it by itself. Never change the signing key: phones would refuse updates.
- The Build APK workflow's artifact is a throwaway-key test build, not for installing.
