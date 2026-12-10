# CubicDreams - Mob Map Icons

*A small dream from the CubicDreams collection, by WickedEmbers. Made with AI tools, for fun, and free for the community.*

## Purpose
Gives every mob a picture on the FTB Chunks map (M) instead of a red or white dot. JourneyMap support is planned.
No other mods' art is shipped.

## How it works
- Client-only NeoForge mod. `/mapicons generate` (or `/mapicons generate true` to include mobs that already have an icon, for previews).
- For each living mob type it creates the mob in memory (never spawned), checks whether FTB Library already has an icon
  (`assets/ftblibrary/textures/faces/<mod>/<mob>.png|.json|.invisible`), and if not:
  1. finds the head: vanilla-style models by `HeadedModel`, `AgeableListModel.headParts()`, or a part named `head`
     (else containing "head", else "neck"); GeckoLib models by bone name, same rule;
  2. hides everything else (ModelPart.skipDraw / GeoBone.setHidden), renders off screen (256x256, the way the inventory
     draws the player), crops, re-renders to fill the canvas, shrinks to 14x14 and adds a 1-pixel dark outline (16x16);
  3. if there is no head: a whole-mob render; if nothing draws: a badge in the spawn egg's colours.
- Writes the resource pack `resourcepacks/MobMapIcons-Generated/` (FTB faces only for mobs without an icon),
  `mobmapicons/report.csv` and previews in `mobmapicons/preview/{head,body,side,final}/`.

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
**Option A: just the icons (no mod).** Use the ready-made pack `MobMapIcons-ATM10-8.6.zip` from the release.
1. Copy it to your instance's `resourcepacks/` folder.
2. In game: Options → Resource Packs → move "MobMapIcons-ATM10-8.6" to the right (Selected) → Done.
3. Open the map with M. Undo: move the pack back to the left, or delete the zip.
It matches ATM10 8.6 plus the extra mob mods it was made with (see Technical notes); new or changed mods are not covered.

**Option B: the generator mod (re-make icons after mods change).**
1. Copy `cubicdreams_mob_map_icons-1.21.1-<version>.jar` to `mods/`. It is client-only; a server doesn't need it.
2. In a world, type `/mapicons generate`. It makes icons for every mob that has none yet and prints how many.
   `/mapicons generate true` also re-renders mobs that already have icons (only for the previews; their icons are not replaced).
3. Options → Resource Packs → select "Mob Map Icons: generated icons" (the folder `MobMapIcons-Generated`). After a later
   regenerate, press F3+T to reload it.
4. Remove the mod again if you like: the pack keeps working without it.

**What it changes in your instance:** `mods/cubicdreams_mob_map_icons-…jar` (you add it), `resourcepacks/MobMapIcons-Generated/` and
`mobmapicons/` (report and previews; each run deletes and rewrites both), and the selected-pack list in `options.txt`
when you turn the pack on. Nothing else, no network, no config file. **Undo:** turn the pack off, then delete the jar and
both folders. No restart beyond the normal one for removing a mod.

**Test runs (developers):** small set: mods in `run/mods/`, then
`MMI_AUTORUN=true LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient`
(creates/opens the world `iconworld`, runs `/mapicons generate true`, quits). Add `MMI_MAPCHECK=true` (and optionally
`MMI_CHECKMOBS=mod:mob,...`) to also summon mobs and screenshot the FTB Chunks map into `run/screenshots/`.
Full pack: the dev client can't load ATM10 (mixins that target lambda names fail in the decompiled dev game), so use a
real client with portablemc 5.0.6 (`python3 -m venv pmc && pmc/bin/pip install portablemc==5.0.6`), a game folder with
the server pack's `mods/ config/ kubejs/ defaultconfigs/` plus the extra mods and the release jar, minus `IrisSearch-1.8.4-neoforge.jar`
(needs Iris, which is client-only), and:
`LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1280x720x24" pmc/bin/portablemc --main-dir <dir> start neoforge::21.1.266 -u Dev --jvm-arg=-Xmx8G --jvm-arg=-Dcubicdreams_mob_map_icons.autorun=true`
Contact sheet: `python3 -I tools/sheet.py <game dir>/mobmapicons out.png [missing|all]` (needs Pillow).

## Changelog
- **0.2.0 (2026-12-10):** first release. Tested on the full ATM10 8.6 pack (798 new icons). The test autorun now goes through
  the real `/mapicons generate true` chat command; the mod logs its version at start. Ships with a ready-made ATM10 8.6 pack.
  Also in this version (from the 0.1.x work-in-progress builds): FTB Chunks map screenshot check in a dev-only source set;
  full-pack runs moved from the dev client to a real NeoForge client (portablemc) after the dev client failed on an
  Accessories mixin. Not done yet (planned): JourneyMap icons, an override folder for hand-made icons.
- **0.1.1 (work in progress, 2026-12-10):** flat mobs (butterfly, ray, starfish, clam, mole) were edge-on from the front and drew as thin lines or nothing; when the 3/4 view is at least 3 times wider than tall (outline not counted), a view from above (pitch -70°) is used.
- **0.1.0 (work in progress, 2026-12-10):** first working generator. Head render with whole-mob and egg fallbacks; FTB Chunks pack;
  "neck" added as a head fallback after Naturalist's lion came out as a whole body. Not yet tested in a real FTB Chunks map screen.

## Technical notes
- Release 0.2.0 was built and tested against: Minecraft 1.21.1, NeoForge 21.1.266, ATM10 8.6 server pack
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

## License
LGPL-3.0-or-later. The texts are in `COPYING.LESSER` and `COPYING`.

---

This mod was dreamed up and shaped by me, first for my own world and the friends I play with. It's a passion project, and I want to share it with the world in the hope that someone finds some joy in it.

I made it with AI tools, which did much of the heavy lifting: most of the code, textures and texts come from them. The direction and the play-testing are mine, and so are most of the ideas.

This mod is made purely for entertainment. If you recognize your own work in here, please tell me in an [issue on GitHub](https://github.com/WickedEmbers/cubicdreams-mob-map-icons/issues), and I'll credit or remove it.

Free and open under LGPL 3.0: use it, change it, carry it on, and keep it open for others.

– WickedEmbers

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
