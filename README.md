# Seaside Farm Helper

## Current build: 3.53

The signed 3.53 installer is recorded in [WORK_HANDOVER.md](WORK_HANDOVER.md). Its Java 17/Android build and automated checks passed on 16 December 2026. This update repairs repeated fallback to an outdated saved farm layout, uses the latest settled images for the experimental wheat-tool check, and provides clearly labelled single-image reports for early no-action stops. Older saved evidence stays available with a previous-session label.

Actual phone installation, inventory gain and complete unattended farming cycles still need [device acceptance](REAL_DEVICE_ACCEPTANCE.md). Use the signed installer in the release record; GitHub's unsigned staging artifact is not an installable release.

Unofficial Android companion for Family Farm Seaside. Offline planner and optional visible, user-recorded tap sequences. No root, game modification, network permissions or account access. External automation may violate game rules. Never record purchase buttons. Disable the Accessibility service when not needed.

Install the verified signed release APK supplied with the release record. Starting with 3.45, GitHub Actions artifacts are **unsigned staging builds**, which must be signed with the retained release identity before installation; see [RELEASE_SIGNING.md](RELEASE_SIGNING.md). Local debug APKs use a different development identity. Android 8 or later supports the planner; screenshot-based farm assistance requires Android 11 or later. Install the helper separately from the game. Timers sound only while the planner is active.

Existing 3.43/3.44 CI APKs used different temporary debug certificates, so moving to the stable 3.45 identity requires replacing the helper installation. Export the old helper's supported data first and leave Family Farm Seaside installed. Old backups omit learned image samples; backups created in 3.45 also preserve validated learned layouts and icon examples. Review restored layouts in their original orientation before enabling tap controls.


## Automation in 3.46

The trained AUTO queue retains separate Harvest, Collect, Plant, Feed and Restock jobs at the same place, rotates fairly between enabled types, and waits for unfinished jobs within the selected two- or five-minute session. It checks current OCR, two learned landmarks and the target before every attempt. An attempted job is never retried in the same session, contradictory learned phases stop the run, and an unconfirmed production result requires reviewing the game. Ordinary approved Farm all has a two-minute/50-attempt ceiling; advanced AUTO has a 75-attempt ceiling. Production must already have been explicitly enabled and trained.

The existing no-training visual harvest path now checks the selected crop and its landmarks locally on a fresh screenshot immediately before tapping. The five-tap and three-minute limits remain. Gesture callbacks and session expiry have independent timeouts, and STOP cancels pending work. Game progress still needs confirmation in the inventory.

After a comparable farm action, or a no-action session with two successful reads, **Last farm report → Export farm evidence** saves the latest game images, outcome and matching report in a ZIP. It preserves the version and timing of the original capture. Nothing is uploaded automatically; **Clear saved images** removes local pictures and cancels older queued saves. See [the evidence format](EVIDENCE_FORMAT.md), [perception replay results](PERCEPTION_EVIDENCE.md) and [actual device acceptance](REAL_DEVICE_ACCEPTANCE.md).

3.46 uses the same retained signing identity as 3.45 and a higher Android version code. Install the signed release over 3.45. The older temporary-key migration note above applies only to those older installations.
