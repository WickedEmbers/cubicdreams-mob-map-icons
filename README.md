# CubicDreams - Mob Map Icons

*A small dream from the CubicDreams collection, by WickedEmbers. Made with AI tools, for fun, and free for the community.*

## Purpose
Gives every mob a picture on the FTB Chunks map (M) instead of a red or white dot. JourneyMap support is planned.
No other mods' art is shipped.

## How it works
- Client-only NeoForge mod. Every time you join a world (single player or server), it waits 2 seconds, then:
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
  4. if the pack is off, turns it on (this adds it to `resourcePacks` in `options.txt`) and reloads resources;
     if it was on and new icons were made, reloads resources. Nothing new: no reload, no chat message.
- First join on a new instance: about 10 s of rendering, then one resource reload (like F3+T). After that a join costs
  a fraction of a second, until mods change.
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
- `/mapicons generate` does the same by hand; `/mapicons regenerate` deletes the pack's icons and makes them all again.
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
2. Start the game and join a world. After a few seconds the chat says how many icons were made, and the game
   reloads resources once (the loading bar). Then open the map with M.
3. Nothing else to do. When mods are added or updated, the next join fills in the new mobs.

**What it changes in your instance:** `resourcepacks/MobMapIcons-Generated/` (icons it made), `mobmapicons/report.csv`
(last run), and one entry `"file/MobMapIcons-Generated"` added to `resourcePacks` in `options.txt`. No network, no
config file, nothing else. **Undo:** Options → Resource Packs → move "MobMapIcons-Generated" to the left; close the
game; delete the jar from `mods/`, the folder `resourcepacks/MobMapIcons-Generated/` and the folder `mobmapicons/`.
If you delete the folder without turning the pack off first, Minecraft just drops the missing pack from `options.txt`
on the next start. Without the mod but with the folder, the icons keep working (they just stop updating).

**Test runs (developers):** small set: mods in `run/mods/`, then
`MMI_AUTORUN=true LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient`
(creates/opens the world `iconworld`, lets the automatic run happen, waits for the reload, quits). Add `MMI_MAPCHECK=true` (and optionally
`MMI_CHECKMOBS=mod:mob,...`) to also summon mobs and screenshot the FTB Chunks map into `run/screenshots/`.
Full pack: the dev client can't load ATM10 (mixins that target lambda names fail in the decompiled dev game), so use a
real client with portablemc 5.0.6 (`python3 -m venv pmc && pmc/bin/pip install portablemc==5.0.6`), a game folder with
the server pack's `mods/ config/ kubejs/ defaultconfigs/` plus the extra mods and the release jar, minus `IrisSearch-1.8.4-neoforge.jar`
(needs Iris, which is client-only), and:
`LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 1280x720x24" pmc/bin/portablemc --main-dir <dir> start neoforge::21.1.266 -u Dev --jvm-arg=-Xmx8G --jvm-arg=-Dcubicdreams_mob_map_icons.autorun=true`
Contact sheet: `python3 -I tools/sheet.py <game dir>/mobmapicons out.png [missing|all]` (needs Pillow).

## Changelog
- **0.7.1 (2026-12-16):** pig, villager and cow (live json icons) had their ring but no dark rim
  around it. The ring layer sat just outside the face, exactly over FTB's dark box margin. It now lies on the face's
  outer edge, so the dark rim shows around it like on every other icon. Style "6-ring-all-inside" (remade once).
  Tested: small set, FTB map screenshot (pig, villager, cow, sheep, creeper, chicken, cat now match the others).
  Full-pack run skipped: only the ring layer's position changed.
- **0.7.0 (2026-12-16):** rings on every icon, so vanilla mobs (sheep, creeper) and CubicDreams - Fairy Companion match.
  Existing picture icons are framed; live json icons keep working and get a ring layer (checked in FTB Library
  2101.1.39's code: layers may use their own texture and are drawn in face pixels with a whole-pixel offset, so the
  ring texture is made 2-4 times finer to keep the ring as thin as ours). Baking live icons into fixed pictures was
  the fallback (would lose variants); not needed so far. Style "5-ring-all", so older packs are remade once.
  Tested: small set with CubicDreams - Fairy Companion 1.0.0 (FTB map screenshot: creeper/spider/enderman red, pig/villager/cat/
  chicken white); full ATM10 8.6 client + CubicDreams - Fairy Companion: first join 798 drawn + 160 existing framed, one reload, no
  icon load errors; next join nothing new, no reload.
