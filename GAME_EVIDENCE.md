# Game asset evidence and automation boundaries

Reviewed 9 December 2026. These observations come from the user's exported game APK and its readable resources. **Game-authored artwork is not an observed before/after gameplay transition.** No game requests were sent, balances changed, or encoded game scripts decoded.

## Source and provenance

| Field | Value |
|---|---|
| Package | `com.funplus.familyfarm` |
| Version | `10.1.200` |
| Version code | `702` |
| Recovered file | `base.apk`, recovered from the complete first entry of the truncated exported APK ZIP |
| APK SHA-256 | `82a8236f07abbdb0ca7b1dd4469fe543c122baf03bde8465cd142897f26d4e06` |
| Source integrity checks | Inner ZIP CRC checks passed; APK v2/v3 signatures verified during recovery |

The APK contains readable English localization at `assets/loc/en.lproj/Localizable.strings`, XML property-list atlases, XML CCB layouts and binary CCBuilder layouts with readable resource names. The 3,326 `.lua` files use an `FFSZ` wrapper and were left untouched. There are 1,203 files named `.png`, but the extension does not establish their encoding; only 251 have the ordinary PNG signature.

The textures used below have the standard ASTC signature `13 AB A1 5C`, 6×6 blocks and the normal 16-byte ASTC header. They were decoded with `texture2ddecoder` 1.0.6 and converted from the decoder's BGRA bytes to RGBA PNGs. This is texture decompression, not game-code decryption. Format references: [Arm ASTC file format](https://github.com/ARM-software/astc-encoder/blob/main/Docs/FileFormat.md) and [decoder API](https://github.com/K0lb3/texture2ddecoder).

The APK, extracted resources, decoded sprites and contact sheets remain outside this repository. Their local research directory is `evidence346` beside the repository. `crop-stage-provenance.json` there records each original texture hash, decoded PNG hash, dimensions and archive path. Do not add the APK or complete sprite atlases to Git.

## Crop appearances actually present in the APK

All paths below are relative to the APK. Names and numerical order are preserved exactly. Appearance descriptions are visual observations; the game code's readiness flags, timing and transition rules were not recovered.

| Resource | Visible appearance | What it can establish |
|---|---|---|
| `assets/localItemResources/1/soil_1.png`, `soil_2.png` | Two bare, ridged soil plots with grass borders; 104×54 pixels | Real empty-looking soil references. They do not establish seed ownership or authorize planting. |
| `assets/localItemResources/3/3_0.png` | Scattered wheat-like seeds | A real game-authored early appearance, useful as a non-ripe negative. |
| `assets/localItemResources/3/3_1.png` | Thin green shoots | A real sprout appearance, useful as a non-ripe negative. |
| `assets/localItemResources/3/3_2.png` | Green stems and green ears | A clearly non-golden wheat appearance, useful as a non-ripe negative. |
| `assets/localItemResources/3/3_3.png` | Green leaves with yellowing ears | An intermediate-looking variant. Do not infer its runtime readiness from its filename. |
| `assets/localItemResources/3/3_4.png` | Golden wheat ears and golden stalks | A ripe-looking wheat candidate. Live matching and action outcomes still need verification. |
| `assets/localItemResources/3/16.png` | A wheat-ear product icon | Supports the visual identification of item directory `3` as wheat and product `16` as wheat. |
| `assets/localItemResources/2/2_0.png` through `2_4.png`, with `2/14.png` | Sprouts, flowering tomato foliage, green/yellow fruit, then red tomatoes; paired tomato product icon | Authored tomato appearance variants. No new tomato action is justified merely by their presence. |
| `assets/localItemResources/9/9_0.png` through `9_4.png`, with `9/13.png` | Seeds, small green shoots, taller green plants, then two increasingly yellow corn-ear variants; paired corn icon | Strong early-state negatives and possible later corn recognition references. Exact readiness boundaries remain unproven. |
| `assets/localItemResources/4/4_0.png` through `4_5.png`, with `4/15.png` | Seeds, leafy clover, dense foliage, and flowering variants; paired pink-flowered clover icon | Authored clover variants. The extra final variant is not enough to establish its gameplay meaning. |

Each wheat stage texture is 103×99 pixels and retains transparent space. Do not trim, place or scale it arbitrarily and then describe the result as an actual screen capture. Tests composing these sprites over soil or scenery must be labelled **composed-asset tests**. Early wheat appearances are stronger negative evidence than assigning an unverified meaning to the last two stage numbers.

Selected original ASTC hashes:

| Resource | SHA-256 |
|---|---|
| `1/soil_1.png` | `2b874053bc097f731a8164b9e6e5461b006bc26ae92a9f9239893b4260fb35f9` |
| `1/soil_2.png` | `9c036c909f831714d2d2da577ad4087bbcd456bfb76c7d8942b3033d6d1e4120` |
| `3/3_0.png` | `718f9dc34eb604f7ddd31b5962f92eaade788ed6aab8ec1e592b5bde9cfaac88` |
| `3/3_1.png` | `57d8f47f114a9e2d9b27e56f46f7f899479a0bee5eb837c6cee73fcb08d03ae0` |
| `3/3_2.png` | `35c820421464df533fcdc909044fdd01a013ddfa24850c55ef0ef05f0fbdced5` |
| `3/3_3.png` | `bdb71ee6294fec33077ff4397cf8d3aba63abc4a191f632b3507b5cdbb57d180` |
| `3/3_4.png` | `61b89a949fdd642e6e9762968a5d1465b45b2d732582ca00f7e8c6b0e409731a` |

