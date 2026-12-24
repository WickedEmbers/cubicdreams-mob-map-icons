package cubicdreams.mobmapicons;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.profiling.InactiveProfiler;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Runs the generator on world join and makes sure the generated pack is on and loaded.
 * The pack is prepared empty while the game starts, so new icons only need FTB Library to look for its icons again.
 * A full resource reload, which also rebuilds shaders, is the fallback.
 */
final class AutoIcons {
    private AutoIcons() {}

    /** Ticks after joining before the automatic run (lets the world and renderers settle). */
    static final int DELAY_TICKS = 40;
    static volatile boolean lastRunDone;
    /** NeoForge's name for the pack with the resources of all mods. */
    private static final String MOD_PACK_ID = "mod_resources";

    /**
     * While the game starts, before it loads its resources: makes the empty pack and turns it on, once.
     * If the folder is already there, nothing changes, so a pack that a player turned off isn't touched here.
     */
    static void prepare(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.CLIENT_RESOURCES) return;
        Minecraft mc = Minecraft.getInstance();
        Path pack = IconGenerator.packDir(mc);
        boolean isNew = !Files.isDirectory(pack);
        try {
            IconGenerator.writeSkeleton(pack);
            List<String> on = mc.options.resourcePacks;
            if (isNew && !on.contains(IconGenerator.PACK_ID)) {
                // On a game's very first start the mods' own pack isn't in the list yet and would be put above ours.
                if (!on.contains(MOD_PACK_ID)) on.add(MOD_PACK_ID);
                on.add(IconGenerator.PACK_ID);
            }
        } catch (IOException | RuntimeException ex) {
            MobMapIcons.LOG.warn("Could not prepare the icon pack, the first icons will need a resource reload", ex);
        }
    }

    /** Drawing time per game tick (there are 20 a second). At least one mob is drawn, however long it takes. */
    private static final long BUDGET_NANOS = 6_000_000;
    private static IconGenerator job;       // the run in progress, or null
    private static boolean quiet;           // no chat message when nothing is new
    private static boolean unshown;         // an interrupted run left icons that the map doesn't know yet

    /** Starts making icons, a few per tick. A run in progress is replaced. */
    static void start(Minecraft mc, boolean rebuild, boolean previews, boolean quietWhenNothingNew) {
        cancel();
        quiet = quietWhenNothingNew;
        try {
            job = new IconGenerator(mc, rebuild, previews);
        } catch (IOException ex) {
            MobMapIcons.LOG.error("Could not start making icons", ex);
        }
    }

    /** Stops the run in progress. Finished icons stay, and the next run makes the rest. */
    static void cancel() {
        if (job == null) return;
        unshown |= job.made() > 0;
        job.close();
        job = null;
    }

    /** Every tick in a world: continues the run, and shows the icons when it's done. */
    static void tick(Minecraft mc) {
        if (job == null || mc.getOverlay() != null) return;     // not during a resource reload
        IconGenerator.Result r = job.step(BUDGET_NANOS);
        if (r == null) return;
        job.close();
        job = null;
        boolean reloading = apply(mc, r.made() > 0 || unshown);
        unshown = false;
        if (mc.player != null && (r.made() > 0 || !quiet))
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
        if (!changed || refreshIcons(mc)) return false;
        mc.reloadResourcePacks();
        return true;
    }

    /**
     * Shows new icons without a resource reload: FTB Library reads its list of mob icons again, and pictures that were
     * already on the graphics card are dropped, so they load again when needed. Returns false if that isn't possible.
     */
    private static boolean refreshIcons(Minecraft mc) {
        long start = System.nanoTime();
        Path assets = IconGenerator.packDir(mc).resolve("assets");
        List<ResourceLocation> pictures = new ArrayList<>();
        try (Stream<Path> s = Files.walk(assets)) {
            s.filter(p -> p.toString().endsWith(".png")).forEach(p -> {
                Path rel = assets.relativize(p);
                pictures.add(ResourceLocation.fromNamespaceAndPath(rel.getName(0).toString(),
                        rel.subpath(1, rel.getNameCount()).toString().replace('\\', '/')));
            });
            // The running game must see our files. It doesn't if the pack was off or missing when it loaded.
            for (ResourceLocation id : pictures)
                if (mc.getResourceManager().getResourceStack(id).stream()
                        .noneMatch(r -> IconGenerator.PACK_ID.equals(r.sourcePackId()))) return false;
            PreparableReloadListener icons = (PreparableReloadListener) Class
                    .forName("dev.ftb.mods.ftblibrary.icon.EntityIconLoader").getConstructor().newInstance();
            icons.reload(CompletableFuture::completedFuture, mc.getResourceManager(), InactiveProfiler.INSTANCE,
                    InactiveProfiler.INSTANCE, Runnable::run, Runnable::run).join();
            for (ResourceLocation id : pictures) mc.getTextureManager().release(id);
            MobMapIcons.LOG.info("Refreshed the map icons without a resource reload, in {} ms", (System.nanoTime() - start) / 1_000_000);
            return true;
        } catch (Exception | LinkageError ex) {
            MobMapIcons.LOG.warn("Could not refresh the map icons on their own, reloading all resources", ex);
            return false;
        }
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
