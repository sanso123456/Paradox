# Paradox

A Minecraft Forge 1.20.1 mod that adds a humanoid made of black and white noise. It cannot be removed by normal means, and it erases every entity it sees.

## Install

1. Install Minecraft 1.20.1 with Forge 47 or later.
2. Put `release/paradox-1.20.1-1.0.0.jar` in your `mods` folder.

Back up your world first.

## Commands

These require operator permission or cheats.

- `/paradox summon` - summon Paradox (the spawn egg also works)
- `/paradox end` - make it leave and lift its restrictions
- `/paradox status` - show its current state

## Settings

Edit `config/paradox.properties`.

| Setting | Default | Description |
|---|---|---|
| `sight` | `64` | Detection range in blocks (8 to 128) |
| `erasePlayers` | `true` | Also kill survival players |
| `erasePlain` | `true` | Also erase bosses from other mods that are not entities |
| `softFlash` | `false` | Reduce flashing |
| `guardOutside` | `true` | Restore mod jars and world data if they are deleted or damaged while a world is open |

## Warnings

- This mod contains flashing black and white visuals. Set `softFlash` to `true` if you are sensitive to flashing.
- Paradox can disable other mods while it is present. Some may need a game restart to recover.
- The mod restores its own files if they are deleted while the game is running. Close the game before removing it.

## Build

Requires JDK 17 and Gradle 8.

```
gradle build
```

## Credits

Sounds were generated with mirelo.ai.
