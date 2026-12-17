# Workshop 1.1.15

Use Minecraft 1.21.1 and NeoForge 21.1.267 in TNK3. Replace the previous Workshop JAR in the server and client mods folders and restart. For single-player, update the local instance. Remove the standalone TNK Spell Balance JAR if installed. Workshop defers to the standalone mod if it remains, preventing duplicate armor recovery and config registration.

## Spell balance

The server reads `config/tnk-spell-balance.toml`. Existing settings carry over. Restart after editing.

| Setting | Default | Effect |
| --- | ---: | --- |
| `armorRecovery` | 0.50 | Recovers half the damage armor prevented on player spell hits against hostile mobs. |
| `bossAndAbyssRecovery` | 0.75 | Recovers three quarters against tagged bosses, Cataclysm and Legendary Monsters enemies, and enemies in the Spiral Abyss. |
| `spellCapMultiplier` | 2.0 | Allows up to twice the original Cataclysm or Legendary Monsters per-hit cap. A value of 1 keeps the original cap. |
| `spellCapHealthFraction` | 0.05 | Stops cap increases at 5% of maximum health. A higher native cap stays intact. |

A 20-point spell against 40 armor previously dealt 4 HP. Under the tested TNK3 settings it deals 12 HP in the Overworld and 16 HP in the Abyss, before any other encounter-specific effects. The patch restores part of the damage lost to armor. It leaves armor-bypassing hits alone at this step.

The ceiling for supported bosses is `max(native, min(native × multiplier, maxHP × fraction))`. The spell must still supply the damage. Cataclysm charges its normal rolling budget before permitting the scaled hit, so the change can increase effective burst DPS. Rapid follow-ups may still round to zero when that budget is exhausted. Separate spell budgets, resistances, phases, shields and range checks remain in force. The pack's Abyssal Rejection setting can still reduce damage by 60% on floors 5 and 6 until that player has defeated the species outside the Abyss.

The damage source must belong to a real server player. The patch recognizes Iron’s Spell DamageSource and derivatives, Ars Nouveau spell sources, non-vanilla magic tags and selected attacks that use a different source. Unattributed damage and attacks made by summoned mobs may be outside its scope. The previous shield and Mob Jar fixes remain part of Workshop.

## Rebuild from the release base

This incremental build starts from the exact published Workshop 1.1.14 JAR. The full 1.1.14 Java project is unavailable. The assembler verifies the base SHA-256, compiles only the new spell classes and checks all 1,228 original entries other than the NeoForge metadata byte for byte. It preserves the nested Integrated Twilight Forest 0.2.8 JAR. All third-party mod dependencies are unchanged. Recheck mixin targets if upgrading Cataclysm 3.33 or Legendary Monsters 2.2.4.

Use a full JDK 21, Bash, unzip, Python 3.11+ and a NeoForge 21.1.267 dedicated server installation. From a clean source directory, link the server libraries and extract its bundled MixinExtras. Pass the original 1.1.14 JAR as the argument to the build script. In a repository checkout that JAR lives under `release/1.1.14/`.

```bash
ln -s /absolute/path/to/neoforge-server/libraries libraries
unzip -p libraries/net/neoforged/neoforge/21.1.267/neoforge-21.1.267-universal.jar META-INF/jarjar/mixinextras-neoforge-0.5.5.jar > mixinextras.jar
bash build.sh release/1.1.14/towns-and-kingdoms-workshop-1.1.14-neoforge-1.21.1.jar
```

The build writes to `out/` and refuses to replace an existing release file. Test probes are separate from the shipped mod. See `tests/README.md` for the server comparisons.
