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

## Playing on Fabric

Use Minecraft 1.21.1, Java 21, Fabric Loader 0.20.1 or later and Fabric API. Install Cobblemon 1.8.0 or later with a matching Fabric build of Mega Showdown (1.1.2 or later) and its required libraries. For Cobblemon 1.8.4, use Mega Showdown 1.4. Use the same Arceus Trial version on both client and server.

**Trial music**, **Cinematic battle camera** and **Plate transformation camera** are independent client settings. All three start off. MouseMP3’s *Credits song for my death (Bossfight Remix) [Extended]* loops from the moment you enter the arena, then fades into ALN’s *anime openings be like (8D Audio)* for the finale. After the landing, Retr0’s *Who decided this was the end?* plays in the crater. Cobblemon’s battle themes stay quiet in the trial while this setting is on. The flute, cries and combat effects still play with music off. With Mod Menu installed, open **Mods → Arceus Trial → Configure**. You can also use `/arceus_trial_settings` in game. Choose **Done** to save to `config/empyrean_trial_client.json`. The plate camera controls the Fire, Water and Grass orbit shots. The transformations themselves and the later story cinematics always play. If a supported external battle camera is loaded, it handles ordinary battles.

The trial and summit act as Power Spots. Equip a Dynamax Band and bring a Pokémon with the Gigantamax Factor. Mega Showdown must allow Dynamax, but its global anywhere option can stay off.

English, Simplified Chinese, Traditional Chinese, Spanish, Korean, Thai and Vietnamese follow the Minecraft language setting.

## Building

This repository has the Java code, game data, language files and block models for Arceus Trial 1.0.1. The textures, sounds and the Pokémon models and animations are not included. They come with the released mod.

Use Java 21 and run `./gradlew compileClientJava -PinstanceMods=<folder>`. Point `instanceMods` at a Fabric mods folder that has Cobblemon, Mega Showdown, Fabric Language Kotlin and Mod Menu. Without that option it looks in `mods` inside this project.

## License

Copyright (c) kimtoni. All Rights Reserved. The source is here to read. Third-party material remains the property of its respective owners.
