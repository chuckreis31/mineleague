# Contributing to MineLeague

Thanks for wanting to help. Bug reports, balance notes, translations and pull requests are all welcome, in English or Turkish.

## Before you start

- **Language of the code.** Identifiers, comments and commit messages are in Turkish (the project started as a Turkish
  mod). You don't need to write Turkish: English comments and commit messages in a pull request are fine. A short glossary
  is below.
- **Original champions only.** Mechanics follow League of Legends, but champion names, art, skins and models must be
  original. Don't add Riot names, splash art or textures.
- **Numbers live in data, not code.** Damage, cooldowns, costs and other values come from `src/main/veri/lol/`
  (merged into `lol_degerleri.json` at build time). Don't hard-code them.
- **Every visible string is translated.** Add new text to both `src/main/veri/lang/en_us/` and `src/main/veri/lang/tr_tr/`
  and use `Component.translatable(...)` on the server or `I18n.get(...)` in client HUD code.

## Building and testing

Requirements: Java 25. The Gradle wrapper downloads everything else.

```
./gradlew jar                         quick build (Windows: .\gradlew.bat)
./gradlew runClientGameTest -Ptest=@hizli   fast in-game test layer (~4 min)
./gradlew runClient                   manual test client
```

The ready-made map pack (`sr.bin`) is not in this repository (the map belongs to its creator). Without it, tests that need
the map report `ATLANDI!`; run with `-PharitasizIzin` to skip them on purpose. `/rift setup original confirm` builds the
mod's own map in game.

New tests go in `src/gametest/java/com/kuzencraft/sampiyonlar/test/` as `<Name>Test.java`; the runner finds them by itself.

## Pull requests

- Keep each PR to one topic and describe what you tested.
- Run the fast test layer (`-Ptest=@hizli`) before opening it.
- Shared behaviour belongs in the helpers under `champion/` (`KitleKontrol`, `Hedefleme`, `Mermi`, `Hareket`...), not inside one
  champion's class.

## Glossary

| Turkish | English |
|---|---|
| şampiyon | champion |
| yetenek | ability |
| vadi | the Rift (map / match area) |
| maç | match |
| takım (mavi / kırmızı) | team (blue / red) |
| koridor | lane |
| minyon | minion |
| kule, inhibitör, nexus | tower, inhibitor, nexus |
| orman, kamp, canavar | jungle, camp, monster |
| eşya, dükkân | item, shop |
| hasar, can, kalkan | damage, health, shield |
| bekleme (süresi) | cooldown |
| sis, görüş | fog of war, vision |
| büyü (sihirdar büyüsü) | summoner spell |
| rün | rune |
| kitle kontrol (KK) | crowd control (CC) |
| atılma, ışınlanma | dash, teleport/blink |
| mermi | projectile |
| bot | bot |
| test, ölçüm | test, check |

## Reporting bugs

Open an issue with your mod version, other installed mods, what you did and what happened. A log
(`logs/latest.log`) or a screenshot helps a lot. In game you can also send feedback with `/feedback <text>`.
