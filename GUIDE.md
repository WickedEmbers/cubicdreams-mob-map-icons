# CubicDreams - Mob Map Icons: guide

Everything about version 1.0.0, for players and for anyone who wants to build or change the mod. The short version is in the [readme](README.md), and the history is in the [changelog](CHANGELOG.md).

## Purpose
Gives every mob a picture on the FTB Chunks map (M) instead of a red or white dot. JourneyMap support is planned.
No other mods' art is shipped.

## How it works
- Client-only NeoForge mod. Every time you join a world (single player or server), it waits 2 seconds, then works through
  the mobs a few at a time (at most about 6 ms per game tick, but at least one mob), so the game keeps running:
  1. goes through every mob type the game knows (so it adapts to whatever mods are installed) and skips those that
     already have an FTB Chunks icon (from FTB Library, a mod or another resource pack) or were made in an earlier run;
  2. for each remaining mob, creates it in memory (never spawned), finds the head: vanilla-style models by
     `HeadedModel`, `AgeableListModel.headParts()`, or a part named `head` (else containing "head", else "neck");
     GeckoLib models by bone name, same rule; hides everything else, renders off screen (256x256, the way the inventory
     draws the player), crops, re-renders to fill the canvas, shrinks to 14x14 inside a 1-pixel square frame (16x16), see-through:
     **red frame for hostile mobs** (mob category MONSTER, FTB's own rule for red dots), **white for all others**;
     no head: a whole-mob view (from above if the mob is flat, like a butterfly); nothing drawn: a spawn-egg-colour badge;
  3. writes the new icons into the resource pack folder `resourcepacks/MobMapIcons-Generated/`
     (`assets/ftblibrary/textures/faces/<mod>/<mob>.png`, where FTB Library looks for mob faces);
  4. if new icons were made, has FTB Library read its list of mob icons again. Shaders, sounds and the other textures
     aren't touched. Nothing new: nothing happens, no chat message.
- This works because the mod makes its empty pack and turns it on while the game starts, before the game loads its
  resources (`AutoIcons.prepare`). It adds the pack to `resourcePacks` in `options.txt` only when the folder is new.
- A full resource reload (like F3+T, with shaders) is only the fallback: when the pack was turned off or deleted while
  the game ran, or when a future FTB Library changes how it loads icons. The log says which way was used.
- First join on a new instance: the icons are drawn while you play. In the full modpack (986 icons) that took about
  20 to 30 s on a test computer without a graphics card, and no single step took longer than about 0.1 s. After that a
  join costs almost nothing, until mods change.
- Leaving the world stops the work. Finished icons are kept, and the next join makes the rest.
- When all icons are made again (`/mapicons regenerate`, or a new icon style), they are first made in `mobmapicons/new-icons/`
  and swapped in at the end, so the map keeps its old icons until then.
- Mobs that already have an FTB Chunks icon (FTB's own vanilla faces, mods like CubicDreams - Fairy Companion, other packs) get the
  same ring, written into our pack (which sits above them):
  - picture icons (`.png`): scaled up by a whole number to about 14 pixels (sharp pixel art) and framed;
  - live icons (`.json`, cut from the mob's own skin as it is drawn, so sheep colours, cat and villager variants keep
    working): the json is kept and FTB's layer feature (`children`) adds a ring texture on the face's outer edge;
  - a json with no face cut-out but a picture gets that picture framed; `.invisible` markers are left alone.
- FTB Chunks always draws a half-black box behind every mob icon; the see-through parts of these icons show it.
  (A pale opaque tile hiding it was tried in a mockup; the see-through look was preferred.)
- The pack folder holds `mobmapicons-style.txt`. When a newer version changes the look, it notices the old style and
  remakes all icons once on the next join.
- `/mapicons generate` does the same by hand; `/mapicons regenerate` makes them all again.
- A short report of the last run is in `mobmapicons/report.csv`.

## Dependencies and environment
| Item | Version |
|---|---|
| Minecraft / NeoForge | 1.21.1 / 21.1.266 |
| Java | 21 (OpenJDK 21) |
| Gradle wrapper / ModDevGradle | 9.2.1 / 2.0.149 |
| GeckoLib (compile only, optional at runtime) | 4.9.3 (Modrinth), copy to `libs/` |
| FTB Library / FTB Chunks (target maps) | 2101.1.39 / 2101.1.24 |

## Setup
Build from scratch (Linux, Java 21):
1. Get the source of this repository and open its folder.
2. GeckoLib for compiling only: download `geckolib-neoforge-1.21.1-4.9.3.jar` from Modrinth (project `geckolib`) and
   `mkdir -p libs && cp geckolib-neoforge-1.21.1-4.9.3.jar libs/`
3. `./gradlew --no-daemon --max-workers=2 build -x test` → `build/libs/cubicdreams_mob_map_icons-1.21.1-<version>.jar`

Keep a local copy of: the mod file, the source, the GeckoLib 4.9.3 jar, and the ATM10 8.6 server pack if you want to repeat the full-pack test.

## Usage
**Install on a clean instance**
1. Close the game. Copy `cubicdreams_mob_map_icons-1.21.1-<version>.jar` into the instance's `mods/` folder. Every player who wants icons needs it; a server doesn't.
2. Start the game and join a world. The icons are made while you play, then the chat says how many
   there are. Open the map with M.
3. Nothing else to do. When mods are added or updated, the next join fills in the new mobs.

**What it changes in your instance:** `resourcepacks/MobMapIcons-Generated/` (icons it made), `mobmapicons/report.csv`
(last run), and one entry `"file/MobMapIcons-Generated"` added to `resourcePacks` in `options.txt`. No network, no
config file, nothing else. **Undo:** Options → Resource Packs → move "MobMapIcons-Generated" to the left; close the
game; delete the jar from `mods/`, the folder `resourcepacks/MobMapIcons-Generated/` and the folder `mobmapicons/`.
If you delete the folder without turning the pack off first, Minecraft just drops the missing pack from `options.txt`
on the next start. Without the mod but with the folder, the icons keep working (they just stop updating).

**Test runs (developers):** small set: mods in `run/mods/`, then
`MMI_AUTORUN=true LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient`
(creates/opens the world `iconworld`, lets the automatic run happen, waits for a reload if there is one, quits). Add `MMI_MAPCHECK=true` (and optionally
`MMI_CHECKMOBS=mod:mob,...`) to also summon mobs and screenshot the FTB Chunks map into `run/screenshots/`.
Full pack: the dev client can't load ATM10 (mixins that target lambda names fail in the decompiled dev game), so use a
real client with portablemc 5.0.6 (`python3 -m venv pmc && pmc/bin/pip install portablemc==5.0.6`), a game folder with
the server pack's `mods/ config/ kubejs/ defaultconfigs/` plus the extra mods and the release jar, minus `IrisSearch-1.8.4-neoforge.jar`
(needs Iris, which is client-only), and:
`LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1280x720x24" pmc/bin/portablemc --main-dir <dir> start neoforge::21.1.266 -u Dev --jvm-arg=-Xmx8G --jvm-arg=-Dcubicdreams_mob_map_icons.autorun=true`
Contact sheet: `python3 -I tools/sheet.py <game dir>/mobmapicons out.png [missing|all]` (needs Pillow).

## Technical notes
- Releases 0.2.0 and 0.3.0 were built and tested against: Minecraft 1.21.1, NeoForge 21.1.266, ATM10 8.6 server pack
  (`ServerFiles-8.6.zip`, SHA-256 394e4b38…c963c894, CurseForge file 9620727) plus extra mob mods: Born in Chaos 1.7.6,
  Critters and Companions 2.7.0, Naturalist 2.0.7, Doggy Talents Next 1.19.1, Illager Invasion 21.1.6 (+ Puzzles Lib 21.1.66),
  Ribbits 4.1.6, Golem Overhaul 1.1.1, Guard Villagers 2.4.12 (all from Modrinth). Not covered: Ghosts 1.4.0 (not on Modrinth),
  CubicDreams - Fairy Companion (has its own icons).
- Ten entities get no icon in ATM10 8.6, mostly invisible helpers (twilightforest:plateau_boss, create:package, iceandfire:dragon_egg…);
  they keep FTB's default dot.
- Copyright: the mod ships no art from other mods; icons are made on the player's machine. The generated pack contains
  pictures derived from other mods' textures: fine for personal use, don't publish it.
- Built against the versions in the table. Game runs with Mojang names, so reflection on `ModelPart.children`,
  `LivingEntityRenderer.layers` and `AgeableListModel.headParts/bodyParts` uses those names.
- `Screenshot.takeScreenshot` forces alpha to 255; the code reads the off-screen texture itself with `downloadTexture(0, false)`.
- JourneyMap 6.0.9 looks for `<mob>_outlined.png` (its docs say `_outline.png`; the jar wins).
