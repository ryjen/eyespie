# Wayfinder visual contract

Status: implementation guidance for #285.

## Sources of truth

Eyespie has two complementary design inputs:

1. `docs/design/eyespie-app-mockups/` defines the **Wayfinder product language**: field-desk hierarchy, dossier-like panels, strong primary actions, compact status treatments, camera overlays, clue progression, and the travel-spy tone.
2. `docs/design/brand/` defines the **Micrantha Lens brand**: canonical mark and palette.

Where a generated mockup conflicts with authority, security, platform, accessibility, or lifecycle contracts, the corrections in the mockup README remain normative.

The design goal is recognizable visual conformance, not brittle pixel identity.

## Palette reconciliation

The Micrantha palette is the only app-level palette:

| Role | Brand token | Value | Use |
| --- | --- | --- | --- |
| App field | `field` | `#D9E3DF` | full-screen background / field canvas |
| Primary ink | `ink` | `#314956` | primary actions and strong text |
| Deep ink | `pupil` | `#263947` | high-contrast text / inverse surfaces |
| Accent | `petal-inner` | `#6F8CA8` | eyebrows, progress, selected emphasis |
| Soft accent | `petal` | `#829FC0` | outlines and secondary emphasis |
| Warm surface | `throat` | `#EEE7CD` | secondary containers / briefing emphasis |
| Reward accent | `iris` | `#B59C69` | restrained tertiary emphasis |
| Paper surface | `white` | `#F5F5F0` | dossier cards and readable content surfaces |

Semantic success remains a separate muted green role. Verification, local-mode, and clue-found state must not be represented by brand accent alone.

There must not be a second violet/default Material palette in the app runtime.

## Geometry and density

- Standard app content keeps platform safe drawing insets.
- Authoring capture/review destinations render the camera/still visual field edge-to-edge; their interactive chrome remains inside safe drawing insets.
- Primary vertical rhythm: 18–20 dp between major sections; 10–12 dp inside grouped content.
- Dossier/panel shape: large rounded rectangle, approximately 24 dp radius through `MaterialTheme.shapes.large`.
- Panel treatment: paper-like surface, low/no elevation, subtle brand-outline border.
- Action height: at least 54 dp.
- Primary action: filled deep-ink button.
- Secondary action: outlined button using the brand outline role.
- Play may use translucent dossier panels over the live preview. Authoring panels appear only after capture, over the captured still rather than over a live camera.

## Typography hierarchy

Use the existing accessible Material type scale, but apply a stable Eyespie hierarchy:

1. **Eyebrow** — uppercase, bold, tracked, accent color. Identifies mode or field context.
2. **Headline** — strong screen/case title.
3. **Body** — operational explanation or clue content.
4. **Status badge** — compact bounded state label; never rely on color alone.

Avoid turning every section heading into a generic Material headline. Eyebrow + content title is the canonical field-dossier pattern.

## Reusable primitives

`presentation/theme/WayfinderVisuals.kt` owns the current reusable treatment:

- `EyespiePanel`
- `EyespieEyebrow`
- `EyespieHeader`
- `EyespieSectionHeader`
- `EyespiePrimaryAction`
- `EyespieSecondaryAction`
- `EyespieTopBar`
- `EyespieStatusBadge`

Shared camera composition additionally uses `CameraLayout` for the live platform camera and `AuthoringCaptureLayout` for the route-local authoring capture/review transition.

These wrap Material rather than replacing it. Material remains responsible for interaction semantics, minimum target behavior, text scaling, and platform accessibility.

## Screen contract

### Onboarding

Treat each page as a field briefing: progress badge + Micrantha mark, illustration inside one paper dossier, eyebrow/title/body hierarchy, one dominant continue action, an icon-only back chevron and a separate Skip action.

### Field desk / Home

The home screen must read as a field desk rather than a generic settings/list screen:

- branded field heading + local agent identity;
- Local Mode and the profile/settings shortcut in the header;
- one Create action and Join from file before the library;
- Continue opens the first partially solved game in library order, without changing that order;
- a `YOUR GAMES` dossier section;
- game rows with visual target tile, progress and role badge;
- utility/help as secondary navigation.

### Create and clue authoring

Authoring is a two-phase camera surface:

1. **Capture:** the live camera is the full visual field with minimal back/context chrome and a camera-like shutter. No authoring fields are visible while the camera is live.
2. **Review:** after successful capture, the live camera leaves composition, the captured still becomes the visual field, and the authoring form animates into view in a translucent dossier panel. The user may `Retake target` or commit the reviewed capture.

Retake returns to the live camera without clearing draft text. Create Game commits with `Create game`; Clue Authoring commits with `Add clue`. Raw captured image data remains route-local/transient until commit and is never navigation or persisted presentation state.

### Game detail

Case title and progress lead. The first unresolved clue is the primary action, using its original number. Creator-only Add, Share and platform-specific Save precede the clue list. Empty and complete cases omit the next-clue action. Clues are dossier rows with target thumbnail/avatar, bounded status, and one obvious play/review action.

### Play

Keep the camera preview active while searching, checking a guess and retrying after a mismatch. Show the current clue and progress over the preview. Disable capture while checking and announce the result. A mismatch offers another try without restarting the camera.

After a match, remove the camera from the screen and release the capture session. Reopening a solved clue goes straight to its result without requesting camera access.

- **Clue found** shows saved progress and offers **Next clue**. Start a new preview when the next unsolved clue opens.
- **Case complete** shows the final count and offers a chevron-only return to the game. Keep the camera off.

All app-owned back/previous navigation uses the same icon-only chevron (mirrored for RTL) with a 48 dp touch target and an accessible destination label; no visible back text. This includes ordinary top bars, onboarding, camera/recovery and completion. Non-navigation actions retain their text.

Use text and a checkmark alongside the success color. Respect the system animation scale for a fresh match, skip the animation for restored progress and keep the next action available immediately.

### Profile / settings / help

Use field-kit cards with explicit eyebrows (`Agent identity`, `Data boundary`, `Field manual`, `Capture permission`) instead of a generic preference list. Do not fabricate permission toggles that are not backed by platform state.

## Accessibility and platform invariants

Visual conformance must preserve:

- safe drawing insets for controls, including authoring chrome while its camera/still field extends edge-to-edge;
- dynamic type / enlarged text with scrolling rather than clipping;
- semantic text/action labels used by screen interaction tests;
- camera permission recovery behavior;
- non-color status communication;
- route-scoped MVI and semantic navigation;
- local-authoritative security and privacy boundaries.

## Shared-framework boundary

The field-dossier visual language is Eyespie product identity and should remain in `ryjen/eyespie` for now. Bluebell may later receive generic accessibility/layout primitives only after another consumer demonstrates the same abstraction; do not move Eyespie brand or travel-spy policy into Bluebell prematurely.

MediaPipe remains below the presentation boundary. The capture/review change does not alter model ownership, embedding semantics, or runtime provenance; embedding still begins only when the creator commits the reviewed capture.

## Validation

Current interaction instrumentation must render screens under the canonical `EyespieTheme`; testing screens under bare `MaterialTheme` is insufficient because it bypasses the product palette and shapes.

Deterministic camera tests must verify the authoring phase boundary without invoking a physical camera: fields are absent from the live phase, appear after a synthetic capture callback, retake restores live capture, and the domain `TargetCaptured` intent is emitted only by the final commit action.

Visual-regression references should continue to cover representative Home, Onboarding, Game Detail, Play, and authoring camera/review states. Golden comparison should focus on hierarchy, spacing, palette roles and component geometry, with tolerances appropriate for platform text rasterization.