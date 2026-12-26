# IA Snake Classic

An offline Android recreation of the Nokia 1100 Snake II experience. The project is developed incrementally in the existing repository and `main` branch.

## Current implementation

- Kotlin custom Canvas renderer with a monochrome green LCD palette and a dot-matrix texture.
- Grid-based snake movement, swipe input, on-screen directional controls, and external keyboard support.
- Classic numeric controls: 2/4/6/8 for directions and * / # for relative left/right turns.
- Nine selectable speed levels.
- Six field choices: no maze plus five obstacle layouts.
- Normal food, snake growth, timed bonus food, collision handling, current score, locally persisted best score, and a persistent top-five high-score table.
- Synthesized Android tone effects for normal food, bonus food, and collision; sound can be toggled and the preference is persisted.
- Bonus countdown is frozen while paused and resumes with the remaining time preserved; overdue bonuses are expired before a pause can freeze them.
- Initial snake placement is centralized and tested against every selectable field.
- Nokia-inspired monochrome menu and controls, including New Game, Continue, High Scores, level/maze selection, sound and instructions.
- A paused game can be moved to the menu and restored without resetting its snake, food, score or selected field; the tone generator is safely recreated when the view is reattached.

## Verified Snake II rules vs. remaining fidelity work

The following broad rules are supported by public Snake II references:

- There are nine speed levels; higher levels are faster and award more points.
- The clear field has no walls and wraps at the screen edges.
- There are five mazes; Maze 1 is described as a perimeter wall and later mazes become more complex.
- A bonus item appears after five normal foods, remains briefly, awards a higher score, and does not grow the snake.
- The numeric and relative-turn controls are documented for Snake II; the C/action key pauses the game.

The current implementation follows the broad scoring relationship of 1–9 points for normal food and three times that value for a bonus item. The current five obstacle layouts are still hand-authored approximations; they are **not yet certified as the original Nokia 1100 maze maps**. The tick intervals and bonus lifetime also need device/gameplay comparison before they can be called original timings. Synthesized tones are functional placeholders, not verified recordings or exact waveform recreations of Nokia sounds.

Useful references:
- [Snake II controls, speed, mazes and bonus rules (Wikibooks)](https://en.wikibooks.org/wiki/Snake_II)
- [Snake II gameplay reference for Brick 1100](https://visnalize.com/brick1100/games/snake)
- [Nokia user manual: Snake II overview](https://www.instructionsmanuals.com/sites/default/files/2019-05/Nokia-8265-en.pdf#page=105)

## Development and verification

- Android Studio with JDK 17.
- Android SDK 35.
- GitHub Actions verifies Kotlin compilation and JVM gameplay tests:
  `gradle --no-daemon :app:compileDebugKotlin :app:testDebugUnitTest`.
- **No APK is built, packaged, or uploaded during development.** APK packaging will be enabled only after the project is complete and the user explicitly approves that final step.
