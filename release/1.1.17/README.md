# Workshop 1.1.17 • Trading Hub teleport fix

Minecraft 1.21.1, NeoForge 21.1.267, Waystones 21.1.45. This is a standalone patch for the released Workshop 1.1.16 binary. It produces a replacement Workshop JAR.

## What changes

When a destination chunk loads, the shop can have a valid ID in its saved block data before Waystones restores the live waystone in onLoad(). The old check rejected that shop. This update reads the existing UUID only when the game first loads a trade stone from disk, before attaching it to a level. The shop must still be listed and its ID must match. A valid live ID takes priority. A missing or removed block fails validation. The temporary ID is cleared as onLoad() starts and never written back to disk.

Waystones still handles chunk loading and access checks. Workshop's safe landing checks, cooldown, networking, data format and recipes are unchanged. The patch adds no chunk tickets or permanent loading.

## Installation

Stop the server and replace Workshop 1.1.16 in mods with the new JAR. Keep only one Workshop JAR. Use the same build on clients when distributing the pack. For singleplayer, replace the JAR in the local instance and relaunch. No shop replacement or config change is expected.

## Rebuild and test

Use OpenJDK 21, Python 3.10+ and Bash. Run from this directory. The output path must be unused. The build checks the input against the SHA-256 from the 1.1.16 release and changes only TradeStoneEntity.class, TradeService$1.class and the mod version in META-INF/neoforge.mods.toml. The JDK's bundled ASM is used only at build time.

```bash
export ORIGINAL_JAR=/path/to/towns-and-kingdoms-workshop-1.1.16-neoforge-1.21.1.jar
python3 build.py "$ORIGINAL_JAR" out
export FIXED_JAR="$PWD/out/towns-and-kingdoms-workshop-1.1.17-neoforge-1.21.1.jar"
bash harness/run.sh original fixed
```

The regression suite runs the actual destination and trade stone classes from each JAR in a JVM with verification enabled. It models the Minecraft and Waystones dependencies, including the delay between reading a saved UUID and activating a stone. Matching cold destinations must fail on 1.1.16 and pass on 1.1.17. Missing, mismatched and unlisted destinations must stay blocked. These checks do not start a Minecraft server.

## In-game verification

1. On a test server, set up two Trading Hubs far enough apart for the second to unload. Give the destination a safe floor and clear headroom.
2. With no players or persistent chunk loaders at the destination, restart the server. Keep the destination outside the spawn area.
3. Travel from the first hub to the second before anyone visits the destination. Check that the first attempt succeeds. Repeat with the destination already loaded.
4. Block all safe arrival positions and check that travel is refused. Replacing the destination should also invalidate its old listing.

## References

- [Workshop 1.1.16 release checksum](https://github.com/Mikaaah/Towns-and-Kingdoms-Workshop/blob/54a65d5c90f403952ac11d75ae6b3165a3e68d99/release/1.1.16/SHA256SUMS)
- [Waystones 21.1.45 chunk loading and validation](https://github.com/TwelveIterations/Waystones/blob/v21.1.45/common/src/main/java/net/blay09/mods/waystones/core/WaystoneTeleportManager.java)
- [Waystones 21.1.45 UUID restoration](https://github.com/TwelveIterations/Waystones/blob/v21.1.45/common/src/main/java/net/blay09/mods/waystones/block/entity/WaystoneBlockEntityBase.java)
