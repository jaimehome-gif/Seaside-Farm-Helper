# Work handover — Seaside Farm Helper

## 3.47 longer foreground watch and stable outcomes — development checkpoint, 12 December 2026

- Source based on 3.46, active branch build/android-v2, PR #1. Updated version to 3.47 (code 62). No actual device harvest or inventory confirmation has been supplied.
- The no-training **Farm all** mode no longer quits after two empty image scans or immediately after the first visibly changed harvest. While the original game remains foreground, it polls with bounded 2.5–10-second delays, for at most 24 consecutive empty reads and no longer than the existing three-minute session. An observed semantic change or verified local harvest resets only the idle count, never the session deadline. STOP, 5 visual attempts, 20 semantic changes, screenshot/geometry safeguards, warnings and purchase restrictions remain. Free rewards still use the shorter two-rescan behaviour.
- Trained Harvest, Collect, Plant, Feed and Restock actions now require **two independent, newer, stable post-action target samples** instead of treating any single-frame visual change as progress. The new guard rejects transitional animation, missing or flat image data and disagreement between two observations, and stops an unconfirmed action without repeating it. The evidence exporter can include the last comparable second frame, with the outcome typed explicitly; even two stable changed images do not prove inventory, crop growth, or production completion.
- Added pure Java regression tests for the foreground session watch and post-action stability guard. CI native test job runs both. Code/build verification and source commit are not yet confirmed in this checkpoint.
- No unverified planting menu, purchasing, RC spending or unattended background gameplay was enabled. The next physical acceptance test remains a witnessed Farm all session, game inventory review, and a single exported evidence ZIP.

Updated 9 December 2026. This file is the compact continuity record for ChatGPT Work or any coding agent. No need to reconstruct chat history.

## 3.46 trained automation and fresh-action checks — 9 December 2026

Based on `6994d65807fcdb6475b7099a27fc631c3db8ba92`. This update is **3.46, versionCode 61**. The user asked for a substantial push toward complete automation. No new phone action report was supplied. There is no attached Android device in this environment; do not equate the tests below with a live harvest or full autonomy.

### Implemented in this batch

- Fixed two trained AUTO queue defects: cross-action coordinate deduplication discarded Plant jobs sharing Harvest plots, and truncating the queue before scheduling starved later job types. The new `TrainedFarmSession` retains up to 250 candidates, rotates through Harvest/Collect/Plant/Feed/Restock, and keeps distinct phases at the same location. It waits for never-attempted jobs to become ready within a fixed deadline. Advanced AUTO offers two or five minutes, at most 75 attempts; ordinary approved Farm all uses two minutes and at most 50 attempts. Mission/coin routines retain their existing separate limits.
- Each trained action uses a selection frame, an independent pre-action OCR/landmark/sample check, reservation before dispatch, and a newer outcome frame. Freshness is measured from the screenshot request on a monotonic clock, with a five-second limit. All trained phases near the selected location participate in ambiguity checks, even if they were already attempted or lie behind the helper panel. Only the selected tap must be clear of the panel. An unconfirmed production action or unavailable result stops the run; no automatic attempt or budget reset occurs.
- Added a local crop recheck that searches the fresh frame near previously observed targets and landmarks. It retains the strict readiness, size, position, farm-scene and two-distinct-landmark requirements. Pre-action OCR, warnings, foreground and overlay guards remain. It avoids the global crop/chest search immediately before a visual harvest. Desktop timing and exact evidence limits are in `PERCEPTION_EVIDENCE.md`; phone performance is unmeasured.
- All five gesture dispatch paths use `ActionCycle`: a missing or late Android callback stops the session after ten seconds without a retry. STOP clears both cycle and watchdog, and later callbacks cannot resume the old run. Independent session deadline callbacks also stop a pending read at the fixed time limit.
- The service retains one atomic, app-private evidence record with normalized game images, source version, source/normalized geometry, monotonic and wall-clock request times, outcome and the associated report. A comparable action provides the immediate pre-action and post-action images. A session that sends no gesture can instead retain its first and last successful reads, explicitly marked `NO_ACTION_SENT`. **Last farm report → Export farm evidence** writes four fixed ZIP entries only after the user chooses a destination; no PIN or automatic upload is involved. Clear deletes the record and invalidates older queued writes. Corruption, bounds and SHA-256 integrity are validated on load/export; saved metadata never changes to a later installed version.
- Recovered the complete, valid base APK from the truncated `FamilyFarm-original-apks.zip` already supplied by the user. Its package is `com.funplus.familyfarm`, version `10.1.200` (702); the inner ZIP CRCs and Android v2/v3 signatures verify. Standard ASTC decoding yielded game-authored crop-stage images and product input/output atlases. Lua remains encoded and was not modified or treated as plaintext. `GAME_EVIDENCE.md` records exact provenance. Only four tiny normalized recognition fixtures were added to Git; full game binaries and sprites remain outside the repository.

