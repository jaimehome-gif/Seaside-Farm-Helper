# Work handover — Seaside Farm Helper

Updated 30 November 2026. This file is the compact continuity record for ChatGPT Work or any coding agent. No need to reconstruct chat history.

## 3.43 recovery checkpoint — 2 December 2026

3.42 CI passed: https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46779378974/artifacts/15556415748 . Research on external automation frameworks is in AUTOMATION_RESEARCH.md. Added a no-training, read-only Show targets button with temporary non-touchable crop rectangles (yellow candidate, green chosen job); cleared before captures and on STOP. Last automation diagnostic now retains the most recent foreground session's stages from scan/selection to gesture and local outcome. Replay includes preview-positive and negative cases. No actual device action has yet been confirmed. No new auto-tap categories, no weakened spending safeguards. Build result pending.

## 3.42 recovery checkpoint — 2 December 2026

User reports app is not delivering the original requirements. Stop speculative feature expansion until a real device action is demonstrated. 3.41 source tests passed but APK assembly failed on Maven HTTP 429; no 3.41 APK. 3.42 adds explicit screen/selection rejection reasons, replay checks and bounded CI retry for dependency 429 only. CI pending. See REAL_DEVICE_ACCEPTANCE.md. No new graphical action types added.

## 3.41 development checkpoint

Farm all can use a second tree or machine of the same kind when the strongest landmark is the crop being tapped or has disappeared. Two separate landmark kinds still have to agree. Pre-tap target and landmark checks also compare size to catch zoom changes. Selection checks mission-ranked jobs in order and stops scanning once it finds an eligible one. Semantic controls are checked again for panel changes and session expiry before activation. The five-tap limit and inventory test on the phone still apply.

## 3.40 development checkpoint

