# CubicDreams - Mob Map Icons: changelog

- **1.1.0 (2026-12-24):** works with JourneyMap too, has settings, and copes better with trouble.
  New: icons for JourneyMap in its own style, for mobs without a ready-made icon or for all; a settings screen (frames, colours, mobs to
  leave alone, chat message, JourneyMap); `/mapicons` shows the state, and every command answers; icons are made again by
  themselves when a mod's version or the chosen resource packs change.
  Fixed: the creeper's icon with Creeper Overhaul's Christmas skin, and heads of mobs whose model another mod replaces with
  GeckoLib; enemies outside the monster category had a white frame;
  14 fish of Aquaculture got a different picture when made again; a mob from a broken mod that stops halfway while it's drawn could
  crash the game, and one that crashes the game by itself did so on every join; one icon that couldn't be saved stopped all others; the pack was forced on again on every join after turning it off;
  the mod worked for nothing without a map mod; the build steps for the source didn't work on a fresh copy.
  All icons are made again once. Tested: small set with FTB Chunks alone, JourneyMap
  alone, both and neither; update from 1.0.0; mods added, removed and updated; settings changed while playing; shaders on (Iris);
  mobs made to fail on purpose. Full modpack with both maps: 986 icons, no reload, longest step 0.2 s.
- **1.0.0 (2026-12-24):** the game no longer stands still at the first join. The icons are drawn a few at a time while you
  play, and the map shows them together at the end. Drawing them all also takes less work, because the whole mob is only
  drawn when its head can't be used. Leaving the world halfway is fine: the next join makes the rest. `/mapicons regenerate`
  keeps the old icons on the map until the new ones are ready. The icons look the same as in 0.9.0.
  Tested: small set, first join, update from 0.8.0 (the icon files are identical), mobs added later, leaving halfway,
  regenerate, pack turned off by hand; full modpack, first join and map: 986 icons, no reload, longest step 0.1 s.
- **0.9.0 (2026-12-24):** no more full reload after the icons are made. Until now the game reloaded all its resources once,
  including shaders, right after the first join. Now the mod prepares its pack while the game starts and only refreshes
  the map icons. A full reload is still used if the pack was turned off or deleted. The icons look the same. The mod's
  description no longer names JourneyMap, which it doesn't support yet.
- **0.8.0 (2026-12-23):** Made ready for publishing: a new short readme, this mod's own guide, and the license texts. The game itself is unchanged from 0.7.1.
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
