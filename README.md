# CubicDreams - Mob Map Icons

<img src="docs/images/logo.png" alt="Logo of Mob Map Icons" width="160">

*A small dream from the CubicDreams collection, by WickedEmbers. Made with AI tools, for fun, and free for the community.*

Gives every mob its own picture on the map, instead of a red or white dot. Works with FTB Chunks and JourneyMap. For Minecraft 1.21.1 (NeoForge).

![Above: FTB Chunks on its own, with dots. Below: the same map with an icon for every mob.](docs/images/before-and-after.png)

*Before and after, on the FTB Chunks map.*

## What it does

- When you join a world, the mod looks for mobs that have no map icon yet and draws one from the mob's own head. That works for mobs from other mods too.
- **Red frame:** hostile. **White frame:** everything else. (On JourneyMap, the marker itself has the colour.)
- **On JourneyMap**, mobs without a ready-made icon get one in JourneyMap's own style. JourneyMap already has good icons for Minecraft's own mobs, so those stay, unless you choose otherwise in the settings.
- **The first time you join a world**, the icons are made in the background while you play, and they all appear on the map together when they're done. A message in the chat tells you. After that it only works when new mobs appear, for example after you add a mod, or when a mod or resource pack changes how they look.
- `/mapicons` tells you what's going on, `/mapicons generate` fills in missing icons by hand, and `/mapicons regenerate` makes them all again.
- Frames, colours and more can be changed under Mods, Mob Map Icons, Config.

The icons are made on your own computer, from the mods you have. They're saved as a resource pack called "MobMapIcons-Generated". Please don't share that pack, because the pictures in it come from other people's mods.

The details are in the [guide](GUIDE.md).

## Pictures

![The FTB Chunks map with an icon for every mob](docs/images/map-with-icons.png)

*Every mob has its own icon. Red frames are hostile, white frames are everything else.*

![The minimap with mob icons](docs/images/minimap.png)

*They're on the minimap too, shown larger than usual here.*

![JourneyMap with mob icons in its markers](docs/images/journeymap.png)

*On JourneyMap, zoomed in.*

The mobs are from Minecraft, Naturalist, Twilight Forest, Critters and Companions, and Creeper Overhaul.

## Install

1. You need Minecraft 1.21.1 with NeoForge 21.1.266 or a newer 21.1 version and at least one of these maps: [FTB Chunks](https://www.curseforge.com/minecraft/mc-mods/ftb-chunks-forge) or [JourneyMap](https://www.curseforge.com/minecraft/mc-mods/journeymap).
2. Download the newest file from [Releases](https://github.com/WickedEmbers/cubicdreams-mob-map-icons/releases/latest) and put it in your `mods` folder.
3. Only players who want the icons need it. A server doesn't.

The guide explains how to remove it again, including the icons it made.

## Questions and bugs

Please open an [issue on GitHub](https://github.com/WickedEmbers/cubicdreams-mob-map-icons/issues). Everything there is public, so leave out private details.

## Build it yourself

You need Java 21. Run `./gradlew build`; the mod file appears in `build/libs/`. More is in the [guide](GUIDE.md).

## License

LGPL-3.0-or-later. The texts are in `COPYING.LESSER` and `COPYING`.

---

This mod was dreamed up and shaped by me, first for my own world and the friends I play with. It's a passion project, and I want to share it with the world in the hope that someone finds some joy in it.

I made it with AI tools, which did much of the heavy lifting: most of the code, textures and texts come from them. The direction and the play-testing are mine, and so are most of the ideas.

This mod is made purely for entertainment. If you recognize your own work in here, please tell me in an [issue on GitHub](https://github.com/WickedEmbers/cubicdreams-mob-map-icons/issues), and I'll credit or remove it.

Free and open under LGPL 3.0: use it, change it, carry it on, and keep it open for others.

– WickedEmbers

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
