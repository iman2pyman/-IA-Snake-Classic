# IA Snake Classic

An offline Android recreation of the Nokia 1100 Snake II experience. The project is developed incrementally in the existing repository and `main` branch.

## Current implementation

- Kotlin custom Canvas renderer sized around the Nokia 1100's 96×65 monochrome LCD proportions, with a pale-green LCD, pixel-dot texture, dark inner bezel and a continuous connected snake stroke.
- Grid-based snake movement, swipe input, a handset-shaped Nokia 1100 shell, silver front panel, sculpted numeric keypad with letter legends, Navi/C/scroll-key cluster, and external keyboard support.
- Classic numeric controls: 2/4/6/8 for directions and * / # for relative left/right turns.
- Nine selectable speed levels.
- Six field choices: no maze plus five obstacle layouts.
- Normal food, snake growth, timed bonus food, collision handling, current score, locally persisted best score, and a persistent top-five high-score table.
- Synthesized monophonic keypad, food, bonus and collision effects generated as PCM and played through Android AudioTrack; sound can be toggled and the preference is persisted.
- Bonus countdown is frozen while paused and resumes with the remaining time preserved; overdue bonuses are expired before a pause can freeze them.
- Initial snake placement is centralized and tested against every selectable field.
- Nokia-inspired monochrome menu and controls, including New Game, Continue, High Scores, level/maze selection, sound and instructions.
- A paused game can be moved to the menu and restored without resetting its snake, food, score or selected field; the audio engine is safely recreated when the view is reattached.

## Verified Snake II rules vs. remaining fidelity work

The following broad rules are supported by public Snake II references:

- There are nine speed levels; higher levels are faster and award more points.
- The clear field has no walls and wraps at the screen edges.
- There are five mazes; Maze 1 is described as a perimeter wall and later mazes become more complex.
- A bonus item appears after five normal foods, remains briefly, awards a higher score, and does not grow the snake.
- The numeric and relative-turn controls are documented for Snake II; the C/action key pauses the game.

The current implementation awards 1–9 points for normal food by speed level. A bonus begins at three times the normal-food score; missed-bonus escalation is an approximation because an authoritative exact formula has not been verified. The current five obstacle layouts are still hand-authored approximations; they are **not certified as the original Nokia 1100 maze maps**. Level 1 has been slowed to a 576 ms movement interval in response to device testing; all nine intervals still need comparison against original-device gameplay before they can be called original timings. The PCM audio cues are synthesized retro-style effects, not verified recordings or exact waveform recreations of Nokia sounds.

Useful references:
- [Snake II controls, speed, mazes and bonus rules (Wikibooks)](https://en.wikibooks.org/wiki/Snake_II)
- [Snake II gameplay reference for Brick 1100](https://visnalize.com/brick1100/games/snake)
- [Nokia user manual: Snake II overview](https://www.instructionsmanuals.com/sites/default/files/2019-05/Nokia-8265-en.pdf#page=105)

## Development and verification

- Android Studio with JDK 17.
- Android SDK 35.
- GitHub Actions verifies Kotlin compilation and JVM gameplay tests, then builds a debug APK and uploads it as the `IA-Snake-Classic-test-APK` artifact for device testing.
- The debug APK is a test build, not a signed Cafe Bazaar release.
