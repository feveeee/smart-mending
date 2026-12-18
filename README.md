# Smart Mending (Fabric, Minecraft 1.21.11)

* piece with Mending    -> number of Bottles o' Enchanting needed to reach the target durability
* piece without Mending -> red cross X

Keys: J = toggle labels, K = cycle target durability (50 / 75 / 90 / 100 %).

## Build
Copy the Gradle wrapper from the official Fabric example mod (or run `gradle wrapper`), then
`./gradlew build`. The jar ends up in `build/libs/`.
If a version in `gradle.properties` doesn't resolve, take the current one from https://fabricmc.net/develop/

## Getting the .jar without installing anything
Push this folder to a new GitHub repository. The workflow in `.github/workflows/build.yml` builds the mod:
Actions tab -> latest "build" run -> download the `smart-mending-jar` artifact -> use `smart-mending-1.1.0.jar`
(not the `-sources` one). Put that jar in your `mods` folder next to Fabric API and uku's Armor HUD.
