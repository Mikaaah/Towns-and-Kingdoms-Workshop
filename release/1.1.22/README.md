# Workshop 1.1.22 — Backpack XP

Minecraft 1.21.1 · NeoForge 21.1.267 · Java 21

Workshop now handles Sophisticated Backpacks XP storage directly. Install Workshop 1.1.22 on both sides. Remove previous Workshop versions and the standalone TNK XP Bridge before starting the game. If the standalone mod is still present, Workshop defers to it and logs a warning.

## Compatibility and migration

The optional integration loads when Sophisticated Core, Sophisticated Backpacks and Create Enchantment Industry are present. Its version guard keeps the original compatibility ranges. The tested versions are Core 1.5.49.2524, Backpacks 3.26.27.2292, Enchantment Industry 2.5.4b, Create 6.0.10 and Create Dragons Plus 1.11.9. Sophisticated Core exposes 1.5.49 to NeoForge. Check all synthetic lambda targets before widening that guard.

Back up the instance before upgrading. The pump, magnet, cooking upgrade, XP bottles and client tooltip now use Create liquid XP. One XP point equals 1 mB. One Bottle o’ Enchanting transfers 10 mB. A ticking tank converts 20 mB of legacy XP to 1 mB of Create liquid XP. The existing `tnk_xp_bridge_remainder` key preserves fractions on the same tank upgrade. Previously converted fluid stays unchanged. Other fluids, legacy XP with custom components and external world tanks remain untouched.

Check connected filters for `create_enchantment_industry:experience`. Removing Workshop cannot undo a conversion. Restore the matching world and mod backup for a rollback.

## Build from the released base

The repository root targets an older Workshop release. This patch follows the versioned release workflow and uses the [published 1.1.21 binary](https://www.curseforge.com/minecraft/mc-mods/towns-kingdoms-workshop/files/10571956). The source snapshot is pinned to [6f61744](https://github.com/Mikaaah/Towns-and-Kingdoms-Workshop/tree/6f61744a1c9cbca0ef92063cda0ab8090e511cb7). The builder checks the base SHA-256 and compiles the new Java sources with JDK 21. Only the NeoForge metadata changes among the existing entries. The old furnace, dragon and Twilight Forest code stays byte-identical.

Use Python 3.11 or later and JDK 21. From this directory, point the commands at an installed NeoForge 21.1.267 server with the pack's mods and libraries. Neither command starts the server.

```sh
python3 build.py /path/to/towns-and-kingdoms-workshop-1.1.21-neoforge-1.21.1.jar build --instance /path/to/server --checks
python3 tests/qa/check.py build/towns-and-kingdoms-workshop-1.1.22-neoforge-1.21.1.jar --instance /path/to/server
```

For a mapped development classpath, pass `--classpath` or set `TNK_CP` in place of `--instance` for the build. Include Minecraft, NeoForge, FML, Sponge Mixin, ASM, Maven Artifact, Sophisticated Core and dependencies.

The release JAR has one mod ID, `tnkcore`. The optional `--checks` run tests the version guard and writes a separate test-only JAR. Keep `workshop-xp-checks.jar` outside distribution archives. To repeat the integration checks, put that test JAR and Workshop in a disposable NeoForge client data-generation environment with the target dependencies. Pass `--mod smoketest --server --output generated`. The client data target is needed to exercise the tooltip mixin.

## Verification

- Two builds produced the same SHA-256. Every one of the 1,266 pre-existing entries outside NeoForge metadata matched the 1.1.21 release.
- The version guard passed 11 checks covering the intended pack, absent or unsupported dependencies and a leftover standalone installation.
- The bytecode audit matched 74 member references, 11 redirected call sites, three method entry injections and two shadow members. The isolated test suite passed 20,526 assertions including 5,000 migrations with in-memory dependencies.
- The exact 1.1.22 JAR passed 2,072 assertions in headless NeoForge data generation. All six mixins applied. The test exercised real fluid registration, transfers, simulations, Mending charges, fractional remainders, bottle handling and client tooltip formatting. The data generator also logged unrelated world generation and configuration diagnostics.
- The updated dedicated mod set reached NeoForge’s help screen with the integration enabled. No player session or saved world was launched. Check an existing backpack across a relog and test a connected Create tank in a copy of the world before production use.

## Source layout

- `src/nl/townsandkingdoms/core/compat/xp/` contains the Workshop implementation and the compatibility guard.
- `resources/tnkcore.xp.mixins.json` registers five common mixins and one client mixin.
- `checks/` contains the NeoForge test mod. `tests/` contains the version, linkage and isolated transfer tests.
- `SHA256SUMS` identifies the compiled distribution JAR, which is supplied separately.
