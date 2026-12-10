# Family Pet Tracker

An Android app for keeping track of a household's pets: what they eat, what they like,
what comes back out, and when their meds and vet visits are due.

## What it does

- **Several pets.** Each pet has its own profile, history, and favorite foods.
- **Meals.** Log how much was eaten in quarters (none, ¼, ½, ¾, all), tap 👍 if they
  liked it, take a photo, and note who fed them.
- **Barcode scanning.** Scan a food's barcode once, and it's recognized every time after.
- **Favorite foods and a suggested eating plan.** Each pet's foods are ranked by thumbs-ups
  and how much gets eaten, and the top ones are suggested for rotation.
- **Health log.** Vomit, poop, diarrhea, pee, hairballs, or anything else, each with
  notes, a photo, and who found it.
- **Calendar and reminders.** Medications, appointments, and feeding times, once or
  repeating daily, weekly, or monthly, with a phone notification. A reminder can be
  assigned to a family member.
- **Family members.** Choose who's using each phone, and every entry records who did it.

## Installing on your phone

1. On your phone, open this repository's **Releases** page and download the newest
   `FamilyPetTracker-N.apk`.
2. Open the downloaded file. Android will ask you to allow installing apps from your
   browser or file manager the first time. Allow it, then tap **Install**.
3. To update later, do the same with a newer release. Your data is kept.

Every change pushed to `main` builds a new APK automatically (see `.github/workflows/android.yml`).

## Roadmap

- **Shared household:** sync one household between several phones (likely with Firebase),
  so everyone sees "fed 20 minutes ago by Sam" and nobody double-feeds.
- Feeding turns that rotate between family members.
- Charts of health events over time, and export for the vet.
- Possibly a cross-platform rebuild (iPhone support) once the features settle.

## For developers

- Kotlin, Jetpack Compose, Material 3, Room, Navigation Compose.
- Photos are taken with the phone's camera app and stored in the app's private storage.
- Barcode scanning uses Google's code scanner (Play services), which needs no camera permission.
- Builds are signed with `app/signing/sideload.keystore`, a shared key kept in the repo
  so each build installs over the last. Use a private key before publishing to Google Play.
- Build locally with `./gradlew assembleDebug` (needs the Android SDK).
