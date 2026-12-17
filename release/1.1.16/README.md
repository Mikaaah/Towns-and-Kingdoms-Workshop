# Workshop 1.1.16 • Builder’s Brush

Minecraft 1.21.1 · NeoForge 21.1.267 · Java 21

Only the nine material squares in the upper Brush palette change. The original 1.1.15 player inventory, hotbar, Satchel screen and all gameplay code are intact.

Replace the previous Workshop JAR with this corrected build. Disable any earlier preview pack that supplies the inventory texture. On Workshop 1.1.15 you can instead use the corrected resource pack alone.

## Rebuild

Extract the source patch at the root of Mikaaah/Towns-and-Kingdoms-Workshop at commit 134e37f0c8a1c8e3e5788d4d30868fd617e85005. The assembly process retains the repository’s pinned 1.1.14 base and spell balance source. The only texture the assembler replaces is assets/tnkcore/textures/gui/cleanlook/slot.png.

The sprite is 21×22. Its item area starts at (2, 2) and is 16×16. The PNG is included. To reproduce it and build the mod, run

```bash
java -Djava.awt.headless=true tools/KitPanelArt.java src/main/resources/assets/tnkcore/textures/gui/cleanlook
./gradlew assembleWorkshop
```

## Visual check

Set ASM_CP to the classpath for ASM and ASM Commons 9.10.1 and run

```bash
bash tests/kit-gui/check.sh "$ORIGINAL_115_JAR" "$CORRECTED_116_JAR" preview.png
```

The check compares each archive entry, exercises both original background renderers against a CPU drawing target, and rejects any changed pixel outside the nine Brush sprites. The comparison uses empty slots, illustrative text and sample weights. It does not launch a graphical Minecraft client.
