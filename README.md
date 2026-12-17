# Seaside Farm Helper

## Current build: 3.54

The signed **3.54** installer passed its Java 17/Android build, automated checks, retained-key signing and final verification on **17 December 2026**. It adds sustained foreground assistance, repeated approved trained jobs, pause/resume, visible service readiness and retained overdue reminders. The release record, checksum and saved installer are in [WORK_HANDOVER.md](WORK_HANDOVER.md).

Actual phone installation, inventory gain, complete crop/animal/production cycles and 24-hour device operation still need [device acceptance](REAL_DEVICE_ACCEPTANCE.md). Automated tests establish code behavior, not real game rewards or universal compatibility.

Unofficial Android companion for Family Farm Seaside. The helper works locally, without an INTERNET permission, account access, root or game modification. Android 8+ supports its planner and reminders; Android 11+ is required for screenshot-based farm assistance. Android Accessibility permission must be enabled manually.

## Start Farm all

The home screen reports whether the game is installed, the Android permission is enabled, and the service is actually connected. **Start Farm all** queues a user-requested start and opens the game. **Return to farm** continues an already-active request without replacing its session. **STOP** is available without unlocking Settings.

A normal Farm all request can watch the visible, unlocked game for up to **24 hours**. It slows its read-only checks when there is nothing ready. Leaving the game or locking the screen pauses a clean session. Returning to the same view requires fresh checks and retains the original deadline, action history and approved jobs. An interrupted action, uncertain result, changed layout, service loss or exhausted budget requires review. The helper does not start farming automatically after boot or service recreation, and it does not keep the separately running game awake.

### Repeating trained jobs

Record and learn Harvest, Collect and any desired already-stocked single-tap Plant, Feed or Restock jobs. Train two distinct farm landmarks. In **Farm setup**, approve the desired farm and production types, and optionally select **Remember these approved jobs on this farm**.

The remembered permission binds the exact farm, saved layout, learned images, landmarks and selected production types. Old remembered harvest/collect approvals remain harvest/collect only. Changed layouts require fresh approval; restoring a backup clears remembered approval.

For each attempt the helper checks the foreground game, display, landmarks, OCR warnings, target and overlay. It requires an independent pre-action screenshot. A job can be attempted again only after the previous action has two consistent changed post-action images and two later independent readiness images. A final independent check is still required before the next tap. Unchanged harvesting/collection is blocked for the remainder of that session; unconfirmed production or unavailable verification ends assistance for review. Visual change is not inventory confirmation.

The recurring queue permits up to **5,000 attempted gestures in one duty session**, with at most **75 attempts in any five-minute window**. Reaching the rolling limit waits; it does not erase attempts. The legacy advanced AUTO control remains a separate two- or five-minute, one-attempt-per-job tool with its existing 75-attempt cap.

### Farming without a saved layout

The existing visual route can inspect ripe wheat, apple, pear and grape candidates and wait longer for a recognisable ready farm. It keeps its **five actual gesture limit**, attempted-target history and existing independent crop/landmark checks. The optional wheat sickle drag remains experimental. It does not invent planting, feeding, menu navigation or ingredient purchases from unfamiliar screens. When its limited evidence or action budget runs out, it asks for review.

## Reminders, reports and data

Native reminders use Android notifications; delivery may be delayed by Android. A due reminder stays saved when notifications are disabled, its channel is blocked, permission is absent or submission fails. The helper shows overdue reminders and retries delivery when reopened. Planner-page timers remain local to the active planner. Neither type launches background gameplay.

**Last farm report → Export farm evidence** saves local evidence only at the user's request. A single-image report documents an early stop; paired images can document a visual comparison. Reports retain the original version and timing, and older records are labelled as previous-session evidence. **Clear saved images** removes local pictures and cancels older queued saves. See [the evidence format](EVIDENCE_FORMAT.md), [perception replay results](PERCEPTION_EVIDENCE.md) and [actual device acceptance](REAL_DEVICE_ACCEPTANCE.md).

Install the verified signed release APK supplied with the release record. GitHub Actions artifacts are **unsigned staging builds**, not installers; see [RELEASE_SIGNING.md](RELEASE_SIGNING.md). The retained release identity supports updates over 3.45–3.53 without replacing helper data, subject to actual device acceptance. The old 3.43/3.44 CI APKs used different temporary certificates and require the documented helper-only migration. Export supported helper data first and leave Family Farm Seaside installed. Backup import never imports PINs, remembered approval or active assistance intent.
