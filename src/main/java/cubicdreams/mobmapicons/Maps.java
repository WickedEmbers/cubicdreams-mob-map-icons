package cubicdreams.mobmapicons;

import net.neoforged.fml.ModList;

/** Which supported map mods are installed. FTB Library is what loads the icons for FTB Chunks. */
final class Maps {
    private Maps() {}
    static final boolean FTB = ModList.get().isLoaded("ftblibrary");
    static final boolean JOURNEYMAP = ModList.get().isLoaded("journeymap");
    static final boolean ANY = FTB || JOURNEYMAP;
}
