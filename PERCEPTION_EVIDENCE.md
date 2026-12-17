# Perception evidence — 3.46 development

Reviewed 9 December 2026, starting from 3.45 commit `6994d658`.

## Fresh local verification

`FarmObjects.recheck(pixels, width, height, reference, target)` builds integral RGB
sums for the new frame, then searches only near previously observed objects.
It checks the selected crop at the existing strict score, its readiness, two
separate stationary landmark kinds, and the existing farm-scene rule. Coordinates
may differ by at most three normalized pixels and dimensions by at most one.
The result carries the new pixels and matched boxes for the immediate before-tap
baseline. Cancellation is checked while preparing the image and during searches.

The full scanner and its scores, five scales and candidate caps are unchanged.
The local search retains the strongest scale before checking its dimensions;
restricting the search to the old size could hide evidence of a zoom change.
A suspected competing-scale false rejection was not reproduced among 1,331
uniform RGB changes of the real fixture, so no scale relaxation was made.

Freshness, foreground, rotation, modal OCR and gesture authorization remain caller
checks. Local image matches cannot prove that a small unrelated dialog is absent
elsewhere on the screen. Occluding and dimming panel tests establish only those
particular negative cases.

The service's pre-harvest read runs OCR on the new screenshot and uses the local
check in place of the global object scan. It records elapsed time immediately
before requesting that screenshot. Immediately before dispatch, the service
requires its age to be at most 5,000 ms, along with the existing foreground,
rotation, screen classification, warning and overlay checks. An old read cannot
become fresh by restarting the image matcher. The later outcome read remains
separate, and the checked pre-tap pixels supply the before image.

## Real screenshot replay

The two original user photos were reread in full and normalized to 480 × 221 with
Java bilinear rendering. They were not padded with a black frame for this check.
The full images remain outside the repository; the existing cropped scenery is
retained in the automated replay suite.

| Photo | SHA-256 | Observation |
| --- | --- | --- |
| `99903.jpg` | `67e11abc49d9a5a0c4f110ab561c9fd36fc1a635892c437e8abb78e2bc9434e7` | All seven reference kinds matched; wheat, pear, apple and grape passed readiness and fresh local recheck. |
| `99891.jpg` | `8a7fafddf5388b11951465a4577e1d985bc84c772a1d8c90fe1e39ceb6a9f961` | Clarity passed; no farm-object reference matched and the farm scene was rejected. |

In the first photo, the wheat match is `(282,123)` with size `24 × 23` and RGB
error 817. This reproduces the reference location from the supplied scene; it is
not an independent post-harvest capture. No gesture or inventory change was
observed by running these offline checks.

## Timing measurement

On the development host under Temurin JDK 17, after five warm-up iterations, the
median of nine runs on the existing cropped farm fixture was:

| Operation | Median |
| --- | ---: |
| Full `FarmObjects.inspect` | 142.356 ms |
| Local `FarmObjects.recheck` | 1.027 ms |

The local image operation was about 139 times faster in this host measurement.
This excludes screenshot acquisition, OCR, Android scheduling and gesture time.
It is not a phone latency measurement or a guarantee that the entire read meets
the caller's frame-age limit.

## Regression coverage and remaining proof

The replay and pure-Java suites cover actual current pixels, independent buffer
ownership, small allowed coordinate changes, a larger crop at the same centre,
view shifts, coast scenery, missing or mismatched frames, covered/dimmed crops,
missing landmarks, another tree of the target's kind as a separate landmark,
retention of three scene object kinds, and cancellation. A locally verified frame
is also used as the before image in the existing synthetic wheat-to-soil outcome
test.

The game-authored seed, sprout and green-ear excerpts add nine composed negative
scenes across the existing scale range. Their origins and limitations are recorded
in `tests/fixtures/crop-stages/README.md`. This is additional test evidence; no new
growing-state classifier or planting action follows from those compositions.

The positive wheat-to-soil and fruit-reduction transitions remain synthetic. A
physical-phone harvest with an inventory increase, an independent seed-selection
screen, and a complete harvest/plant/harvest sequence still require direct evidence.
