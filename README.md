# HanziFlow — Chinese Mastery

**0.11.0-alpha.** HSK 2025 indexes include 11,000 words, 3,088 recognition characters, 1,200 writing characters and 593 grammar headings. The first 62 grammar pages cover selected HSK 1, 4 and 5 topics. Vocabulary, characters and authored grammar topics provide their own SRS cards. The app includes 27 original everyday situations with 54 texts in Hanzi, tone-marked pinyin and Russian.

Open “Учёба → Уроки HSK” for eight guided lessons with a level filter. “Словарь → Только новые” shows all 1,000 HSK 4 or 1,600 HSK 5 words with draft Russian translations. Russian definitions now cover all 11,000 entries. English meanings are optional. The Russian text still needs editorial review.

Open “Экзамены → Мини-пробник” for eight-minute audio and reading sets. Each of the seven bands has two forms with independent saved attempts. Retry mistakes and omissions after submission without changing the original score. The app links to official archived papers and current materials. In “Учёба → Жизненные ситуации”, practise a role with on-device text comparison and isolated tone cues.

Open “Экзамены → Аудирование на время · История” to choose a duration. Each attempt shuffles the passages of the chosen band and their answer choices. The app saves answers, keeps the clock running after exit and displays the review after submission or timeout. The current pool has nine questions each for HSK 4 and 5, and four for each other band. These are short practice sets using offline Mandarin TTS.

Open “План на сегодня” for tasks based on actual reviews and unresolved errors from currently installed exercises. “Журнал ошибок” keeps prior records and shows the selected and expected answers and a lesson link. “Материалы HSK” links to official resources. The [coverage methodology](docs/CONTENT_COVERAGE_METHOD.md) documents how to regenerate the report.

Open “Речь → На слух” for word recognition, short phrases and dialogues. All 27 authored passages have answer explanations and a trilingual transcript with normal and slow replay. “После блока” waits for every answer in the passage before showing the review. This mode is also accessible from “Экзамены”. The immediate practice offers a labelled text aid. Each visible transcript line can open guided reading and a qualitative recording of the voice pitch contour.

Open “Уроки HSK” for original guided lessons on meetings and internship interviews (HSK 4), research plans and dormitory deposits (HSK 5). Each includes contextual vocabulary, grammar constructions, separate reading and listening passages, objective practice and speaking and writing self-checks. Progress is saved locally. Specific vocabulary mistakes add SRS cards without overriding prior grades.

Each life-situation line can be spoken by an installed offline Mandarin TTS voice at normal or slower speed. Guided reading uses the device's on-device Mandarin recognizer on compatible Android 12+ devices to compare recognized text with the selected line. A separate recording shows the measured F0 contour beside the schematic written-tone sequence; the guide labels syllables, omits a fixed neutral-tone pitch, and explains possible tone changes. These are not phoneme grading, per-syllable alignment or a calibrated pronunciation score.

## Run on a development computer

1. Install Android Studio with JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Android 8.0+ device (API 26).
2. Open the directory containing `settings.gradle.kts`. Set Gradle JDK to 17; use Gradle 8.9. A wrapper binary is not supplied because it could not be downloaded in the source environment. Use an installed Gradle 8.9 to run `gradle wrapper --gradle-version 8.9` if you want the wrapper.
3. Sync Gradle. Run `gradle :core-domain:test :app:lintDebug :app:assembleDebug` (or `./gradlew` after generating the wrapper).
4. Install `app/build/outputs/apk/debug/app-debug.apk` after successful compilation: `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or Run in Android Studio. Grant microphone permission only when recording. Install an offline mainland Mandarin TTS voice on the device if needed.
5. On first run select HSK 4, add words to review and open “Жизненные ситуации” from the learning menu. Select a situation, dialogue or story, then listen to a line or read it aloud. The separate tone recording compares a schematic tone sequence with measured F0; use it in a quiet room. A full pronunciation score is not implemented. Personal PDF/TXT imports and pasted or loaded personal dialogues remain in app-private storage.

## GitHub

Canonical repository: https://github.com/Aidoni0mi/HanziFlow. Public visibility explicitly confirmed by owner. Do not commit personal books, recordings or secrets. Published 0.3.0 commit `697aab1` passed Android CI in run 45698885382. The 0.4.0 implementation passed push run 46061710393 and pull-request run 46061715516; both produced a HanziFlow-debug artifact. Physical-device QA remains required before publication. No public redistribution license has been selected.

## Verified in this environment

See [0.11.0 test evidence](TEST_REPORT.md) and the [content matrix](CONTENT_COVERAGE.md).

The 0.7.0 candidate passed 69 Kotlin unit tests, structural content and migration checks, debug APK assembly and Android Lint on 2026-12-09. Native Mandarin voice and microphone behavior still need testing on a physical device.

The 0.6.1 candidate passed 58 unit tests, the data validators, the three SQLite fixture tests, debug APK assembly and Android Lint on 2026-12-08. The two new tests exercise retired question IDs and source changes.

On 2026-12-08 the 0.6.0 source passed 56 unit tests, content validators, debug APK assembly and Android Lint (0 errors). Generated SQLite migration checks and device observations have separate evidence in the project status and pull request.

On 2026-11-28 the 0.4.0 source passed 27 JUnit tests, both data validators, debug APK assembly and Android Lint locally and in GitHub Actions. On 2026-11-29 its exact CI APK was installed on a temporary API 34 emulator. The 0.4.1 implementation passed 29 tests, both validators, local APK assembly and Lint; its final local APK also passed a course and permission-denial smoke test on that emulator. The 0.5.0 source passed 40 unit tests, both validators, local APK assembly and Lint (0 errors) on 2026-12-02. Current CI status is tracked in PR #1; physical-device QA remains required. See `docs/QA_0_3_REGRESSION.md`.

## Documentation

- `SOURCES.md`, `CONTENT_COVERAGE.md`: provenance and actual content gaps.
- `ARCHITECTURE.md`, `ROADMAP.md`, `PROJECT_STATUS.md`: implementation status and gates.
- `PRIVACY.md`, `SECURITY.md`, `THIRD_PARTY_NOTICES.md`: privacy/security/licensing.
- `CONTRIBUTING.md`, `CHANGELOG.md`: development process.

No guarantee of exam results or pronunciation accuracy. For personal learning only pending content and device verification.
