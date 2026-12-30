# AI Friend (Minecraft 26.4.1, Forge 68.0.2)

Status: written but NOT compiled or tested yet. Expect to fix a few build errors on the first try.

## Build the .jar
On your PC: install JDK 25 and Gradle 9.7.1, open a terminal in this folder, run `gradle build`.
The jar appears in `build/libs/`.

On GitHub (nothing to install): upload this whole folder, including `.github`, to a new repository.
Open the Actions tab, wait for "Build mod", then download `aifriend-jar`.

If the build fails, copy the error text and send it to Claude.

## Install
Install Forge 68.0.2 for 26.4.1, then put the jar in your `mods` folder.

## Play
- Buddy spawns beside you the first time you join a world. He can't be hurt.
- Right-click: task menu. Sneak + right-click with an item: give it to him.
- Mining: he digs a staircase to the best height, then tunnels. He only takes ores he can see.
- Wood: chops nearby trees; otherwise finds the right biome and leads you there.
- Farming: works an 11x11 area around where you stood, near water. Starts with 8 of each seed.
- Trading: uses items in his backpack, gets 30% off the first price, leads you to a village if needed.

## Limits
- He only works while his area is loaded, so stay reasonably close.
- He follows simple rules; he is not a chatting AI.
