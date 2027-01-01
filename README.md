# Injury Adaptation (Forge 1.20.1)

A separate add-on that requires Prototype: Pain (built against 2.7.2). Contains none of its code or art.

Everything builds into a single file: `injury_adaptation-0.17.0.jar`.

## Features

- **Working hand:** switch in the health menu (or O) to act with the offhand and other arm.
- **Mining:** progress is kept when you stop; an injured working arm mines slower.
- **Swimming:** hands (mostly) and feet affect moving around, feet and legs affect going up and down.
  Badly hurt limbs make you sink; tapping jump helps a little.
- **Prosthetics:** wood, iron and netherite. Each fits any missing arm, hand, leg or foot.
  Click a missing limb in the health menu to fit one, right-click to remove it. Hits wear them down and crack them; at nothing they fall off as an item.
  Click a cracked one in the health menu, or sneak and use it in the hand, to patch it with planks, iron or netherite
  (20% each, netherite all of it).
- **Protection panel:** how much of a solid hit armor stops for each body area.
- **Medical recipes:** iron ingot, bundle or leather, iron nugget (top to bottom) makes an IV bag (Saline);
  iron ingot, glass, iron nugget makes a syringe. Both start empty.
- **Flint'N'Powder (optional, 1.0.0):** dispensers fire all its bullets, using one gunpowder from the
  dispenser per shot. Some skeletons, strays and pillagers carry its guns and reload after every shot.
  The creative spawn egg tab has a pillager for each of its guns.
- **BURNT (optional):** its smoke stops you breathing, like water. Gas masks protect.
- **Heat:** campfires, lit furnaces, fire, lava, torches and switched-on modded heaters warm cold surroundings.
  Add blocks with the `injury_adaptation:heat_sources` block tag.
- **Insulation:** armor made with leather, wool, fur or cloth insulates, including modded armor.
  Add items with the `injury_adaptation:insulating` item tag.
- **Burns and frostbite:** burns show as red static, frostbite as blue. They limit how far muscle and skin can heal;
  the red or blue right end of the skin and muscle bars shows how much is locked. Frostbite only grows while the body is
  below 30 C. A limb with 30% or less recovers by itself; more than that needs a fire or treatment. Heat packs treat frostbite, ice packs treat burns, and
  bruise kits and relief cream treat both.
- **Brain damage:** below 80% brain health, the screen sometimes flashes white and turns pixelated with a cave noise
  (replaceable in the sound menu), shakes before you collapse, or mixes up the inventory (not armor or the offhand).
- **Muscle only:** only muscle health decides whether a hand can hold things, and how fast you swing and mine.
  Prototype: Pain itself limits muscle to 50 while a limb is broken or dislocated.
- **Cave gas (Deeperslate mod):** stops breathing, hurts chest and head, and damages the chest. Breathing masks protect.
- **Falls:** with Ragdollified, long falls make you tumble, and the part that lands first takes the damage. Landing on your
  head without a helmet damages the brain. Hay, wool, beds and slime soften it.
- **Dropping things:** hard falls can knock held items out of the hands, more easily with an injured arm.
- **Bows and crossbows:** can't be drawn with a broken arm or hand. With a hand at 100% frostbite the arrow barely flies and a finger breaks.
- **Hotbar static:** the frames around the held items turn red and noisy with the damage of the hand holding them, and static covers
  the hotbar as consciousness fades.
- **Fear:** Paranoid, Scared, Panicked, Terrified. Two things cause it: how many enemies are close, and how much damage they could do.
  Wardens, Reachers and bosses cause panic by themselves (entity tag `injury_adaptation:terrifying`). Drugs, adrenaline and a failing body dull it.
  The heart races, the edges of the view throb, and the last two stages give Speed and a little adrenaline.
- **Your own fear faces:** the `Faces` button in the health menu opens a small paint screen for each stage. You can also add a PNG.
  They are saved in `config/injury_adaptation/faces` and only you see them. Scared and Panicked eyes are purely white by default.
- **Visible injuries:** wounds, bruises, burns, frostbite and blood show on the body where they are, bleeding players drip blood,
  and bandages stay visible for about eight minutes. They are subtle on the living and stronger on the dead. Armor covers them, and water washes blood off.
- **Bodies:** with Ragdollified, limp bodies keep their wounds, blood and bandages. With Ragdollified Player Corpses so do corpses, and the
  medical check key works on them. They are brain dead, so nothing revives them.
- **Climbing rope:** two rows of wool, string, wool with an iron ingot on top. 12 uses, 16 blocks a piece. Use throws it, sneak + use lets
  it down over an edge, using it on a rope adds 16 blocks (up to 64), sneak + hold use on the hook takes it back. Jump at a rope to grab it, or use it with something else in hand;
  forward and back climb, left and right swing, jump steps onto any floor nearby or leaps off, sneak lets go. Damage can knock you off.
