package cubicdreams.mobmapicons.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.PackRepository;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Dev-only (never in the release jar): after the autorun generation, turn the generated pack on, summon a ring of
 * mobs that got new icons, and take screenshots of the HUD minimap and the FTB Chunks large map. Then quit.
 */
public final class MapCheck {
    private static int tick, stage;
    private static final List<String> MOBS = new ArrayList<>();

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MapCheck::onTick);
    }

    private static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        tick++;
        try {
            if (stage == 0 && tick == 80) {               // generation ran at tick 61
                PackRepository repo = mc.getResourcePackRepository();
                repo.reload();
                List<String> sel = new ArrayList<>(repo.getSelectedIds());
                if (!sel.contains("file/MobMapIcons-Generated")) {
                    sel.add("file/MobMapIcons-Generated");
                    repo.setSelected(sel);
                    mc.options.updateResourcePacks(repo);
                }
                stage = 1;
            } else if (stage == 1 && mc.getOverlay() == null && tick > 100) {
                Path faces = mc.gameDirectory.toPath().resolve("resourcepacks/MobMapIcons-Generated/assets/ftblibrary/textures/faces");
                try (Stream<Path> s = Files.walk(faces)) {
                    s.filter(p -> p.toString().endsWith(".png")).forEach(p -> {
                        Path rel = faces.relativize(p);
                        MOBS.add(rel.getName(0) + ":" + rel.subpath(1, rel.getNameCount()).toString().replace(".png", "").replace('\\', '/'));
                    });
                }
                String pick = System.getProperty("cubicdreams_mob_map_icons.checkmobs", "");
                List<String> chosen = pick.isEmpty() ? MOBS.stream().sorted().limit(24).toList() : List.of(pick.split(","));
                MinecraftServer server = mc.getSingleplayerServer();
                run(server, "difficulty easy");
                run(server, "time set noon");
                run(server, "gamerule doMobSpawning false");
                int n = chosen.size();
                int cols = (int) Math.ceil(Math.sqrt(n)), gap = Integer.getInteger("cubicdreams_mob_map_icons.checkgap", 4);
                for (int i = 0; i < n; i++) {   // grid around the player, gap blocks apart
                    double dx = (i % cols - (cols - 1) / 2.0) * gap, dz = (i / cols - (cols - 1) / 2.0) * gap + 3 * gap;
                    run(server, String.format("execute as @p at @s run summon %s ~%.1f ~ ~%.1f {NoAI:1b,PersistenceRequired:1b,Silent:1b}",
                            chosen.get(i), dx, dz));
                }
                stage = 2; tick = 0;
            } else if (stage == 2 && tick == 100) {
                mc.gui.getChat().clearMessages(false);
                Screenshot.grab(mc.gameDirectory, "mapcheck_hud.png", mc.getMainRenderTarget(), c -> {});
                Class.forName("dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen").getMethod("openMap").invoke(null);
                stage = 3; tick = 0;
            } else if (stage == 3 && tick == 20) {
                Object screen = mc.screen;   // FTB Library wraps its screens: find the LargeMapScreen inside
                for (java.lang.reflect.Field f : screen.getClass().getDeclaredFields()) {
                    f.setAccessible(true);
                    Object v = f.get(screen);
                    if (v != null && v.getClass().getSimpleName().equals("LargeMapScreen")) {
                        int steps = Integer.getInteger("cubicdreams_mob_map_icons.checkzoom", 3);
                        for (int i = 0; i < steps; i++) v.getClass().getMethod("addZoom", double.class).invoke(v, 1.0);
                    }
                }
            } else if (stage == 3 && tick == 60) {
                Screenshot.grab(mc.gameDirectory, "mapcheck_large.png", mc.getMainRenderTarget(), c -> {});
                stage = 4; tick = 0;
            } else if (stage == 4 && tick == 10) {
                mc.stop();
            }
        } catch (Exception ex) {
            org.slf4j.LoggerFactory.getLogger("MobMapIcons").error("Map check failed", ex);
            mc.stop();
        }
    }

    private static void run(MinecraftServer server, String cmd) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd));
    }
}
