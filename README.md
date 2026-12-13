# MyFit — personal fitness app (Android)

## What's in version 1
- **Profile:** name, age, height, weight, sex, goal, experience
- **Body:** daily weight and body fat, BMI, a chart with a 7-day average, history
- **Plan:** pick gym days and times and get a weekly program (full body, upper/lower or push/pull/legs, depending on how many days)
  - sets, reps, rest between sets and between exercises, all based on your goal
  - an animated demo and how-to cues for every exercise
  - a warning when the same muscles get under 48 h of recovery
- **Workout:** log weight × reps for each set
  - the rest timer starts on its own and buzzes the phone (and the watch, see below)
  - the screen stays on
- **Progressive overload:** suggested weights go up when you hit every rep and drop 10% after two misses in a row
- **Progress:** best lifts, an estimated 1-rep max chart per exercise, workout history
- **Health Connect:** reads steps, sleep, resting heart rate, active calories and weigh-ins from Zepp
  - writes your weigh-ins and finished workouts back

## What's new in version 2: food
- **Food tab:** describe a meal, take a photo, or both. Claude (Opus 5.5) estimates calories, protein, carbs and fat for each item.
  - You can remove items or scale the meal ("ate half", ×1.5, ×2) before adding it to the log.
  - Manual entry works without an API key.
- **Daily targets:** worked out from your age, height, weight, sex, activity level and goal (Mifflin-St Jeor formula). Shown as calorie and macro bars.
- **Favourites:** save a meal once, then add it again with one tap.
- **History:** browse past days and see a last-7-days calorie overview. Today's watch calories are shown alongside.
- **Setup:** paste a Claude API key on the **Me** tab. Get one at console.anthropic.com → API Keys. The key stays on the phone.
  - The estimator uses the API's default fallback if a request is declined.

## Design (v2.1)
- Five tabs, always labelled: **Today · Plan · Food · Progress · Me**. Body (weigh-ins and the weight chart) now lives under Progress → Body.
- Fixed brand palette (dark neutrals with a green accent, and blue, amber and violet for protein, carbs and fat), so the app looks the same on every phone in light and dark mode.
- The Workout screen has large −/+ steppers for weight and reps. On Me, a save bar appears only when you change something.

## Running it on your phone
1. Install **Android Studio** (https://developer.android.com/studio). You can skip the Android Virtual Device option.
2. In Android Studio choose **File → Open** and pick this `MyFit` folder. Let Gradle sync finish. The first time takes a few minutes.
3. On the phone, open **Settings → About phone** and tap **Build number** 7 times to turn on developer options.
4. Open **Settings → System → Developer options** and turn on **USB debugging**.
5. Plug the phone in by USB and allow the prompt on the phone.
6. Select your phone in the device dropdown at the top of Android Studio and press the green ▶ Run button.

## Getting the Amazfit Balance 2 data in
1. In the **Zepp app**, open Profile → Add accounts (third-party connections) → **Health Connect**, and turn on syncing.
2. In MyFit, open **Today** or **Me**, press **Connect** and allow access.
3. To feel the rest timer on your wrist, go to the Zepp app's notification settings for the watch and allow **MyFit**.
