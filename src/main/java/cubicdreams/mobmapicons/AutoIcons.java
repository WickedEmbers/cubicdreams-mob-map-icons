package cubicdreams.mobmapicons;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Runs the generator on world join and makes sure the generated pack is on and loaded. */
final class AutoIcons {
    private AutoIcons() {}

    /** Ticks after joining before the automatic run (lets the world and renderers settle). */
    static final int DELAY_TICKS = 40;
    static volatile boolean lastRunDone;

    /** Generate, then turn the pack on and/or reload resources only when something changed. */
    static void generateAndApply(Minecraft mc, boolean rebuild, boolean previews, boolean quietWhenNothingNew) {
        IconGenerator.Result r = IconGenerator.run(mc, rebuild, previews);
        boolean reloading = apply(mc, r.made() > 0 || rebuild);
        if (mc.player != null && (r.made() > 0 || !quietWhenNothingNew))
            mc.player.displayClientMessage(Component.literal(r.message().getString()
                    + (reloading ? ". Reloading resources so the map shows them." : ".")), false);
        lastRunDone = true;
    }

    /**
     * Turns our pack on if it has icons and is off (this saves options.txt and reloads), or reloads if new icons were
     * written while it was on. Returns true when a reload was started.
     */
    static boolean apply(Minecraft mc, boolean changed) {
        PackRepository repo = mc.getResourcePackRepository();
        repo.reload();
        if (repo.getPack(IconGenerator.PACK_ID) == null) return false;
        boolean on = repo.getSelectedIds().contains(IconGenerator.PACK_ID);
        if (!on) {
            if (!hasIcons(mc)) return false;
            List<String> sel = new ArrayList<>(repo.getSelectedIds());
            sel.add(IconGenerator.PACK_ID);
            repo.setSelected(sel);
            mc.options.updateResourcePacks(repo);   // saves options.txt and reloads because the list changed
            MobMapIcons.LOG.info("Turned on resource pack {}", IconGenerator.PACK_ID);
            return true;
        }
        if (changed) { mc.reloadResourcePacks(); return true; }
        return false;
    }

    private static boolean hasIcons(Minecraft mc) {
        Path faces = mc.gameDirectory.toPath().resolve("resourcepacks").resolve(IconGenerator.PACK_DIR).resolve("assets");
        if (!Files.isDirectory(faces)) return false;
        try (Stream<Path> s = Files.walk(faces)) {
            return s.anyMatch(p -> p.toString().endsWith(".png"));
        } catch (IOException e) {
            return false;
        }
    }
}
