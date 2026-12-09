# Seaside Farm Helper — agent instructions

## Start here
- Repo: jaimehome-gif/Seaside-Farm-Helper; active development branch `build/android-v2`, existing PR #1 to main. Read `WORK_HANDOVER.md` before editing. Do not start from main or recreate the app.
- Android Java + offline WebView dashboard. Target game package `com.funplus.familyfarm`. Android 11+ required for Accessibility screenshot API. No INTERNET permission in helper.
- User wants minimal setup, one-button farming and earned resources, not repeated plans. Continue in batches of actual code changes + tests + APK workflow. User explicitly requests multiple meaningful improvements per build, not one change per APK. Keep existing UI and features unless repair needs them.
- Preserve STOP, foreground-game checks, local-only screenshots, manual Android permission, adult settings and purchase protection. Never alter currency balances, bypass paid purchases, auto-spend RC or tap an unverified control. No background gameplay.
- Do not claim full autonomy or a fix on a physical phone from synthetic tests. Label recognition, experimental taps, verified visual outcomes, and real game results separately.
- Do not merge main or delete working APKs merely to trigger CI. Use branch PR #1 workflow. Check current head before editing; atomic commits or a normal push with no force.
- Every update: increment versionCode/versionName in app/build.gradle, visible version in MainActivity.java, APK name in .github/workflows/build.yml; add relevant regression tests; inspect CI conclusion and artifact ID before sharing APK link.

## Code map
- FarmTapService.java: foreground guard, capture, OCR, overlay, semantic/visual actions, STOP.
- FarmObjects.java: 7 screenshot-based RGB templates and localized wheat-to-soil checks and experimental apple, pear and grape fruit/canopy verification; cancellable worker for full-screen matching.
- VisualFarm.java: blur and chest visual diagnostics.
- AutonomousJob.java / FreeResources.java: strict semantic eligibility, earned reward mode.
- ScreenContext.java / MissionGoal.java / MissionRows.java: panel recognition.
- FamilyAccess.java: protected routines and settings.
- MainActivity.java + assets/helper.html: Android UI and offline dashboard.
- tests/*.java + tests/dashboard.test.cjs: regression suites.

## Build/test
Java 17, Gradle 8.9, SDK 35. Run `node tests/dashboard.test.cjs`. Native tests are plain Java; use exact javac/java commands in .github/workflows/build.yml. Run the backup and signing regression suites too. Local development may use `gradle :app:assembleDebug`; its debug key is not a release identity.

Starting with 3.45, public CI runs `:app:assembleRelease` and uploads an explicitly unsigned staging APK after package/version, permission and nondebuggable checks. This staging file is not installable. Read `RELEASE_SIGNING.md`: download the exact successful CI artifact and sign it with `scripts/release_apk.py sign` using the retained private signing identity outside the repository. The certificate must match `release-signing.json`; never generate or substitute another release key. Verify the final signed APK before sharing it. Inspect CI conclusion and artifact ID before reporting a completed release. Old CI debug APKs used different certificates and cannot update to this identity in place.
