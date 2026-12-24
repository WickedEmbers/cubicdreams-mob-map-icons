package cubicdreams.mobmapicons;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** The settings, in config/cubicdreams_mob_map_icons.toml or Mods, Mob Map Icons, Config. */
final class Config {
    private Config() {}

    /** Which mobs get our icon on JourneyMap. */
    enum JourneyMap { MISSING, ALL, OFF }

    static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue ENABLED, CHAT, FRAMES;
    private static final ModConfigSpec.EnumValue<JourneyMap> JOURNEYMAP;
    private static final ModConfigSpec.ConfigValue<String> HOSTILE, OTHER;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder().translation(key("enabled"));
        ENABLED = b.comment("Make icons and show them on the map. Off: the maps go back to their own icons after a restart.")
                .translation(key("enabled")).gameRestart().define("enabled", true);
        JOURNEYMAP = b.comment("Which mobs get these icons on JourneyMap.", "MISSING: those without a ready-made icon from JourneyMap or their own mod. ALL: every mob. OFF: none.")
                .translation(key("journeymap")).defineEnum("journeymap", JourneyMap.MISSING);
        CHAT = b.comment("Say in the chat when new icons are ready.")
                .translation(key("chatMessage")).define("chatMessage", true);
        FRAMES = b.comment("Put a coloured frame around the icons.")
                .translation(key("frames")).define("frames", true);
        HOSTILE = b.comment("Frame colour for hostile mobs, such as #DC2828.")
                .translation(key("hostileColor")).define("hostileColor", "#DC2828", Config::isColour);
        OTHER = b.comment("Frame colour for all other mobs, such as #F5F5F5.")
                .translation(key("otherColor")).define("otherColor", "#F5F5F5", Config::isColour);
        IGNORED = b.comment("Mobs that keep the map's own icon or dot, such as \"minecraft:bat\".")
                .translation(key("ignoredMobs")).defineListAllowEmpty("ignoredMobs", List.of(), () -> "minecraft:bat",
                        o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        SPEC = b.build();
    }

    private static String key(String name) { return MobMapIcons.MODID + ".configuration." + name; }

    private static boolean isColour(Object o) { return o instanceof String s && s.matches("#[0-9a-fA-F]{6}"); }

    private static <T> T get(ModConfigSpec.ConfigValue<T> v) { return SPEC.isLoaded() ? v.get() : v.getDefault(); }

    static boolean enabled() { return get(ENABLED); }
    static boolean chat() { return get(CHAT); }
    static JourneyMap journeyMap() { return get(JOURNEYMAP); }
    static boolean frames() { return get(FRAMES); }
    static int edge(boolean hostile) { return Integer.parseInt(get(hostile ? HOSTILE : OTHER).substring(1), 16); }
    static boolean ignored(ResourceLocation id) { return get(IGNORED).contains(id.toString()); }

    /** Everything that changes what the icons look like. When it changes, all icons are made again. */
    static String look() {
        return frames() + " " + get(HOSTILE) + " " + get(OTHER) + " " + get(IGNORED).stream().map(Object::toString).sorted().toList();
    }
}