[PR #1 build 46536528378](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46536528378) passed for source `f047fe70133a0380f6f531d6605367f3ac6b3085`. The signed debug APK (versionCode 55) is in [artifact 15433463412](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46536528378/artifacts/15433463412). CI checked the signature and absence of INTERNET permission. Local native, screenshot replay and dashboard tests passed.

Based on `a29c0f8` on the active branch. The latest comparable visual harvest now retains one private cropped before/after image of the tapped rectangle. The baseline comes from the independent frame immediately before dispatch. In Settings, open Farm tools → Last automation diagnostic → Last harvest. Compare the two halves, then check inventory in the game. Clear pictures removes the local pair. A scene change or an unreadable frame cannot supply an after picture; the review shows the timestamp of the last comparable pair.

Wheat selection now excludes plots where the soil reference already matches at the intended verification point. Tests cover exact paired pixels, bounds, non-crop targets and pre-existing bare soil. No new animal, machine or spending actions were enabled. Live device inventory confirmation and independent post-harvest examples are still outstanding.

## 3.39 development checkpoint

Based on active-branch commit 8483f248. Its 3.35 PR build passed in [run 46511360941](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46511360941) with artifact 15422352855. Version 3.39 (54) advances beyond the parallel test builds.

- Each object template now scans the frame once for all zooms and candidates, with score ordering, non-overlap suppression, existing caps and cancellation. Same-frame anchor counting reuses the located anchors.
- A verified crop can take priority over opening a new panel. The five-tap cap, independent pre-tap read, stationary landmarks and stop on unknown post-tap state still apply. Small movements of overlapping semantic controls no longer count as completed work.
- Fruit confirmation requires fruit pixels to turn into leaves as well as the surrounding canopy to stay stable. Darkening or covering the fruit alone fails verification.
- The PR test suite now replays sanitized scenery crops from 99903.jpg and 99891.jpg. The farm crop is from the reference scene; the coastline is a separate negative. Neither is an independent after-harvest example.
- Source commit `10c833aef2151888385c1817fb489d1314b5d180` passed [PR #1 build 46532916358](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46532916358). The workflow assembled the debug APK, verified its signature and checked the permission list. [Download artifact 15431518183](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46532916358/artifacts/15431518183) and extract `Seaside-Farm-Helper-3.39.apk`. Local native and dashboard suites passed. On Android 11+, use Read screen then Farm all. Highest-priority missing evidence is still paired before/after frames and actual inventory change on the phone.

## Latest confirmed baseline
- 3.34 commit 944bcc1fc168048133bd5974ccf8d0aaeedde076: CI passed. APK https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46506882510/artifacts/15418634899
- 3.35: experimental pear and grape harvest candidates and local fruit/soil checks; mission-aware crop priority, skip overlay-obscured targets, extra delayed post-read without a repeat tap, background cancellable image matching; synthetic tests expanded. CI and phone tests pending. No real post-harvest fruit references yet.
- 3.33 commit 38b802cf43163efc5058bca015208ddad090ae16: CI passed. APK https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46486926768/artifacts/15409184751
- 3.34: wider template zoom range, multiple reference matches per object, experimental apple harvest after wheat with strict template + red fruit presence, post-check for fruit reduction and retained canopy with independent stationary anchors. No real apple post-harvest reference yet; synthetic tests only. Other objects still read-only. CI pending.
- Version 3.32, commit 13021bae18ba78679c130d45396da744d8504b40: all CI checks passed. APK https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46486290072/artifacts/15410511629
- 3.33 in this commit: up to six non-overlapping wheat candidates, select unattempted plot with two stable anchors, up to five consecutive graphical harvest attempts per foreground session only after local wheat-to-soil evidence, stop on uncertainty or scene movement. New synthetic multi-plot regressions. CI and physical-device results pending.
- Version 3.31, commit 60029c7184c00df223c46e487113b33908753b17, CI passed.
- APK: https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46308329058/artifacts/15329002604
- Active branch: https://github.com/jaimehome-gif/Seaside-Farm-Helper/tree/build/android-v2
- PR: https://github.com/jaimehome-gif/Seaside-Farm-Helper/pull/1
- 3.32 changes in this commit: local verification of the original wheat plot rather than comparing global best matches; distinct stationary anchors; require new empty soil and no remaining wheat at that plot; fail closed on ambiguous changes. Added regression tests. CI result must be checked separately.

## Actual device evidence
- User reported 3.27 did no jobs and could not read the screen.
- 3.28/3.29 diagnostic screenshots: 6, then 9, then 11 OCR lines; only 3 Android game nodes and 1 clickable element. Most game controls are graphical; do not spend iterations adding hypothetical Accessibility labels.
- 3.29 fixed giant central overlay, moved it to side and hid during capture. One screenshot showed a blurred game background; cause not confirmed.
- User supplied clear farm screenshot (99903.jpg in chat), with ripe-looking wheat, empty soil, fruit trees, grapes, cows and production machines. FarmObjects.java stores the seven sampled references. At 480px normalized width, wheat reference box (282,123)-(306,146), soil (275,180)-(299,191), pear (207,120)-(245,150). Other reference dimensions encoded in class. These are sample coordinates only, never fixed tap locations.
- Chest event screenshot text: "12 chests will show each day", 8/12 visible. Chest matching is read-only. No verified actual harvest or automatic reward collection on phone yet.

## Acceptance criteria and next work
1. Install newest successfully built APK; Android Accessibility enabled manually. Open clear main farm, tap Read screen; expect visual matches and readable text. Tap Farm all and record status before/after a wheat action. Confirm actual inventory change on phone.
2. If visual matcher misses, collect clear screenshots of the SAME crop at multiple zooms, and before/after harvest. Add independent real-image crops as fixtures; synthetic matching alone is not proof. Keep screenshots local or sanitized; never store unrelated phone info.
3. Improve matching for additional crops using actual readiness and post-harvest examples. Only enable bounded action after positive/negative tests and explicit state verification. 3.33 allows up to five experimental wheat actions per session, advancing only after visual evidence; 3.35 adds experimental apple, pear and grape collection; other object references read-only. No evidence yet for reliable automatic planting/feeding/production.
4. Implement repeated verified jobs, navigation, reward collection, mission fulfilment incrementally using real screen states. Keep all existing planners and manual routines. Do not claim unlimited coins/RC or paid unlocks; earn rewards legitimately, exchanges manual.
5. At each checkpoint, record version, commit, build URL, tests, artifact, known blockers here. User explicitly requests multiple meaningful changes per build and has limited Work turns; batch improvements and leave clear handover instead of asking repeated questions.

## Quick resume prompt
Read AGENTS.md and WORK_HANDOVER.md on build/android-v2. Inspect current head and CI; continue actual visual farming repair from latest code. Preserve previous functionality, test, commit and build APK. Report the verified artifact and remaining physical-device blockers. Update handover before ending.
