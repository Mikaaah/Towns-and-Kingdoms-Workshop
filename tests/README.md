# Workshop spell balance checks

The comparison ran with Workshop 1.1.14 versus Workshop 1.1.15 in isolated NeoForge 21.1.267 dedicated servers on Java 21. The standalone spell patch was absent in both. The server configs and combat mods were pinned to TNK3 v1.1.2 R4 with the newer Workshop. The hashes in `dependencies.sha256` cover the shared mods. These were controlled combat runs. To run in a reduced pack, the test servers relaxed the nested Integrated Twilight Forest dependency checks for missing building and worldgen mods, and replaced unavailable vegetation and weathering entries in the disposable test worlds. Neither exception ships in Workshop. Client rendering, multiplayer joining and full party encounters were outside the tests.

## Results

- The fixed-input probe completed 723 primary comparisons and four immediate follow-ups. All 128 controls matched, including melee, arrows, player targets, mob spells and unarmored ordinary targets. The 380 Iron’s-based registry entries were checked as damage sources, including utility spells. Separate tests used Ars Nouveau spell and crush sources. Full absorption, invulnerability and resistance V still prevented HP loss.
- The second probe ran Iron’s level 10 Magic Missile through its actual server-side onCast method and ticked each projectile through collision. Both builds completed 24 shots with no errors. At 3× spell power the 31.5-point missile dealt 10.00 to 28.44 HP on Ignis, 5.25 to 13.13 HP on the Ender Guardian, 8.33 to 27.79 HP on the Obliterator and 8.90 to 25.85 HP on a 40-armor zombie in the Spiral Abyss dimension. These targets started about eight blocks from the caster. The Netherite Monstrosity was given three initialization ticks and an elevated aim point for its multipart hitbox.
- A third test loaded Workshop 1.1.15 and the standalone 1.0.0 spell patch together. The same 727 observations were identical to the Workshop-only 1.1.15 results. The fixed-input and projectile comparison CSVs also matched those of the standalone patch.

## Repeating the tests

Use disposable offline test worlds on loopback with the TNK3 dependencies. The probes spawn transient mobs and make a controlled player. Never put either probe in a real game or server. After setting up the libraries as described in the build instructions, run the commands below from the source root, using an absolute path for the test mods directory.

```bash
bash tests/build-probe.sh verify /absolute/path/to/diagnostic-server/mods
bash tests/build-probe.sh livecheck /absolute/path/to/diagnostic-server/mods
```

Use one `tnkcombatprobe.jar` at a time from the corresponding test folder. With identical mods and combat settings, run the test first with 1.1.14 and then with 1.1.15. Capture the console output through the TNKPROBE_DONE marker and stop each server. Compare each set of logs with the corresponding script.

```bash
python3 tests/verify/compare.py fixed-before.log fixed-after.log fixed.csv
python3 tests/livecheck/compare.py cast-before.log cast-after.log casts.csv
```

The `delta` fields measure actual HP lost. NaN records an unavailable damage event, such as a blocked hit. The `apply_` rows also invoke Iron’s damage helper, including any school modifiers. The 1,000-base-HP targets can receive additional health from TNK Progression after joining the level. The Abyss target was outside a floor encounter.
