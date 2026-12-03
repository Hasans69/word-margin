# Word Margin (Android)

Point your phone at a book page, tap the shutter, and get the page's hard words
with short Bengali meanings, grouped by page number. Works with your own Claude, ChatGPT (OpenAI) or DeepSeek API key.

## Features
- Live camera view inside the app: one tap per page, no camera app
- Gallery import (up to 10 photos at a time)
- Torch button for reading at night
- Tap a word: see the sentence it came from and an English meaning, or remove it
- Copy the whole list ("word — অর্থ", grouped by page) to paste anywhere
- Flashcards
- Nothing is saved: words vanish when you close the app (copy them first)
- Settings: API key, model (Haiku 5.5 cheapest / Sonnet 5.5 better), word level, book title

## Build the APK with GitHub (no computer needed)
1. Put this project in a GitHub repository.
2. GitHub → the repo → **Actions** tab. The "Build APK" job runs on every push
   (or press **Run workflow**).
3. When it turns green (about 5 minutes), open the run and download
   **WordMargin-apk** under Artifacts. Unzip it to get `app-debug.apk`.
4. Open the APK on your phone and allow "Install unknown apps" when asked.

## Build with Android Studio (computer)
Open the folder in Android Studio (Ladybug or newer), let it sync, then press Run.
If it asks for a Gradle wrapper, accept creating one (Gradle 8.9).

## API key
1. Sign up at https://console.anthropic.com
2. Add some prepaid credit under Billing
3. Create a key under API keys and paste it into the app's Settings.
   The key is stored only on your phone.

Rough cost with Haiku 5.5: about 1-3 US cents per 50 pages.
