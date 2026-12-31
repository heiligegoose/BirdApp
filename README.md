# Voëlgids

A birding app for Android, in Afrikaans with English names, for Southern Africa. Everything works without internet.

- **Groepe:** birds by group, with comparison pages like a printed guide
- **Identifiseer:** five questions that lead to a short list
- **Reise:** records the route of a drive or walk, with every bird on the map
- **Lewenslys:** the birds seen so far, and the ones still to find
- **Soek:** Afrikaans or English, with or without accents, and forgiving of typing mistakes

The guide has 62 birds for now, and their information is **test data**. See [data/README.md](data/README.md) for replacing it.

## Building it

Needs Java 21 and the Android SDK (Android Studio brings both).

    ./gradlew test                  # all the tests
    ./gradlew :app:assembleRelease  # app/build/outputs/apk/release/app-release.apk

The app is signed with `app/test.keystore`. That file is private and not in this repository: put your copy there before building,
so that a new version installs over the old one and keeps its sightings. Without it, the app is signed with your computer's own debug key.
The Play Store needs its own key, which never goes into this repository either.

To look at the screens without a phone, run `./gradlew :app:recordRoborazziDebug`. The pictures land in `app/build/screens/`.

## Where things are

| Folder | What it holds |
|---|---|
| `core/` | Search, identifying, trips, life list and import. Plain Kotlin, tested without Android |
| `app/` | The screens, the database, location and route recording |
| `data/` | The bird guide, and the script that replaces its information |
| `licences/` | The licences of the two fonts |

## Keys and private lists

- API keys belong in the script that fetches the data, never in the app: anyone can read a key out of an installed app.
  Keep them in `secrets.properties`, which git ignores.
- Your own bird lists are not in this repository. Bring them in on the phone, under Instellings.
