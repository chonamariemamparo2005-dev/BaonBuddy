# BaonBuddy 1.1

ITMSD 1 • Tracks A and C • Student budget chat and weekly allowance coach

This standalone Android app helps students track a Monday–Sunday allowance in Philippine pesos. It runs on Android 8.0 or newer. Gemini chat and live reviews require internet and a personal Gemini API key. No laptop server is needed.

## What changed in 1.1

- **Coach → Chat** opens a two-way budget conversation. Pick a starter or type a question, then ask a follow-up. Choose Filipino suggestions in Settings for Filipino replies. Up to six exchanges are saved for the day. Tap Clear to reset them.
- **Coach → Weekly review** generates one focused review and two tips. Only existing categories can be selected as the focus. Gemini cannot rewrite purchase categories. Change one yourself by tapping a purchase and selecting Category.
- Each change to purchases or allowance clears the saved conversation and review and invalidates pending replies. A new day starts fresh. With no purchases, chat is still available after you set an allowance. A review requires at least one purchase.
- Updating from 1.0 keeps saved amounts and purchase names. It discards old generated reviews and recalculates current categories from purchase labels when first loaded. Check unusual labels under History.
- Demo remains an offline sample. Exit demo to see Chat.

## Use a local .env in Android Studio

1. In the project root beside `settings.gradle`, copy `.env.example` to `.env` if it does not already exist. On Windows, use `Copy-Item .env.example .env` only for a fresh extraction.
2. Open `.env` and paste your own [Gemini API key](https://aistudio.google.com/apikey) immediately after `GEMINI_API_KEY=`. Save as UTF-8. Keep this file private.
3. Select the **debug** variant, sync Gradle and run the app again. Exit demo mode. Settings will say **Using project .env**. Add an expense and choose **Coach → Review with Gemini**. No in-app entry is needed for this build.

Gradle reads the key at build time. A new key requires a rebuild and reinstall. A nonempty debug key takes priority over any saved device key. When blank or absent, the app uses the existing Android Keystore setup. Release builds always use the device setup.

**Keep a keyed debug APK private.** The key can be extracted from the APK and generated build files. Before sharing a debug build, clear the value in .env, clean and rebuild, then check Settings on a clean install. Submit only key-free artifacts. Never send .env, build directories or credentials with your source.

## Try it

1. Install the supplied APK on your phone, or open this directory in Android Studio and run the app. The supplied file uses a classroom debug signature. If you rebuild with another signing key, Android treats it as a different signer. Use a separate emulator to avoid losing local records.
2. Tap **Explore demo** to see five example purchases. The demo has ₱1,500 available, ₱425 spent and ₱1,075 left. Its Coach is rule-based and clearly marked. Use **Demo · Exit** to return to your own records.
3. In personal mode, choose **Set weekly allowance**, enter 1500 and save. Add Chicken rice for 85 and Jeepney fare for 20. Check that the balance is ₱1,395. Tap any current-week expense to edit or delete it. The wallet icon opens the allowance editor.
4. Skip this step when **Using project .env** appears. Otherwise, use **Settings → Connect Gemini** to save your own key privately on the phone. Keep it out of chat, repositories, logs and screenshots.
5. Go to **Coach → Weekly review → Review with Gemini**. Check the observation, two actions and category breakdown against your purchases. To change the review language, enable **Filipino suggestions** in Settings and run a new review. If the internet is down, use **Use offline tips** or retry after reconnecting.
6. Test with fictional entries. Delete the last Food purchase, restart and verify there is no Food spending in the breakdown. Ask a follow-up question and check the amounts against History. Record actual observations. Capture 4–6 screenshots and practice the live defense. Check the APK prefix against your actual surname before submitting.

## Android Studio

Use JDK 17, Android SDK Platform 35, Gradle 8.14.3 and Android Gradle Plugin 8.11.1. This project uses Java, XML and framework Views. The included wrapper retrieves Gradle on first use. Allow Android Studio to create its local SDK settings. From Windows PowerShell at the project root, run `.\gradlew.bat :app:assembleDebug`. The new APK appears in `app/build/outputs/apk/debug/`.

## Where to look

| File | Responsibility |
| --- | --- |
| MainActivity.java | Screen navigation, draft state, input validation, week changes and background review callbacks |
| Ui.java and activity_main.xml | Scrollable content, safe insets, fixed actions, navigation, shared styles and touch targets |
| Ledger.java | Money parsing, local category guesses, weekly totals and remaining daily allowance |
| WeekStore.java | Private SharedPreferences documents keyed by Monday, separate demo data, and saved reviews |
| Coach.java | System instruction, structured JSON schema, HTTPS, response validation and error messages |
| Vault.java | AES-GCM encryption using an Android Keystore key. Only ciphertext and its IV are saved in preferences. |

The allowance is divided across all remaining calendar days, including today and weekends. Past weeks are read-only. Each week supports 80 purchases. Costs are positive with up to two decimals. The app floors the daily guide to the nearest centavo and shows zero if the budget is exhausted.

Live requests send the current week’s labels, categories, dates, prices, allowance and calculated totals. Chat also sends the question and up to six recent exchanges. The API key is sent in an HTTPS header. The fixed endpoint is Google's generateContent API. Local purchases are in private app storage, not encrypted with the API key. Keep labels nonsensitive. The app does not include developer credentials. A personal key can be exposed on a compromised device. Use a protected backend before public distribution.

## Repeat the checks

Run `.\verification\Run-Checks.ps1` with JAVA_HOME set to JDK 17. If necessary, pass -Sdk with your Android SDK location and -JsonJar with the path to [org.json 20180813](https://repo.maven.apache.org/maven2/org/json/json/20180813/json-20180813.jar). This dependency is only for the host test. The Android app uses the platform JSON implementation. Test fixtures require no network or API key.

## Real screenshots

Use the phone's screenshot buttons for Today, Add expense, History, Coach and Settings. Include a successful live review using fictional purchases. Exclude the API key screen. Check screenshots for private labels or notifications.

An optional Windows helper is included. Install the APK first. With one unlocked, authorized Android device connected through ADB, close overlays, return to Today, then run `.\verification\Capture.ps1`. It navigates the demo and saves five PNG files under verification/captures. If the UI differs, take screenshots manually. To capture an additional real review, leave demo, run a successful review with fictional entries, keep the saved Gemini card visible and run `.\verification\Capture.ps1 -Live`. The capture script was syntax checked only. Disable USB debugging afterward if no longer needed.

## References

- [Gemini model and capabilities](https://ai.google.dev/gemini-api/docs/models/gemini-3.1-flash-lite)
- [GenerateContent REST reference](https://ai.google.dev/api/generate-content)
- [Structured responses](https://ai.google.dev/gemini-api/docs/structured-output)
- [Google AI Studio key setup](https://ai.google.dev/gemini-api/docs/api-key)