### Validation and outstanding work

All 23 native test executables passed under the exact JDK 17 used by CI; new scheduler coverage has 323 assertions, gesture lifecycle 30, ZIP evidence 39, persistence codec 29. Backup coverage has 68 assertions, the dashboard has 67 and signing safeguards have 20. The full original farm photo reproduced all seven reference kinds; the separate coast photo did not classify as a farm. Composed seed/sprout/green-ear negatives reject harvest readiness at three sizes. These are replay/implementation checks, not observed game transitions. Local release assembly and the exact PR workflow passed; the verified release record follows.

Reuse the private release identity pinned by 3.45, certificate SHA-256 `aa0c53a056953149a095a6b2aee41bb74943beee5619328d54c911b3f742a7fd`. This higher-version release is intended to update 3.45 in place. Do not regenerate the key or instruct a 3.45 user to uninstall. Public CI artifacts remain unsigned staging inputs.

Next decisive evidence: run this build on the actual farm, check an inventory change, and attach its exported evidence ZIP. Graphical seed-menu choices, untrained feeding/restocking, repeat crop-growth cycles, mission completion and unattended 24/7 operation are still unverified. Asset names and synthetic tests cannot authorize guessed controls. Keep existing working planners/routines and use the new evidence to target the next implementation.

### Verified 3.46 release record

