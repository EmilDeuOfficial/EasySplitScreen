<!-- MODRINTH SUMMARY (paste into Project Settings → Summary, max 256 chars) -->
<!-- Split screen for a second player from your running game: own settings and shaders, no second account, works with Sodium and Iris. -->

## EasySplitScreen

Split screen for a second player, started from your running Minecraft game. Player 2 gets a game
of their own on the same computer, with their own settings, HUD and graphics options.

No second account needed. Sodium and Iris keep working for both players.

<p align="center">
  <a href="https://ko-fi.com/emildeu"><img src="https://storage.ko-fi.com/cdn/kofi3.png?v=6" alt="Support me on Ko-fi" height="60"></a>
</p>

---

### Features

- **Join like on consoles** - press Options (Start) on a free controller, pick a name, done
- **Or use the pause menu** - the second game joins your world on its own and both windows arrange themselves
- **Quick joining** - player 2 can be loaded in the background while you play
- **One controller per player** - handled through Controlify
- **Top and bottom, like on consoles** - side by side can be selected instead
- **No second account** - choose a name for player 2
- **Separate settings** - player 2 has an own game folder, so mods, HUD and shaders are configured independently
- **Whole screen** - the two windows cover the task bar, and player 1 goes back to fullscreen afterwards
- **DeuClient cosmetics** - with DeuClient, both players see each other's cape, wings and wing size
- **Only this computer can use the pass** - your world is opened on 127.0.0.1 and the guest needs a one-time ticket

---

### Configuration

Change the settings with Mod Menu, or edit `config/easysplitscreen.properties`:

```properties
layout=STACKED
guestName=Player2
guestMemoryMb=0
fpsLimit=60
prepare=AUTO
profiles=Player2
playerOne=KEYBOARD
```

`layout` is `STACKED` or `SIDE_BY_SIDE`. A memory value of `0` picks the amount automatically.
`prepare` is `AUTO` (load player 2 in the background when a controller is free), `ALWAYS` or `OFF`.
A waiting player 2 uses roughly 1.5 GB of memory. `profiles` holds the names offered when joining.
`playerOne` says what player 1 plays with: `KEYBOARD` (every controller belongs to player 2) or
`CONTROLLER` (player 1 keeps the controller they use, the next one joins).

### Joining

| Controller | Name picker |
|---|---|
| Options / Start | Open (on a controller player 1 is not using) |
| D-pad or left stick | Move |
| A / Cross | Choose |
| B / Circle | Back |
| X / Square | Delete a letter |
| Y / Triangle | Upper or lower case |
| Options / Start | Confirm a typed name |

---

### Permissions

None. This is a client mod and works only in your own singleplayer world.

---

### Commands

| Command | Description |
|---|---|
| `/splitscreen on` | Open the name picker |
| `/splitscreen off` | Stop split screen |
| `/splitscreen status` | Show whether it is running and the current settings |
| `/splitscreen reload` | Read the settings file again |

Alias: `/ess`

---

### Requirements

| | |
|---|---|
| Minecraft | **26.4** |
| Fabric Loader | **0.20.1+** |
| Fabric API | Latest for 26.4 |
| Java | 25+ |
| Mod Menu | Optional, for the settings screen |
| Controlify | **Required** |
| YACL | **Required** |
| Sodium, Iris | Optional, recommended |

> **Forge, NeoForge and Quilt are not supported.** A signed in Minecraft account is required to start split screen.

---

### How it works

The mod starts a second Minecraft client with the same Java runtime, mods and launch options as
yours, but with its own game folder in `easysplitscreen/guests/<name>/`. Your access token is
removed from that launch. Your world is opened on the loopback address only, and the guest
presents a random one-time ticket in the handshake. Every other network login is checked as
usual, and nobody can join under the host's name.
