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
Open the main farm, tap Show targets first (no taps) and capture the boxes if wrong or absent. Then tap Farm all once. Capture the final status (tap status to expand). If a tap was sent, review Last automation diagnostic → Last harvest and verify inventory. Do not ask user to repeat known setup or reinstall repeatedly without a reason.

## Work continuity
Read this and AGENTS.md/WORK_HANDOVER.md on build/android-v2. Use actual device evidence to decide the next change. Do not use speculative labels or synthetic tests as evidence of full autonomy.