- **Facial Reconstructor:** iron, a diamond, gold, a grindstone and shears. Feed it 16 rotten flesh, then hold use: it painfully replaces a
  random missing eye or jaw. Works on other players too.
- **Aim:** hurt arms and hands make guns, bows, crossbows and anything thrown less accurate.
- **Crawling:** C lies down and gets up again. With ParCool installed its own C crawl is used.
- **Starter bandage:** every player gets one the first time they join.
- **Zombie legs:** low hits can cripple or cut off a leg, more often the harder they are. Without both it crawls, climbs single blocks by hand and
  holds on to players. About 8% of zombies, husks, drowned and zombie villagers spawn that way.
- **Zombies breaking in:** two or more break any wooden door. They see players through glass and break it, except tinted glass.
- **Moodles** tremble softly with their severity; the worst ones float up and down under a flashing red banner.
- **Ledges:** hold use in the air to hang on to one. Left and right move along it, jump goes up and over, letting go of use drops.
- **Moodles on the left:** in a column, over all screen effects. `Options` in the health menu puts them back at the bottom.
- **ParCool** 3.4 and 4.0: its landing roll keeps you on your feet and isn't interrupted by the tumbling.
- **Adrenaline:** surprise hits and explosions release it, and it keeps you from passing out. Someone knocked out by a blast
  wakes up full of it.
- **Heart:** at 3 liters of blood or less it starts to fibrillate, in four stages with their own moodles, and flatlines after a minute.
  Consciousness fades in the second half. A flatlined player has roughly another minute before brain death.
- **Defibrillator:** iron, two gold, copper and a redstone block. Use it on yourself or a player (or drag it onto them in the health menu),
  drag a pad onto each side of the chest and press SHOCK. After five seconds the fibrillation is gone, or starts over if there is
  still too little blood. 8 shocks; sneak + use recharges it with redstone. CPR pushes fibrillation back too, and restarts a stopped heart.
- **Circulation:** the health menu shows heart rate, rhythm and blood pressure between the brain and the chosen limb. Running, fear, pain,
  adrenaline and blood loss raise the rate, drugs and cold lower it, always gradually. Low pressure makes you faint, and wounds bleed harder
  the higher it is.
- **Temperature and the heart:** it slows down below 30 degrees and loses its rhythm below 28, faster the colder it gets. From 42 degrees on
  it races and loses its rhythm too. Suffocating does the same. Back to normal, that passes within a minute.
- **Flatline:** you pass out at once, the oxygen is gone within seconds and the brain dies about 75 seconds later, or about three minutes in the
  cold. A revived heart stays strained for five minutes.
- **Passed out:** a pixelated circle shows brain health, with a heart monitor inside that beats at your real heart rate and
  flatlines, with a long tone, when your heart stops. It turns red and closes in as the brain dies. Holding the
  give-up key (K) still works.
- **Falling blocks:** hit the head hard and knock you down. A helmet helps a little.
- **Amputation:** drag a sword onto an arm, hand, leg or foot in the health menu, then move it side to side.
- **Your own sounds:** the note button in the health menu. MP3 or OGG, kept in `config/injury_adaptation/sounds`. Sounds for bleeding
  play along with all others. Minecraft's own music fades out meanwhile, and during strong pain (`Options` in the health menu).
- **Ragdollified + Ragdollified Reactions (optional):** heavy hits (15 s cooldown), falls, explosions and passing out
  make you go limp. Ragdolls lack missing limbs, and torn-off parts drop to the ground and bleed. Bodies stay where they
  fell instead of being pushed along by players near them (**Bodies Stay Put** in the options).
- **Resource packs on ragdolls:** with Entity Texture and Entity Model Features, dead and limp mobs keep the pack's model and its
  layers, such as the wounds of Torturable Healthbars.
- **Deeperslate (optional, in `deeperslate/`):** its frozen layer cools the body.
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
- `skeletonGunChance`, `pillagerGunChance`: 0.15 and 0.25
- `mobGunDamage`: 0.4 of what a player's shot would do
- `smokeBlocksBreathing`, `heatSourceStrength`, `heatSourceLimit`
- `miningProgressExpiryMinutes`: 0 keeps progress until the server restarts

## License

MIT
- `fear`: 1.0, 0 turns it off
- `bloodDrips`: true
- `fibrillationSeconds`: 60, 0 turns it off; `fibrillationBlood`: 3.0 liters
- `fallsHurtWhatLands`, `fallsDropItems`: true
- `brainEpisodeRate`: 1.0, 0 turns the brain damage episodes off
- `whiteFlash` (client config): turn off if bright flashes bother you
- `burnRate`, `frostbiteRate`: 1.0 each, 0 turns that injury off
- `ragdolls`, `ragdollDamage` (7), `ragdollCooldown` (15 seconds), `ragdollFallDamage` (3)

## Third-party code

The jar contains JLayer 1.0.1 (LGPL), an MP3 decoder. See `META-INF/licenses/jlayer.txt`.
