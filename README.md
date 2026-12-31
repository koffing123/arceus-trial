# Arceus Trial

By kimtoni · All Rights Reserved

Play through the four plates of Arceus, the Gospel challenge and the double battle against Origin. Escape the collapsing arena on Rayquaza, then face Arceus in its final form above the storm.

## Entering the trial

Collect a Dragon Scale, an Echo Shard or a Nether Star to unlock the **Arceus Trial Flute** in your recipe book. At a crafting table, arrange the ingredients in this pattern.

| Left | Middle | Right |
| --- | --- | --- |
| Sun Stone | Soothe Bell | Moon Stone |
| Dragon Scale | Nether Star | Prism Scale |
| Gold Ingot | Echo Shard | Gold Ingot |

Picking up the flute unlocks **Celestica Sheet Music**. At a crafting table, combine one each of Paper, Glow Ink Sac, Amethyst Shard, Swift Feather, Fire Gem, Water Gem and Grass Gem in any arrangement.

Read the sheet to learn the melody, then put it away and use the flute. You play in first person. The three rows of circles on the right follow your keyboard. Each circle shows the key above its pitch. Play from memory by pressing the keys or clicking the circles. Take your time. The first time you answer the voice, Mega Rayquaza will carry you up to the stairs. Hold the flute for one note to go home.

In Creative mode, the **Creative Trial Flute** in the Arceus Trial tab lets you enter or return with one use. It has unlimited uses and no crafting recipe. Battles and locked scenes still restrict travel. Sneak as you use it after your first victory to request a rematch.

## Completing the trial

Talk to Arceus at the crater after landing. The last answer begins the capture and unlocks **A Smaller Sky** at the end of the salute. On your first victory, level 5 Beta Arceus goes to your PC. You also receive Arcerite and an Arceus Plush. At level 100, Beta Arceus can evolve into regular Arceus. Origin remains a separate form. Place the plush facing you or carry it in your hand. Break it to pick it up again. If your bag is full, make space and any waiting items will arrive automatically. This includes numbered rematch plushies. If your PC is full, make space there and play the flute or reconnect.

The plate fights can earn advantages for Gospel. Watch for a blue rune beside a pillar during its lightning barrage. Lure a strike there, then move clear at the chime to expose the core. In Origin, coordinate two allies to save pillars before the meteor hits.

After your first victory, sneak when opening the flute and play the melody to start **Divine Rematch**. The elemental plates change order and Gospel summons more often. Each win earns a numbered plush. See the [encounter guide](docs/playing-1.0.4.md) for the objectives and counters.

Operators can rehearse the capture without granting rewards with `/arceus_trial test capture`. Use `/arceus_trial test intercept` to preview a successful Solar Collapse interrupt and `/arceus_trial test sunfire` to see the full attack.

## Installation

Arceus Trial [1.0.2](release/1.0.2/CHANGELOG.md) runs on Minecraft 1.21.1 with Java 21. Install the JAR for your loader on both the client and server.

| Loader | Minimum version | Tested versions |
| --- | --- | --- |
| Fabric | 0.17.2 | 0.17.2 and 0.20.1 |
| NeoForge | 21.1.214 | 21.1.214 and 21.1.228 |

Install Cobblemon 1.8.0 or later and a matching Mega Showdown build (1.1.2 or later) with their required libraries. Fabric also requires Fabric API. We tested both loaders on dedicated servers with Cobblemon 1.8.4 and Mega Showdown 1.4, using Fabric API 0.116.6 for Fabric.

## Client settings

On NeoForge, open **Mods → Arceus Trial → Config**. On Fabric, open **Mods → Arceus Trial → Configure** with Mod Menu installed. You can also use `/arceus_trial_settings` in game. Choose **Done** to save to `config/empyrean_trial_client.json`.

**Trial music**, **Cinematic battle camera** and **Plate transformation camera** are independent client settings. All three start off. The plate camera controls the Fire, Water and Grass orbit shots. The transformations themselves and the later story cinematics always play. If a supported external battle camera is loaded, it handles ordinary battles.

With trial music enabled, MouseMP3’s *Credits song for my death (Bossfight Remix) [Extended]* loops from the moment you enter the arena, then fades into ALN’s *anime openings be like (8D Audio)* for the finale. After the landing, Retr0’s *Who decided this was the end?* plays in the crater. Cobblemon’s battle themes stay quiet in the trial while this setting is on. The flute, cries and combat effects still play with music off.

The trial and summit act as Power Spots. Equip a Dynamax Band and bring a Pokémon with the Gigantamax Factor. Mega Showdown must allow Dynamax, but its global anywhere option can stay off.

English, Simplified Chinese, Traditional Chinese, Spanish, Korean, Thai and Vietnamese follow the Minecraft language setting.

## Compiling the source

This repository includes the Java code, game data, language files and block models for both loaders. The textures, sounds, Pokémon models and animations come with the released mod and are excluded from this repository. Use the released JAR to play.

Use Java 21. Replace each example path with your mods folder. On Windows, use `.\gradlew.bat` in place of `./gradlew`.

### Fabric

Run this from the repository root with the Fabric builds of Cobblemon, Mega Showdown, Fabric Language Kotlin and Mod Menu in the specified folder. Mod Menu is optional when playing.

```sh
./gradlew compileClientJava -PinstanceMods="/path/to/fabric/mods"
```

### NeoForge

The NeoForge project shares the Java sources and version from the repository root. Point it at the NeoForge builds of Cobblemon and Mega Showdown.

```sh
cd neoforge
./gradlew compileJava -PinstanceMods="/path/to/neoforge/mods"
```

## License

Copyright (c) kimtoni. All Rights Reserved. The source is here to read. Third-party material remains the property of its respective owners.
