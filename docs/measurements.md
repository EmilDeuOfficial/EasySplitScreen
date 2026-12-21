# Measurements

## Prototype, Minecraft 26.4 (2026-12-19)

Hardware: Ryzen 7 5800X3D, RTX 3060 12 GB, 32 GB RAM, 1920x1080 display.

Setup: development client, Sodium 0.9.4, Iris 1.12.4, fixed seed, spectator camera at one fixed
spot, render distance 12, frame rate limit 60, VSync off, stacked layout (two 1920x515 windows).
Each value covers 30 seconds after 45 seconds of settling. "Host alone" already uses the half
size window, so the three situations compare directly. Guest shader: Complementary Reimagined
r5.9.3, default profile. The host never used shaders.

| Situation | Player | Average FPS | 1% low | Process RAM | Process VRAM |
|---|---|---|---|---|---|
| Host alone, run 1 | host | 59.8 | 51.0 | 1.9 GB | 401 MB |
| Host alone, run 2 | host | 59.8 | 47.5 | 2.1 GB | 401 MB |
| Guest without shaders | host | 59.7 | 45.6 | 1.9 GB | 410 MB |
| Guest without shaders | guest | 59.7 | 43.8 | 1.5 GB | 382 MB |
| Guest with shaders | host | 59.8 | 44.1 | 2.1 GB | 410 MB |
| Guest with shaders | guest | 59.7 | 42.9 | 2.4 GB | 870 MB |

RAM is the peak working set, VRAM the peak dedicated GPU memory of the process as reported by
Windows. Memory used on the whole graphics card: 3.0 GB before the game started, 3.4 GB with the
host, 3.8 GB with a guest, 4.3 GB with a guest using shaders.

Limits of these numbers:

- Other programs used about 3 GB of VRAM and about 30 percent of the GPU during these runs.
- The camera does not move and there are no mobs to speak of. Play with a moving camera will be
  harder on both clients.
- The 1% low is below 60 even for the host alone.
- Headroom above the 60 FPS limit was not measured in these runs, see the next section for the frame
  rate without a limit as reported by the project owner.

## Frame rate in the owner's game (reported 2026-12-21)

Average frame rate as read from the game by the project owner on the same PC (Ryzen 7 5800X3D,
RTX 3060 12 GB), Sodium and Iris installed:

| Situation | Player | FPS |
|---|---|---|
| Playing alone | player 1 | about 600 |
| Split screen | player 1 | about 300 |
| Split screen | player 2 | about 400 |

These are the values the owner reported, not a scripted run. The frame rate limit, render
distance, shader use and exact spot were not recorded, and there are no 1% low, RAM or VRAM
values for them.

## Joining (2026-12-19, development client, with Controlify)

Time from confirming the name to player 2 being in the world:

| Start | Time |
|---|---|
| Cold, second client started on confirm | 40.9 s |
| Prepared, second client already loaded in the background | 2.4 s |

The hidden second client needed 53 s until it was ready. Joining before that takes the remaining
time. Frame rate with both players in the world, host side, 20 s: 59.8 average, 49.9 to 53.0 1% low.
