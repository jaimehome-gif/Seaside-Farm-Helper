# Crop-stage negative fixtures

These four small RGBA images support recognition regression tests. `FarmReplayTest`
composites them over grass and soil at 80%, 100% and 120% of the normalized reference
size, while retaining the real screenshot's trees and machine landmarks. The
compositions are **synthetic test scenes**, not observed gameplay transitions.

## Provenance

Source: the user's supplied Family Farm Seaside package, recovered as
`com.funplus.familyfarm`, version **10.1.200 (702)**. Source APK SHA-256:

`82a8236f07abbdb0ca7b1dd4469fe543c122baf03bde8465cd142897f26d4e06`

The resources have a standard ASTC header despite their `.png` archive names. They
were decoded with `texture2ddecoder` 1.0.6, converting its BGRA output into RGBA,
then reduced with Pillow bilinear resampling. Only these normalized test excerpts
are included here; the package and original textures remain outside the repository.

| Fixture | Source archive entry | Original size | Fixture size |
| --- | --- | --- | --- |
| `wheat-seeds.png` | `assets/localItemResources/3/3_0.png` | 103 × 99 | 24 × 23 |
| `wheat-sprouts.png` | `assets/localItemResources/3/3_1.png` | 103 × 99 | 24 × 23 |
| `wheat-green-ears.png` | `assets/localItemResources/3/3_2.png` | 103 × 99 | 24 × 23 |
| `soil.png` | `assets/localItemResources/1/soil_1.png` | 104 × 54 | 24 × 12 |

Names describe the visibly depicted seeds, sprouts and green ears. The paired
grain icon and later ear textures support visually identifying resource group 3
as wheat. Runtime state flags and numbered-stage semantics were not decoded.
The uncertain yellowing-ear stage is not used to assert a ready/not-ready boundary.

## Integrity

| Fixture | Source ASTC SHA-256 | Reduced PNG SHA-256 |
| --- | --- | --- |
| `wheat-seeds.png` | `718f9dc34eb604f7ddd31b5962f92eaade788ed6aab8ec1e592b5bde9cfaac88` | `90d82593826f2274cd187c6158886240904fef608fe340ec854b2352bb781295` |
| `wheat-sprouts.png` | `57d8f47f114a9e2d9b27e56f46f7f899479a0bee5eb837c6cee73fcb08d03ae0` | `e0c08f2aac1b16c2ac62843d15d11b2509ad5c64326ba11ce8bdb174212b0de8` |
| `wheat-green-ears.png` | `35c820421464df533fcdc909044fdd01a013ddfa24850c55ef0ef05f0fbdced5` | `e2b8b966f28806aff8044cb07f72d4aeb4c8f88d346a44f3af31d6edbadce799` |
| `soil.png` | `2b874053bc097f731a8164b9e6e5461b006bc26ae92a9f9239893b4260fb35f9` | `0840422a92a99c828f79edb5a166f85386db444ebac16868dbf1600561405c39` |

The test requires every composition to retain farm-scene recognition, reject a
ready wheat candidate, reject the old wheat box as currently ready, and reject the
fresh local pre-action check. These images do not enable planting, label an unknown
post-action frame as growing, or establish any inventory gain.
