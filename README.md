# Rustfall

Private development workspace for RustfallCore, the Rustfall PvPvE plugin for Paper 1.21.11. Use a separate server for testing. Nothing here deploys automatically.

**Starting point · 0.7.106 recovered.** The installed JAR was the only current copy of the code available. Java was reconstructed with Vineflower 1.12.0, with type and overload fixes for Java 21. Original comments and many local names were lost. The rebuild matched the 110 class filenames and 1,952 non-synthetic field and method signatures. These checks do not demonstrate identical gameplay. Keep the original JAR until a staging match passes. If original 0.7.106 sources surface, compare them on a branch before replacing recovered code.

## Get started

Clone the private repository and use JDK 21. From the repository root, choose a build path.

**With an existing Paper install** use the server folder containing `libraries` and `plugins`. With this checkout directly under the server folder, run

```powershell
java tools/LocalBuild.java ..
```

This compiles against the local Paper API, WorldEdit and WorldGuard, runs the gameplay checks and writes `target/RustfallCore-0.7.106-local.jar`. Replace `..` with a quoted path if the server is elsewhere.

**With Maven** use a clean clone and Maven 3.9+ on JDK 21.

```shell
mvn clean package
java -cp "target/classes:target/test-classes" rustfall.GameplayChecks
```

On Windows use a semicolon between the class directories. The Maven output is `target/RustfallCore-0.7.106-recovered.jar`. Both initial builds retain version 0.7.106 inside the plugin descriptor. The automated checks cover grace timing, Guardian health and per-target rocket limits. GitHub Actions also validates the asset JSON.

## Where to edit

| Path | Purpose |
| --- | --- |
| `src/main/java/rustfall/` | Plugin code. Start with RustfallCore, Arsenal, RangedSoldier, Objectives and ResourceGenerators. |
| `src/main/resources/` | Plugin descriptor and bundled defaults. |
| `config/` | Map-specific RustfallCore, WorldGuard and BetterModel setup examples. |
| `models/` | Editable Blockbench models for BetterModel. Coordinate before editing the same model. |
| `resource-pack/` | Editable Rustfall and Minecraft assets, shaders, audio, metadata and attribution. |
| `tools/` | Local plugin and resource-pack builds. |
| `src/test/` | Server-free regression checks. |

## Staging server

The baseline used Paper 1.21.11 build 132, BetterModel 2.0.1, WorldEdit 7.4.2 and WorldGuard 7.0.15. The host also had Citizens 2.0.41 build 4111, Shopkeepers 2.26.0 and WeaponsUltimate 1.1.0-RELEASE. Install third-party software from its maintainers. No third-party plugin binaries or runtime databases are included.

1. Back up the test world, configs and plugin versions. Stop the test server before replacing files. Install only one RustfallCore JAR.
2. For a blank world, start with the bundled defaults. For the matching Rustfall map, review `config/RustfallCore/config.example.yml` against `plugins/RustfallCore/config.yml`. The example omits player preferences and starts with automatic matches and admin weapon testing disabled. It contains map coordinates, spawn IDs, item serials and breach world IDs. Check these against your copy of the world.
3. Review `config/worldguard-regions.example.yml` against `plugins/WorldGuard/worlds/world/regions.yml`. Preserve local region ownership. Recreate NPCs and shops on the test server as needed. Use `config/shop-recipes.example.yml` to review the eight admin shops and 139 trades. Apply changes through the Shopkeepers editor. This catalog omits NPC bindings and is not a save file. Merge `config/WeaponsUltimate.overrides.yml` into the default WeaponsUltimate configuration if you use that plugin.
4. Follow the pack steps below and restart. Check the console and `/rustfall help`. Test both teams, a respawn, the 15-minute grace period, PvP, enemy movement and drops, generators, traders, both prerequisite objectives, the final unlock and both Guardian phases.

## Build the player resource pack

1. Review `config/BetterModel.example.yml` against `plugins/BetterModel/config.yml`. Copy the contents of `models/` to `plugins/BetterModel/models/` on the staging server. Start it to generate a fresh `plugins/BetterModel/build.zip` with both modern and legacy assets.
2. From this repository run `java tools/BuildPack.java "../plugins/BetterModel/build.zip"`, adjusting the path for your staging server. The tool combines the export with `resource-pack/` and prints the SHA-1 of `target/Rustfall-Assets.zip`.
3. Test the ZIP with a clean client. For server delivery, use an authorized direct download URL accessible to players and set `resource-pack` and `resource-pack-sha1` together in the host's private `server.properties`. Private GitHub assets may require login. Keep server settings outside Git.

The baseline pack identifies itself as 0.7.101. Its deployed SHA-1 was `7c79d25edef9d3e11d86ea2947d05236b78fc099`. All 7,053 files in the initial rebuilt pack matched the deployed contents. Always use the new ZIP's own hash.

## Collaboration and releases

Follow [CONTRIBUTING.md](CONTRIBUTING.md) for branches, pull requests, versioning and rollback. Keep this repository private. Review the credit and asset notes under `resource-pack/` before sharing with collaborators or redistributing. Third-party artwork remains subject to its original permissions.

Original server JAR SHA-256 for comparison: `f65ca9bba41655e166c6d4ece3736fe04610f5c3a419e5aaee8bc9f71fd1871a`.
