# Project reference

[Player guide](https://github.com/Mikaaah/Towns-and-Kingdoms-Workshop/wiki) · [Release notes](https://github.com/Mikaaah/Towns-and-Kingdoms-Workshop/blob/main/CHANGELOG.md) · [Support](../SUPPORT.md)

For behavior and compatibility, use the guide matching your installed version. Include exact versions and reproduction steps when reporting a problem.

[All projects](https://mikaaah.github.io/TownsAndKingdoms/projects/) · [Discord](https://discord.gg/CRYk3uDPVt)

## Workshop 1.1.15

The release starts from the checked-in Workshop 1.1.14 JAR. Use the [Java 21 build instructions](../release/1.1.15/README.md) or run `./gradlew assembleWorkshop` with Python 3.11+ available as `python3`. The Gradle task writes to `build/libs/`. Source from older compatibility fixes is retained for reference and is already compiled into the base JAR.

GameTest runs use the complete historical source snapshot in `legacy/0.6.1/`. The current combat integration has its own [dedicated server tests](../tests/README.md).
