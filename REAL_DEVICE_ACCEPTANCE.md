# Recovery acceptance criteria

The application is not considered autonomous just because compilation, parser tests or image replay succeeds.

## Current limitations
- Android reports very few accessible controls in the actual game. Semantic labels are not a reliable foundation.
- Seven screenshot-derived object templates, not a generalized game perception system.
- Real screen captures used for replay are same reference scene or negative scenery; no independently verified before/after game inventory examples.
- Visual actions are experimental harvests only (wheat, apple, pear, grape); other objects and rewards are largely read-only. No reliable end-to-end planting, feeding, production, or mission completion.
- Existing cap: five visual taps, three-minute foreground session. Retain safety protections until action verification is demonstrated.

## Release gates
1. Real phone: screenshot read, detect candidate, show rejection reasons or eligible job count.
2. One harvest: user starts Farm all, actual dispatch, original plot changes, inventory increases. Record APK version, diagnostic and cropped before/after pair.
3. Repeat on multiple crops and camera positions, including no-ready-crop and modal negatives. STOP must cancel pending actions. No purchase or RC spending.
4. Demonstrate a full harvest/replant/harvest cycle using verified owned seeds or legitimate in-game purchase manually approved by user. Verify resource changes.
5. Demonstrate animal feeding, product collection and production separately with real before/after frames, then a complete mission and earned reward collection.
6. Only after these pass, expand repeated foreground operation. Report device acceptance separately from CI.

## Next user test

Use the **verified signed 3.50 APK** from the new handover release record. It has the same release certificate as 3.45–3.49 and increased version code 65; an actual phone update over those builds remains untested. The public GitHub CI ZIP is deliberately unsigned and is not an installer. It has the retained 3.45+ certificate and version code 64; in-place installation over 3.45–3.48 should be accepted but is not physically tested. Public CI artifacts are unsigned and noninstallable. Start Farm all once on a ripe wheat plot, check whether a single tool-shaped drag occurs, verify actual inventory and export the evidence ZIP if the crop does not change. Never assume an inferred tool is the real sickle until the game confirms an outcome. It uses the same pinned certificate as 3.45, 3.46 and 3.47 and a higher version code, so those versions should support an in-place Android update; this has not yet been tried on the actual phone. The public GitHub CI artifact is **unsigned** and not an installer. The previously delivered 3.43/3.44 temporary-key installers require the older migration procedure documented in `RELEASE_SIGNING.md`; do not uninstall Family Farm Seaside.

Open the clear main farm and tap **Farm all** once. If an old saved layout no longer matches, 3.48 uses its no-training farm recognition for ordinary Farm all rather than stopping. To capture missing seed, cow or machine screens without guessing actions, tap **Observe** on the game overlay, navigate in the game yourself, then export the last local farm-evidence pair after the read-only session. Mission/coin approval never silently switches to other farming work. Existing approved trained routines use the new fair two-minute queue. Otherwise this starts no-training recognition and experimental visual harvesting. A selected graphical crop gets a new local image check plus fresh OCR before its tap, and a newer outcome read afterwards. Trained jobs use separate ready-state checks and do not repeat an attempted job. The helper stops if the view changes or verification is unavailable. The new 3.49 wheat-only two-stage action may recognise a single stable new harvest-tool icon after a crop-selection tap, then attempt one carefully checked drag; otherwise it stops and exports the evidence. This remains experimental until actual harvested inventory is observed. Farm all now keeps scanning with bounded delays for the remainder of its three-minute foreground session after empty reads or visually changed harvests. Trained actions require two separate stable outcome screenshots and still do not prove inventory gain. Check the game's inventory for actual progress.

Return to **Last farm report → Export farm evidence** and attach that ZIP when available. It contains the actual capture pair and the report saved with it, with source version, times and geometry. A session with no gestures can retain two successful reads explicitly marked `NO_ACTION_SENT`; this helps diagnose a blocker without pretending an action occurred. No PIN is required to read/copy/export diagnostics, and no automatic upload occurs. **Copy report** remains available when an image pair could not be saved; any save error is included. **Show targets** remains read-only, and **Last harvest** shows the compact crop comparison after a comparable visual tap.

A useful device report states whether the inventory changed, which job stopped, and includes this one exported ZIP. Do not ask for repeated reinstallation or re-training without a concrete reason. Later implementation should follow actual ready, empty, growing and seed-menu states from the phone rather than invented labels or coordinates.

## Work continuity
Read this and AGENTS.md/WORK_HANDOVER.md on build/android-v2. Use actual device evidence to decide the next change. Do not use speculative labels or synthetic tests as evidence of full autonomy.
