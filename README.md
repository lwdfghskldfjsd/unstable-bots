# Unstable Bots (Fabric 1.21.11)

Needs: Fabric Loader, Fabric API, **Carpet mod** (fabric-carpet for 1.21.11) on the server/singleplayer world.

## Build
- Java 21 + Gradle: `gradle build`  (or open in IntelliJ and run the `build` task)
- Jar: `build/libs/unstable-bots-1.0.0.jar`  (not the `-sources` one)
- If a dependency version is "not found", edit `gradle.properties` with the versions from https://fabricmc.net/develop/
- No GitHub/Gradle setup? Push this folder to GitHub: the included Action builds the jar for you (Actions tab > artifact).
- Easiest fallback: generate a blank 1.21.11 template at https://fabricmc.net/develop/template/ and copy this project's `src/` folder into it.

## Use
1. Press **K** (rebind in Controls > Unstable Bots).
2. Click "Your team" to cycle: No Team / Null / LAW / Clowpierce. Bots of your team won't attack you.
3. Choose which team to spawn, type an amount, press Spawn. Bots appear around you.
4. Different teams fight each other automatically; anyone not on a bot's team (including you) is an enemy.
5. "Remove all bots" kills every bot.

Note: any player with the mod can use the menu. On a public server add your own op check.
