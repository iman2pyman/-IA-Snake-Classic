# IA Snake Classic

An offline Android game recreating the simple monochrome LCD mood and controls of the Nokia 1100 Snake experience.

## Current implementation
- Monochrome green LCD-style playfield with a dot-matrix texture.
- Snake movement by swipe and on-screen directional controls.
- External keyboard support: arrow keys or 2/4/6/8; Space/Enter toggles pause.
- Nine selectable speed levels.
- Six playfield choices: no maze plus five obstacle layouts.
- Score and locally saved best score.
- Timed bonus food and collision handling.
- Nokia-inspired monochrome menu and control styling.

## Fidelity and known limitations
This is an evolving recreation, not yet a verified frame-for-frame copy of the original Nokia 1100 game. The five maze layouts are currently hand-authored approximations and must be checked against reliable Nokia 1100 references. Sound, exact original timing/scoring, display proportions, and device-level validation remain on the development checklist.

## Development and verification
- Android Studio with JDK 17.
- Android SDK 35.
- GitHub Actions currently runs Kotlin source compilation only:
  `gradle --no-daemon :app:compileDebugKotlin`.
- **No APK is built or uploaded during development.** APK packaging will be enabled only after the project is complete and the user approves that final step.
