# Local farm evidence format

`EvidenceBundle` packages exactly one locally retained before/after image pair. For a session with no gestures, the pair can instead be its first and last successful reads, explicitly marked `NO_ACTION_SENT` with action `Observe farm (no gesture)` and a full-image target rectangle. Such a pair is rejection evidence, not a claimed game action or transition. It does not take screenshots, read arbitrary files, retain a history, choose an export destination or send data. The Android caller supplies app-generated PNG bytes and writes only after the user chooses to export.

The ZIP has four fixed entries:

| Entry | Contents |
| --- | --- |
| `manifest.json` | Format `seaside-farm-evidence`, schema version 1; source app version; export time; attempted action and observed outcome; crop rectangle; image times, geometry, byte counts and SHA-256 hashes. |
| `report.txt` | The UTF-8 report associated with this pair, including available timing and decision diagnostics. |
| `before.png` | The retained image used immediately before the attempted action. |
| `after.png` | The later retained image used to inspect the outcome. |

Each image has `captureRequestedAtEpochMillis` for human-readable chronology and `captureRequestedAtElapsedMillis` for ordering within the same device boot. Both should be recorded when requesting the screenshot, before its delivery or analysis. A corrected wall clock may move backwards; the monotonic after time must be strictly later than the before time. The same captured frame cannot stand in for both sides of an action.

`sourceDisplay` records the original screen width, height and Android rotation value (0–3). `image` records the actual retained PNG dimensions. `target.coordinates` is explicitly `before.png`; its integer rectangle uses those retained image coordinates. A normalized image is not interchangeable with source screen pixels.

Persist the source app version, geometry, capture times, outcome and associated report with the pair. Do not substitute the latest unrelated read or the currently installed version when exporting older evidence. The export timestamp is separate.

`FarmEvidenceStore` retains one logical record in the app's private files directory using Android `AtomicFile`. `EvidenceRecord` puts all metadata, both PNGs and the report in a bounded binary record with a SHA-256 integrity trailer; saved bytes are checked after the atomic commit. There is no independent metadata file that could describe a different image pair. Loading validates the complete record and stops at 5 MiB. The current manifest disables Android app backup.

Store writes, clears and export snapshot reads are synchronized. An explicit export loads an immutable snapshot and releases the private-file lock before writing to the user-selected destination. A slow file provider cannot block future local saves or clears; clearing local evidence does not retract an export already requested. Later exports use the newly retained pair, if any. No accumulated image history is retained.

The service snapshots `FarmEvidenceStore.generation()` before queuing a save and supplies it to the overload with `expectedGeneration`. Clear advances this process-local epoch before deleting the record. An old queued save returns `false` without recreating cleared images; a new capture after the clear can be saved normally. The generation is checked again after encoding to cover a clear during preparation. The UI's `exists` call checks presence only; explicit export performs full bounded decoding and integrity validation.

The helper rejects missing pairs, reversed monotonic order, out-of-image targets, invalid Unicode, damaged PNG chunks and oversized inputs before writing destination bytes. Limits are 2 MiB per PNG, 2,000,000 pixels per image, 2,048 pixels per dimension, 64 KiB for the UTF-8 report and 5 MiB for the entire ZIP. Image chunk lengths, checksums, header format and ending are checked; PNGs must come from the app's own bitmap encoder. Entry names never come from metadata. The caller retains ownership of its output stream and handles a cancelled or failed destination write.

An image change is appearance evidence. The archive alone does not establish an inventory gain, paid currency balance, successful planting, completed mission or server reward. Capture and action controls still belong to the foreground game service: STOP, current game window, display geometry, fresh-frame age, scene/target checks and spending restrictions must remain independent of this exporter.
