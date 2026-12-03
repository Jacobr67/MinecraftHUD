#!/bin/sh
# Builds Minecraft HUD 0.2.0. The same jar is used for the regular game and the Steam beta;
# only mod.json changes (see beta/mod.json).
# GAME_JAR = a local copy of the game jar (libGDX classes, not redistributed).
# LOADER_JAR = EdenModLoader.jar 0.9.6+.
set -e
cd "$(dirname "$0")"
: "${GAME_JAR:?}" "${LOADER_JAR:?}"
rm -rf build
mkdir -p build/classes
javac --release 17 -encoding UTF-8 -Xlint:-options -d build/classes -cp "$GAME_JAR:$LOADER_JAR" $(find src -name '*.java')
jar --create --file build/minecraft-hud.jar -C build/classes .
echo "Built build/minecraft-hud.jar"
echo "Package with textures/, LICENSE, README.md and either mod.json (1.11) or beta/mod.json (1.11d) into C:\\EdenMods\\mods\\minecraft-hud or C:\\EdenMods [BETA]\\mods\\minecraft-hud."