- Source commit: `28a34788c743f177f87617c159a6b7926d49923e`; source tree `8841e07124c6e6dbf3bd4e14c421ae1702dd8720`.
- PR #1 workflow [run 48207980843](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/48207980843), job `147976643284`, completed successfully. All test groups, release assembly, unsigned staging inspection and artifact upload passed.
- Artifact `16239154610`, `seaside-farm-helper-unsigned`; archive SHA-256 `d106985ba6ae9c25d1386017435c61439eb9aa8a78e68db355c61fc28ca59a75`. Its only entry is `Seaside-Farm-Helper-3.46-unsigned.apk`, SHA-256 `6264329bec0af5a696cb10cdc0111ed6cefded7170d5cbc66239bac2ab6509c6`. The archive digest and source head were checked before signing.
- Final signed installer: `Seaside-Farm-Helper-3.46.apk`, package `com.seaside.helper`, version `3.46` (61), 45,722,125 bytes. APK SHA-256 `05f2a14fa936b069a929548b45a23e6f5550ca0573c8d6dc6a8ec269507c136f`.
- Signer certificate SHA-256 `aa0c53a056953149a095a6b2aee41bb74943beee5619328d54c911b3f742a7fd`, matching the retained 3.45 identity. The protected signer verified package/version, nondebuggable status, absence of INTERNET permission, signature and 16-KiB ZIP alignment before publishing.
- Durable delivery: Library file `libfile_fde3_f-450d8716c450819180113f60656ac8fa_97c40c4419d4819199323d7ab8e7f554`, file ID `file_00000000f06c8210b61b706604d445ee`, version 0. The saved size and local SHA-256 were rechecked; identity/version attributes were applied. [Signed APK](https://chatgpt.com/library?file_id=libfile_fde3_f-450d8716c450819180113f60656ac8fa_97c40c4419d4819199323d7ab8e7f554&account_id=personal).
- The final source review found no remaining concrete blocker in the new queue, local crop check, timeout or evidence paths. No actual Android phone installation, game action, inventory gain, planting cycle or 24/7 run was observed.

## 3.45 signing, migration and crop-state repair — 9 December 2026

Based on `21d00f6302abaff805a19f3fead9b18de0186104`. This update is **3.45, versionCode 60**. The user asked to keep going; no new physical-phone report or independent planting/growing screenshots were supplied.

### Changes in this batch

- A dedicated private release identity has been retained as `Seaside-Farm-Helper-Signing-Identity.zip` outside this repository. Its public certificate SHA-256 is pinned in `release-signing.json`: `aa0c53a056953149a095a6b2aee41bb74943beee5619328d54c911b3f742a7fd`. The same private identity must be reused for later releases. Read `RELEASE_SIGNING.md`; never generate a replacement simply because a scratch environment no longer has the key.
- Public CI now builds a nondebuggable **unsigned release staging APK**. It cannot be installed directly. The protected signing script verifies the retained key against the pin, requires external password files, checks package/version/permissions and rejects signed or debuggable input. It signs the exact downloaded CI artifact, verifies its final certificate and alignment, then publishes a new output file without overwriting existing installers. Private signing inputs are absent from Git and CI.
- Reproduced and fixed a readiness bug: a wheat match from an earlier frame could be accepted on a later blank frame because the old score was trusted. Readiness now checks actual current crop pixels at the strict threshold and rejects absent/invalid frames and boxes. The same rule applies to crop selection.
- Post-tap verification now distinguishes missing images, a crop not ready in the original frame, changed landmarks, new local soil, fruit reduction, an unchanged ready crop, and an unknown result. The first/final check reason is retained in session diagnostics; comparable crop images also retain their reason and app version. A missing post-tap read reports its failure instead of implying that a readable crop failed to change.
- Reproduced a multi-harvest stop with synthetic scenes: the first frame's capped landmark list eventually referred only to harvested vines. The next-job reference now advances only after an accepted local outcome with two stable landmarks. A gesture alone or an uncertain outcome cannot advance it. Fresh pre-tap reads, STOP, foreground/geometry checks, five visual taps and the three-minute session limit remain.
- Backup v2 includes planner data, saved routines and geometry, learned RGB samples, two auto landmarks, valid item/sample bindings, custom names, and separate Kitchen/Helicopter icon examples. Strict, bounded validation runs before changes. Legacy v1 imports remain supported. PINs, permission/approval state, remembered farming consent, diagnostics and notification schedules are not imported. Restore clears reusable farming consent, checks writes and retains a rollback journal for interrupted restores. Old dashboard timers and input stay paused until reload or recovery, preventing an overdue timer or daily reset from overwriting restored data. Imported and loaded landmarks must retain the native density-dependent separation. The update dialog now explains signed installers and unsigned CI staging correctly.

### Migration and remaining evidence

The stable identity begins with 3.45. It **cannot update the previously delivered 3.43 or 3.44 CI APKs in place**, because their temporary debug certificates differ. Export whatever the installed helper supports before replacing that helper; leave Family Farm Seaside installed. Old v1 exporters cannot retroactively include learned images or landmarks. The more complete v2 backup applies to exports made by 3.45 onward. Subsequent releases signed with the retained identity should preserve normal Android update continuity; an actual in-place device update still needs phone verification.

No automatic graphical planting or inferred growing state was added. Unknown post-harvest pixels remain unknown. Current fruit/soil positive transitions are synthetic; real inventory gains, a seed-selection screen, planted/growing plots, and a complete harvest/replant/harvest cycle remain unverified. First phone test: clear farm → **Farm all** → inspect actual inventory and **Last farm report**, then **Last harvest** if a comparable pair exists.

Validation: all 19 native test executables pass under exact Temurin JDK 17, including 68 backup assertions. Dashboard tests pass 67 assertions, including all nine scheduled callbacks during restore and resumption after read-only export. A separate compatibility probe exercised the real UI handlers for all 14 planner stores. The stale-wheat, harvested-landmark and old-timer restore faults were reproduced; corresponding regression tests pass after repair. All 20 release-signing tests pass. Actual missing/wrong signing identities block the protected Gradle task before assembly; actual debug and already-signed APKs are rejected by the release checks. A real signing smoke passed with the retained identity. During that smoke, a shared password-file EOF bug in apksigner invocation was found and fixed without exposing passwords. Independent reviews covered matcher integration, backup format compatibility, restore writes and release configuration.

### Verified 3.45 release record

- Source commit: `34a9f1582e65ef2c300d800914a8a330bbe92586`.
- [PR #1 workflow 48203978070](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/48203978070) completed **successfully** on 9 December 2026. All dashboard, native, backup, signing-safeguard and release-assembly checks passed. CI confirmed the release staging APK is unsigned, nondebuggable, the expected package/version and has no INTERNET permission.
- [Artifact 16237640825](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/48203978070/artifacts/16237640825), nonexpired when checked, contains `Seaside-Farm-Helper-3.45-unsigned.apk`. This is **not installable**. The downloaded ZIP SHA-256 matches GitHub's artifact digest: `a02ce34892891b3e76ae1c00cded639decbbd59b18ac2028f8144d212a55702f`. The extracted unsigned APK SHA-256 is `89262a898d61c3bdea77dc4fdbb8255f94507385da000024af6c479d1b3c6f70`.
- That exact CI APK was aligned and signed using the retained private identity. The protected release script verified package `com.seaside.helper`, version 3.45 (60), nondebuggable, no INTERNET permission, valid v2 signature, exact pinned certificate and ZIP alignment before publishing it. No random debug identity was substituted.
- Final signed installer delivered privately: `Seaside-Farm-Helper-3.45.apk`, **45,689,357 bytes**. SHA-256: `19fd8405227cbf119051269b1a1c36a1a32b67ff7e2375a0e89186fdd1c7b866`. Certificate SHA-256: `aa0c53a056953149a095a6b2aee41bb74943beee5619328d54c911b3f742a7fd`. The installer and signing-identity recovery bundle were retained separately; private signing files are not in Git or the public CI artifact.

Android file-picker/restore interruptions, a subsequent in-place signed update, and actual game inventory still require physical-device acceptance; pure tests and build success do not prove those flows. The next development change should use the phone's 3.45 report and actual before/after crop evidence, especially before attempting automatic planting.

## 3.44 recovery repair — 9 December 2026

Based on `917faa9629655c528e1421222f206357b7ef06d2` (3.43, versionCode 58). The 3.43 workflow actually passed in [run 46843975414](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/46843975414); the old chat's 3.31 build and proposed 3.25 target were stale. This update is 3.44, versionCode 59.

- Reproduced a concrete screenshot-pipeline bug: the old clarity gate sampled only the left strip. The existing real farm crop, placed in the replay frame, was rejected before crop matching. Clarity now examines six interior regions and requires detail in two columns, retaining the existing contrast/density thresholds. Replay now includes the clarity gate and rejects strongly blurred scenery; small sharp controls and system-bar detail are negative tests.
- Fixed lost foreground-window callbacks after OCR and after crop matching, which could leave `semanticRun` busy without any queued work. `ScreenReadCycle` supplies one terminal result, stage timings and a display/rotation snapshot. STOP, timeout and superseded requests cannot publish late OCR/matcher output. A failed read returns control to the existing bounded retry/stop flow.
- If every eligible visual crop is covered by the helper, the simple panel may move once to the opposite side. The predicted position must clear the crop; a fresh full scan and independent pre-tap read follow. Actual bounds are checked before dispatch. Crop thresholds, two-landmark check, five-tap limit and three-minute foreground limit remain.
- Advanced mode now has the same recognition-based **Farm all** entry. Its former recorded-position **Farm All** action is named **Saved farm** and explains missing layout/recording requirements. Saved routines and the existing Play game action are retained.
- **Last farm report** is directly accessible from the helper home screen without entering a PIN. **Copy report** is user initiated. Installed version, separately dated/versioned status, read summary, capture/OCR/matcher timings and session stages are included. The existing cropped before/after review remains; no screenshots are uploaded.

Validation: dashboard regression suite (46 assertions) and all 18 native test executables pass with exact Temurin JDK 17. The new replay test fails against the original clarity gate and passes with the repair. Separate code review found no blocking lifecycle/overlay issue. Local Gradle 8.9 APK assembly passed; signature verification passed, package/version are `com.seaside.helper` / 3.44 (59), and INTERNET permission is absent.

### Verified 3.44 release record

- APK source commit: `580c5f55bfe6683e325a54fc7b64385f4cf5621b`.
- [PR #1 workflow 48197747539](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/48197747539) completed **successfully** on 9 December 2026; dashboard, native tests, APK assembly, signature and permission checks passed.
- [Artifact 16233973317](https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions/runs/48197747539/artifacts/16233973317), nonexpired when verified, contains `Seaside-Farm-Helper-3.44.apk`. APK size 46,515,331 bytes. Downloaded archive SHA-256 matches GitHub metadata.
- Downloaded final APK independently checked with Android build-tools: valid v2 signature, `com.seaside.helper`, 3.44 (59), minSdk 26, targetSdk 35, no INTERNET permission. APK SHA-256: `559a57eb4f84121a5aef374d1791ea1982317627ea0451376a2485e7272a3351`.
- **Signing continuity failure:** final CI 3.44 certificate SHA-256 is `c71cd429b2666b956282539e2450ccd8485f5b08e21f026b3f770db893a4070c`; actual prior CI 3.43 is `6bcb30857167590083d2e59c7114336b1b04d9d86e17fb7ef12b8143d5b3edf7`. These differ. Android cannot install 3.44 in place over that 3.43 APK. Do not repeat the earlier advice to install over the previous version. The workflow generates debug signing and has no stable key configured. Recover the prior private key if available for future compatible releases; otherwise export supported helper planner/routine data before replacing the helper. Backup does not include learned image samples or approval state. Do not uninstall Family Farm Seaside. A valid signature alone is not update compatibility.

Physical phone acceptance remains outstanding. These are reproduced implementation repairs, not proof of an actual harvest or 24/7 autonomy. No new planting, animal feeding, production or mission-completion action categories were enabled. Next: install the verified 3.44 APK, open the clear main farm and tap **Farm all**. If no job completes, return to **Last farm report → Copy report**; use **Show targets** to inspect detection and **Last harvest** plus in-game inventory after an actual gesture. Do not add more hypothetical labels instead of examining this evidence.

## 3.43 recovery checkpoint — 2 December 2026

Build subsequently confirmed successful in run 46843975414, artifact 15585469138. The paragraph below is the original source checkpoint.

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
