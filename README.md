# Simdilim Bot

Minecraft Forge 1.21.11 / Forge 61.2.5 companion bot with a touch-friendly control panel.

## Features

- 20-heart living bot with a custom hunger meter, combat, eating and armor/equipment support
- Real damage and natural survival-style healing, low-health retreat and hostile targeting
- Saved equipment permissions, automatic equipment choices and configurable death-item policy
- Custom item/target/p priority tasks and saved 1-128 width/length, 1-64 height excavation
- Right-click control panel with follow, wait, inventory, task, mode and close actions
- Separate inventory and task pages with selected-stack take/drop controls
- 32-log wood gathering, 64-stone mining (requires a pickaxe), home return, ore mining, item collection, following and hostile fighting
- Own 27-slot inventory with quick-transfer support
- Weapons, shield and armor auto-equipped from its inventory
- Persistent bot inventory, task, mode, owner and home position
- Classic 64x64 custom robot skin texture and humanoid renderer
- Bot ownership and nearby-player checks for player-issued commands
- Server commands:
  - `/bot command <bot-id> <task>`
  - `/bot stop <bot-id>`

## Recommended commands

- `beni takip et`
- `ağaç kes`
- `elmas bul`
- `demir bul`
- `kömür bul`
- `altın bul`
- `yemek topla`
- `yakın düşmanları öldür`
- `beni bekle`
- `dur`

## Build

Requires JDK 21 and Gradle 9.3+.

```bash
./gradlew build
```

The mod jar is created in `build/libs/`.

The standalone skin is `simdilim_bot_skin.png`. The release workflow also
publishes a source ZIP and skin PNG beside the mod JAR.

Minecraft itself has not been launched as part of CI. The workflow compiles
the mod and checks the JAR contents and skin dimensions; in-game interaction,
touch controls and survival task behavior still need a device/game test.
The bot has its own hunger meter (rather than a vanilla player HUD) and consumes
food from its inventory to restore hunger and health. Its home is recorded the
first time its owner opens the control panel. Stone mining requires a pickaxe in
its inventory or main hand.