## Animals and machines: input/output evidence

The following frame names occur in the matching `.plist` atlases under `assets/localItemResources/<item>/`. Decoded images visually agree with the input and output products. These are resource associations, not proof that a particular point on a current device is safe to tap.

| Item directory | Visible structure | Input frames | Output frame |
|---|---|---|---|
| `5` | Cow, trough and output platform | `5_input0_15_0.png` through `_2.png`: clover | `5_output_17.png`: milk can |
| `6` | Dutch Mill | `6_input0_16_0.png` through `_2.png`: wheat | `6_output_18.png`: flour |
| `10` | Cheese-making machine | `10_input0_17_0.png` through `_2.png`: milk in the input vessel | `10_output_20.png`: cheese |
| `11` | Chickens and nest | `11_input0_13_0.png` through `_2.png`: corn feed | `11_output_21.png`: egg |

Input/output ground and highlighted-outline frames are also present. An output icon can appear in other UI contexts; recognizing milk, flour, cheese or an egg alone does not establish that a collectible product exists on the farm. Its association with the corresponding structure, current scene and independent fresh read must be verified first. Atlas input variants do not independently prove quantity, remaining capacity or sufficient inventory.

The English localization supplies additional, specific support:

- `guide_step_add_material` instructs feeding a hungry cow Clover.
- `guide_step_add_milk` associates adding Milk with making Cheddar Cheese.
- `guide_step_add_wheat1` identifies the Dutch Mill as receiving Wheat; `guide_step_add_wheat2` says it can hold three bags and requests two more taps.
- `guide_step_collect_flour` describes a ready flour sack and collection.
- `guide_produce_honey_tip` says bees use ripe Clover automatically. Harvesting every clover is therefore not automatically the best plan for honey production.

These are actual bundled instructions. They are not accessibility labels, evidence that every machine uses a single tap, or authorization to repeat an unconfirmed action.

## Planting and paid-control boundaries

`assets/android/SeedShop.ccbi` references `SeedShop.plist`, `sellSeed.plist`, `planting_button.png`, `planting_whiteback.png`, search controls and a store-close icon. The `SeedShop` atlas mostly contains awnings, coloured tabs and arrows. Those shared decorative pieces are weak evidence for a specific enabled seed choice. `assets/android/panelui_plant.ccbi` references `soilstatusui.plist` and `panelui_plant.png`. Neither provides established device-screen coordinates, selected seed identity, ownership, price or an observed planted result.

The readable `BatchProductionSetup.ccb` defines a selection panel and slider. Its localization explicitly includes `OP Cost:`, materials required, insufficient-material messages and an extra-OP immediate-production prompt. The automatic-production tutorial also says automatic production costs OP. `production_paopao.ccbi` references `menuItemQuicken` and `panelui_quicken.png`. Cropinator localization describes gasoline consumption. **A generic Start, Sow, Produce or speed-up control must not be treated as a free, already-stocked action.**

No seed-selection coordinates, planting gestures, input quantities or production completion states were inferred from layout design positions. No new purchase, speed-up or automatic spending route is supported by this evidence.

## Immediate implementation value and remaining gate

1. Use authored seeds, sprouts and green wheat as explicit negatives against the existing ready-wheat detector; retain original-screenshot replay as a separate test category.
2. Keep the independent local pre-tap check and compare an actual after-image of the same target. Texture presence and any arbitrary colour change must not be reported as successful planting, feeding, production or inventory gain.
3. Preserve different trained actions at the same location, but require a fresh match to each action's own prerequisite. Simultaneous incompatible matches are ambiguous; do not tap either state. Wait only for never-attempted candidates within the existing fixed foreground deadline and attempt budget.
4. Use the local evidence export to collect real full-frame before/after examples, target coordinates, version, request times and typed outcomes. Those observations can establish actual scale/placement and distinguish product collection from UI-only changes.

A live seed-choice screen, a verified seed/resource change, an observed growing plot, and a full harvest/plant/harvest cycle are still missing. Animal feeding, machine restocking and product collection need independent real before/after validation before expanding repeat behaviour. See `REAL_DEVICE_ACCEPTANCE.md`.

## December 12: harvest controls and automation costs (research update)

The farming guide describes a two-step **sickle** sequence: select an already ripe crop, then drag the revealed sickle to harvest it. The exported game base APK has `assets/android/panelui_sickle.ccbi` whose resource names point to `soilstatusui.plist / panelui_-sickle.png`; that frame is 93×106 in the original packed ASTC texture. The helper must not infer that the first selection tap collected anything. Reference: https://family-farm-seaside.fandom.com/wiki/Crops

The official Century Games support article confirms the native game automation takes **one OP for each ingredient added and each finished product taken out**, works only with the game open, and stops if supplies or OP are exhausted. Batch production similarly requires OP. The current helper does not activate those in-game paid-resource systems by itself. Reference: https://centurygames.helpshift.com/hc/en/3-family-farm-seaside/faq/1224-automation-and-op/ and https://centurygames.helpshift.com/hc/en/3-family-farm-seaside/faq/1238-batch-production/

The source-level 3.49 tool locator tests are synthetic appearances, not decoded sickle pixels or a witnessed game gesture. Before treating the harvest drag as reliable, verify one live wheat plot moves to bare soil and the inventory count rises. If it does not, stop on the unknown state and use the versioned evidence export to ground the next repair.
