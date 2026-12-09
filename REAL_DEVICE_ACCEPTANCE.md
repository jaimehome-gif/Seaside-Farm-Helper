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

Use the verified signed **3.45** installer supplied with the release record. CI now uploads unsigned staging material; it is not an installer. A permanent identity starts with 3.45, pinned in `release-signing.json`. It differs from the previously delivered 3.43/3.44 debug certificates, so this migration cannot replace either installation in place. Export supported data from the old helper before replacing it; old exports omit learned visual samples and landmarks. Leave Family Farm Seaside itself installed. Exports created by 3.45 include validated learned samples, landmarks, item bindings and icons; restore still requires reviewing the layout and granting fresh consent. Reuse the same retained release key for later versions.

Open the clear main farm and tap **Farm all** once. This recognition entry is present in both simple and advanced panels; **Saved farm** is the separate recorded-position action. The helper may move its controls once if they cover an eligible crop, then rereads the screen before selecting an action. In 3.45 readiness uses the current frame, and each accepted local change becomes the reference for the next job. The session still requires two stationary landmarks and stops on uncertainty.

Return to the helper and open **Last farm report → Copy report** if no job completes; no PIN is needed to read/copy it. The report includes the installed version and separate timestamps/versions for the last status, screen read, farm session and comparable crop images. Capture/text/matching timings identify stalls. Post-tap reasons distinguish unchanged crops, scene movement, new soil, reduced fruit and unknown results. **Show targets** remains a read-only way to inspect missing or wrong candidate boxes. If a gesture was sent, review **Last harvest** and verify actual inventory change. Do not ask the user to repeat known setup or reinstall repeatedly without a reason.

## Work continuity
Read this and AGENTS.md/WORK_HANDOVER.md on build/android-v2. Use actual device evidence to decide the next change. Do not use speculative labels or synthetic tests as evidence of full autonomy.
