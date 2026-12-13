<p align="center"><img src="araclar/logo/logo_kalkan.png" width="128" alt="MineLeague"></p>

# MineLeague

Fan-made 5v5 MOBA mod for Minecraft **26.3** (Fabric), inspired by League of Legends: lanes, towers, minions, jungle,
a shop, dragons, bots and fog of war. Champion, ability, item and rune names and all visuals are the mod's own.
Non-commercial, no revenue of any kind.

This repository is the source code of MineLeague (code under LGPL-3.0). It is a clean export without development
history or internal notes. Code identifiers and comments are in Turkish; see [CONTRIBUTING.md](CONTRIBUTING.md).

## Playing

MineLeague is played on our community server for now; there is no download page. Ask in the Discord.

- Needed on both the server and every client, together with Fabric API. Java 25.
- `/rift setup confirm` installs the ready-made map in its own dimension, `/rift join` joins a team,
  `/rift bot fill` fills empty slots with bots, `/rift start` starts the match. `/mineleague` (`/ml`) lists every command.
  Turkish commands work too (`/vadi kur onay`, `/vadi katil` ...).

## Building

```
./gradlew jar
```

The ready-made map package (`sr.bin`) is not in this repository; without it, map tests are skipped.

## Credits and licences

- Map: "Re League of Legend Summoner's Rift" from Planet Minecraft, used with its creator's permission; all rights
  belong to its creator ([NOTICE.md](NOTICE.md)).
- ARAM map: "League of Legend's Howling Abyss" by ChaosCrafter (https://www.planetminecraft.com/project/league-of-legend-s-howling-abyss-map-by-chaoscrafter/), used with the creator's permission and
  scaled to the mod's size; all rights belong to its creator.
- Code: LGPL-3.0 ([LICENSE](LICENSE), [LICENSE-GPL](LICENSE-GPL)) · Art: CC BY-NC-SA 4.0 ([LICENSE-ASSETS](LICENSE-ASSETS)).
- Most of the code was written by an AI coding assistant (Claude) under the author's direction, along with the English
  translation and the scripts that draw the textures, icons, models and skins. The author directs the design and
  play-tests the mod.
- Sister project: **Ironvale** (original champions and map) lives in its own repository,
  [github.com/chuckreis31/ironvale](https://github.com/chuckreis31/ironvale).

## Community

- 💬 Discord: https://discord.gg/TK5cc6b22S (help, bug reports, suggestions)
- 🐞 Bug reports: GitHub Issues or the Discord bug-reports forum
- ▶️ YouTube / 🎵 TikTok / 𝕏: @mineleaguemod

MineLeague isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially
involved in producing or managing Riot Games properties. Riot Games, and all associated properties are trademarks or
registered trademarks of Riot Games, Inc. NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG
OR MICROSOFT.
