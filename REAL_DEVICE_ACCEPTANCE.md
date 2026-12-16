# Seaside Farm Helper — real-device acceptance

**Version 3.53 (versionCode 68) is built, privately signed and verified.** Its 16 December 2026 Java 17/Android CI passed. The exact artifact was signed and verified using official Android build-tools 35 and the retained release certificate; see WORK_HANDOVER.md for source, checksum and saved installer. Physical installation and gameplay remain untested. Public CI artifacts are **unsigned staging files, not Android installers**.

## Safety and existing behaviour

The helper requires Android 11+, the user's explicit Accessibility permission and Family Farm Seaside in the foreground. STOP, no Internet permission, saved profiles, backups, spending protections, screen/rotation checks and time-bounded sessions remain.

The new no-training `Farm all` recognises ripe wheat/apple/pear/grape candidates from the supplied user farm photo. After a crop selection tap, wheat may present a sickle-style tool; the optional drag remains experimental and is allowed only if one stable new tool-like control and the ripe wheat are verified by separate screenshots and multiple landmarks. **3.51 and later count the selection tap and tool drag separately** against the same five-gesture foreground limit. It also permits a strict graphical farm recognition fallback when OCR finds no text, but it suppresses semantic/paid actions in that mode. Learned trained production/feeding jobs retain their separate existing approval and verification path.

3.52 also requires OCR verification at both labelled-action selection and the final independent read. If text is lost, the pending labelled click is cancelled; if text is lost after the click, the result is unverified and is not counted as a changed control. The visual crop path retains its separate confirmation and gesture limit.

3.53 uses the latest two settled post-action images for the existing optional wheat-tool check, including a tool that settles only after the first image. A saved-layout fallback must continue the current foreground watch and must not repeatedly reopen the same rejected saved routine. Early stops with one successfully captured game view can export a clearly labelled single-frame no-action record.

## Required device tests

1. Install the **signed 3.53 APK** over an existing 3.45–3.52 installation, leaving Family Farm Seaside installed (3.43/3.44 debug-signed helper builds require the documented helper-only migration). Confirm version and check that saved routines survive.
2. Open the clear main farm, grant the Android screen-reader permission as required, and use **Read screen** or **Show targets**. Verify the correct crop/landmark locations, including a farm view without readable OCR text.
3. Tap **Farm all** once. Verify an actual crop selection, any recognised tool drag, that the original plot becomes harvested, and that the **actual game inventory increases**. A visual change alone does not count as inventory confirmation. Verify STOP cancels work immediately and no unapproved purchases occur.
4. Repeat in varied farm/zoom positions and no-ready-crop, modal, inventory, seed shop and Android-window-loss negatives. Inspect budget diagnostics: no more than **five actual visual farming gestures** total.
5. Verify one complete planted → growing → ripe → harvested → replanted cycle with owned seeds/legitimate manually approved costs, then real animal feeding, machine input/output, mission fulfilment and earned reward collection. There is no evidence of this end-to-end behaviour yet.

## Evidence for the next implementation

The simplest useful report is one 3.53 **Last farm report → Export farm evidence** ZIP, plus whether wheat actually entered inventory. The record is local and only exported at user request. A single-frame no-action report documents an early stop only; it cannot establish an action result. If the latest session captured no usable game image, the UI must not describe an earlier record as evidence from that session. Use **Observe (no taps)** while manually navigating seed, animal and machine screens to capture the corresponding screen states. Neither the original APK graphics nor synthetic tests can prove an actual in-game state transition.

Do not describe this Android helper as fully autonomous or 24/7 verified until the device acceptance gates have been passed. Preserve existing features and save compatibility in subsequent commits. The authoritative code handover is WORK_HANDOVER.md on branch `build/android-v2`.
