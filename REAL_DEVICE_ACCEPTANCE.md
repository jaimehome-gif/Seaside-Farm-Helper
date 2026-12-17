# Seaside Farm Helper — real-device acceptance

**Version 3.54 (versionCode 69) is built, privately signed and verified.** Its Java 17/Android build and all automated checks passed on 17 December 2026. The exact artifact, retained-key signing, checksum and saved installer are recorded in WORK_HANDOVER.md. Physical installation and gameplay remain untested in this environment. Public CI artifacts are unsigned staging files, not Android installers.

## What changed

Ordinary Farm all now has one explicit foreground-assistance request with a fixed 24-hour ceiling. Approved trained jobs can repeat after confirmed visual change and independent readiness checks. A clean screen lock or departure from the game pauses the same ledger; a pending action or uncertain result needs review. Reboot/service recreation does not restart farming. The no-training visual route retains its five-gesture budget and attempted-target ledger.

The app exposes permission, actual service connection, active/waiting/paused status and STOP. Explicit remembered approval can include trained, stocked Plant, Feed and Restock jobs. Existing harvest/collect approvals are not widened. Due reminders remain visible if Android cannot submit their notification.

All earlier crop, OCR, delayed-tool, fallback-continuity, evidence and spending protections remain. Screenshots and recognition run locally. Real inventory and server progress cannot be established by synthetic image changes.

## Required device tests

1. **Install and retain data.** Install the signed 3.54 APK over 3.45–3.53, leaving Family Farm Seaside installed. Verify the displayed version, saved plans, learned views and profile selection. Older temporary-key APKs require the documented helper-only migration.
2. **Readiness and one-button start.** Test Android permission disabled, enabled but service disconnected, connected and game unavailable. The start button must reflect actual readiness. Start Farm all and verify it begins only after the game is foreground and unlocked. A second press while active must not reset progress or time. STOP must end intent immediately.
3. **Real first harvest.** On a clear ripe-wheat view, inspect targets and run Farm all. Verify any actual selection/tool drag, harvested plot and increased game inventory. A changed image alone does not count as inventory confirmation. Confirm no more than five gestures in the untrained visual route.
4. **Repeated approved jobs.** Train compatible ready and production states at the same plot, approve the required types, then verify at least two planted → growing → ripe → harvested → replanted cycles. Separately verify collect → feed → collect and collect → restock → collect using owned inputs. Check actual inventory and consumption. Contradictory matches, unchanged actions and ambiguous production must not repeat blindly.
5. **Approval migration.** Upgrade with an old harvest-only remembered approval; planting, feeding and restocking must remain unapproved. Explicitly enable a selected production type, then verify only that type joins the saved scope. Changing learned views, target positions, landmarks or farm profile invalidates it. Backup import must clear approval.
6. **Pause and interruptions.** Leave the game or lock the screen between jobs; no gestures may occur outside the game. Return unchanged and confirm the same deadline, history and budget continue after fresh checks. Leave during a pending action: the result must require review, with no automatic retry. Rotate, zoom or move the trained view and confirm fresh scene checks stop unsafe actions. Stop/recreate the Accessibility service and reboot the phone: no automatic farm restart.
7. **Long-run behavior.** Only after the preceding gates pass, run a supervised long-duration test and then a 24-hour foreground/unlocked trial with logs. Check battery/temperature, sustained frame-reading performance, actual inventory outcomes, idle waits, rate limiting, unchanged jobs, screen interruptions and final expiry. Test representative Android devices before claiming support for all users.
8. **Retained reminders.** Create a native reminder, block global notifications or the reminder channel before it is due, then reopen the helper. It must remain visible as overdue. Re-enable notifications and reopen; submission should remove its pending record. Verify future reminders survive app replacement/reboot and Settings-locked users cannot cancel them.

## Useful evidence

Export one **Last farm report → Export farm evidence** ZIP if assistance stalls, and state whether an actual gesture happened and inventory increased. Evidence stays local unless the user explicitly exports it. A single-image record cannot establish an action outcome; zero fresh images must not make an older report look current. Use **Observe (no taps)** while manually navigating unfamiliar planting, feeding or machine screens to capture real states for the next implementation.

Do not describe the app as fully autonomous, universally ready or 24/7 verified until the relevant device gates pass. Source/fixture tests and a successful APK build do not establish those physical results.
