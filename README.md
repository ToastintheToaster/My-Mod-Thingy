# Injury Adaptation (Forge 1.20.1)

A separate add-on that requires Prototype: Pain (built against 2.7.2). Contains none of its code or art.

Everything builds into a single file: `injury_adaptation-0.2.0.jar`.

## Features

- **Working hand:** switch in the health menu (or O) to act with the offhand and other arm.
- **Mining:** progress is kept when you stop; an injured working arm mines slower.
- **Swimming:** hands (mostly) and feet affect moving around, feet and legs affect going up and down.
  Badly hurt limbs make you sink; tapping jump helps a little.
- **Prosthetics:** wood, iron and netherite. Each fits any missing arm, hand, leg or foot.
  Click a missing limb in the health menu to fit one, right-click to remove it.
- **Ledges:** hold jump in the air to grab, press jump again to climb, sneak to let go.
  Jumping at a low obstacle vaults it. All use stamina, more with weak arms and hands.
- **Protection panel:** how much of a solid hit armor stops for each body area.
- **Unconscious:** the health menu can be opened but not used.

## Build on GitHub (nothing to install)

1. Create a new GitHub repository and upload everything in this folder, including
   the `.github` folder (hidden by default on Mac and Linux).
2. Open the Actions tab and wait for "Build jar" to finish.
3. Open that run, download `injury-adaptation-jar`, and unzip it to get the jar.

## Build on your computer

1. Install a Java 17 JDK.
2. Download the Forge 1.20.1 MDK from files.minecraftforge.net and unzip it.
3. Delete the MDK's `src` folder, then copy everything here over it, replacing files.
   (The MDK supplies `gradlew` and the `gradle` folder, which are not included here.)
4. Run `gradlew runClient` to test, or `gradlew build` for a jar in `build/libs`.

## Test checklist

- Pickaxe in the offhand, press P, click "Working Hand" (or press O outside the menu): the left arm mines, swings and wears down the pickaxe.
- Press F, drop items, and break a tool while switched: nothing is duplicated or lost.
- The hotbar still shows every item in its real slot.
- Mine half a block, look away, return: the crack remains and mining resumes.
- Break and replace that block: progress starts from zero.
- Relog while switched: the setting is kept. Die: it resets.
- Damage one arm: only mining with that arm slows down.
- While unconscious: P opens and closes the health menu, but clicks in it, attacking and mining do nothing.
- With a second player: they see the correct arm holding and swinging the item.

## Config (`config/injury_adaptation-common.toml`)

- `minArmMiningSpeed`: speed multiplier with a destroyed arm (default 0.15)
- `swimmingPenalty`: 0 turns limb-based swimming off, 1 is full effect
- `woodenProstheticStrength`, `ironProstheticStrength`, `netheriteProstheticStrength`: 45, 75, 100
- `miningProgressExpiryMinutes`: 0 keeps progress until the server restarts

## License

MIT
