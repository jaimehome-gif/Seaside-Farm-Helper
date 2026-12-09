# Seaside Farm Helper

Unofficial Android companion for Family Farm Seaside. Offline planner and optional visible, user-recorded tap sequences. No root, game modification, network permissions or account access. External automation may violate game rules. Never record purchase buttons. Disable the Accessibility service when not needed.

Install the verified signed release APK supplied with the release record. Starting with 3.45, GitHub Actions artifacts are **unsigned staging builds**, which must be signed with the retained release identity before installation; see [RELEASE_SIGNING.md](RELEASE_SIGNING.md). Local debug APKs use a different development identity. Android 8 or later supports the planner; screenshot-based farm assistance requires Android 11 or later. Install the helper separately from the game. Timers sound only while the planner is active.

Existing 3.43/3.44 CI APKs used different temporary debug certificates, so moving to the stable 3.45 identity requires replacing the helper installation. Export the old helper's supported data first and leave Family Farm Seaside installed. Old backups omit learned image samples; backups created in 3.45 also preserve validated learned layouts and icon examples. Review restored layouts in their original orientation before enabling tap controls.