- **0.6.0 (2026-12-12):** square ring, picked from three previews on the desert map (dark box + red/white ring; plain
  icon as in 0.5.0; face zoomed to fill the square like vanilla, which cut off odd-shaped mobs and lost the hostile cue).
  FTB's dark box stays, and a 1-pixel red (hostile) or white (other) square frame sits at its edge
  around a 14x14 see-through picture. Older packs are remade once on the next join (style "4-ring"). Tested: small set
  in the dev client, 0.5.0 pack remade (149 icons), FTB map screenshot matches the preview. Full-pack run skipped (only
  the final drawing step changed).
- **0.5.0 (2026-12-12):** no outline. In a play-test the red/white outlines looked out of place (a red/white
  square was considered, then rejected): icons are now the plain mob picture, 16x16, see-through. Older packs are remade
  once on the next join (style "3-no-outline"). Tested: small set in the dev client, old 0.4.0 pack remade (149 icons),
  FTB map screenshot. Full-pack run skipped (same code path as 0.4.0, only the outline step removed).
- **0.4.0 (2026-12-11):** in a play-test icons were hard to tell apart on FTB's dark boxes and lacked the
  red (hostile) vs white (other) cue of the old dots. The dark outline is now red for hostile mobs and white for others;
  egg badges get the same outline. Packs from older versions are remade once automatically (style marker file).
  Options shown in a mockup: coloured outline, see-through (chosen); pale tile with coloured frame (hides FTB's box; first
  picked, then dropped for the outline); a mixin removing FTB's box was not offered (patches another mod, breaks on updates).
  Tested: small set with a real FTB map screenshot; full ATM10 8.6 client: a 0.3.0 pack was remade (798 icons, one reload),
  next join 0 new in 0.2 s, no reload.
- **0.3.0 (2026-12-10):** automatic, with no command and no F3+T: on every world join it now makes icons only for
  mobs that have none, keeps earlier icons (no longer wipes the pack each run), turns its pack on if needed and reloads
  only when something changed. Icons from our own pack no longer count as "already has an icon". Commands are now
  `/mapicons generate` (fill gaps) and `/mapicons regenerate` (start over); `generate true` is gone. The ready-made
  ATM10 8.6 pack is no longer shipped: the mod builds the right pack for whatever is installed. Previews are only
  written in test runs. Tested on the full ATM10 8.6 client: first join 798 icons in 8.5 s, pack turned on, one reload;
  second join 0 new in 0.2 s, no reload.
- **0.2.0 (2026-12-10):** first release. Tested on the full ATM10 8.6 pack (798 new icons). The test autorun now goes through
  the real `/mapicons generate true` chat command; the mod logs its version at start. Ships with a ready-made ATM10 8.6 pack.
  Also in this version (from the 0.1.x work-in-progress builds): FTB Chunks map screenshot check in a dev-only source set;
  full-pack runs moved from the dev client to a real NeoForge client (portablemc) after the dev client failed on an
  Accessories mixin. Not done yet (planned): JourneyMap icons, an override folder for hand-made icons.
- **0.1.1 (work in progress, 2026-12-10):** flat mobs (butterfly, ray, starfish, clam, mole) were edge-on from the front and drew as thin lines or nothing; when the 3/4 view is at least 3 times wider than tall (outline not counted), a view from above (pitch -70°) is used.
- **0.1.0 (work in progress, 2026-12-10):** first working generator. Head render with whole-mob and egg fallbacks; FTB Chunks pack;
  "neck" added as a head fallback after Naturalist's lion came out as a whole body. Not yet tested in a real FTB Chunks map screen.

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

## License
LGPL-3.0-or-later. The texts are in `COPYING.LESSER` and `COPYING`.

---

This mod was dreamed up and shaped by me, first for my own world and the friends I play with. It's a passion project, and I want to share it with the world in the hope that someone finds some joy in it.

I made it with AI tools, which did much of the heavy lifting: most of the code, textures and texts come from them. The direction and the play-testing are mine, and so are most of the ideas.

This mod is made purely for entertainment. If you recognize your own work in here, please tell me in an [issue on GitHub](https://github.com/WickedEmbers/cubicdreams-mob-map-icons/issues), and I'll credit or remove it.

Free and open under LGPL 3.0: use it, change it, carry it on, and keep it open for others.

– WickedEmbers

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
