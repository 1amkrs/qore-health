# Credits & Third-Party Datasets

## Exercise Library (`androidApp/src/main/assets/exercises.json`)
- **Source:** [yuhonas/free-exercise-db](https://github.com/yuhonas/free-exercise-db)
- **License:** Public Domain (The Unlicense)
- Normalized locally into Qore Health's offline JSON schema (muscle groups, equipment types, difficulty levels, categories, and multi-step instructions). No remote images or runtime network calls are used.

## Exercise Vector Animations (`androidApp/src/main/assets/exercise_art/`)
- **Sources:**
  - [Workout Guide](https://github.com/bryllim/workout-guide) by [Bryl Lim](https://bryllim.com)
  - [Everkinetic](https://github.com/everkinetic/data)
  - [Open Exercise Art](https://github.com/AlexMollard/Open-Exercise-Art) by Alex Mollard
- **License:** [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)
- These `473` monochrome 512x512 multi-frame SVG path files are distributed under **CC BY-SA 4.0** (matching their upstream licenses), tinted dynamically at runtime to match Qore Health's Material 3 Expressive Light/Dark palette. Mapped locally to Qore Health's offline exercise catalog via `androidApp/src/main/assets/exercise_art_map.json`.
- Source archive used solely for the CC BY-SA 4.0 exercise path assets; Qore Health's Kotlin/Compose application code is written from scratch with no copied GPL-3.0 code.
- Additional `45` monochrome 512x512 single-frame exercise vector path files (covering Barbell/Olympic lifts and initial Dumbbell additions) were generated specifically for Qore Health and vectorized locally into `EvenOdd` SVG paths matching the same visual format.

## Typography
- **Roboto Flex** variable font (SIL Open Font License 1.1), bundled offline inside `androidApp/src/main/res/font/`.

## Inspiration
- Qore Health's Workouts hub draws feature-level inspiration from open-source offline gym trackers (including [InlitX/GymMane](https://github.com/InlitX/GymMane)), rebuilt from scratch in Kotlin, Jetpack Compose, and Material 3 Expressive.
