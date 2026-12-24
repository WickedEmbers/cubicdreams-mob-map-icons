package cubicdreams.mobmapicons;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Renders each mob off screen (head only when a head is found, else the whole mob, else a spawn egg badge),
 * crops and shrinks it to 14x14 inside a 1-pixel square frame, and writes a resource pack for the maps plus a report.
 */
final class IconGenerator implements AutoCloseable {
    private static final int N = 256;        // off-screen canvas size
    private static final int ICON = 16;      // final icon size, outline included
    static float TOP_PITCH = Float.parseFloat(System.getProperty("cubicdreams_mob_map_icons.toppitch", "-70"));

    /** True when the icon's drawn pixels are less than a third as tall as wide (or the other way): an edge-on view. */
    private static boolean flat(NativeImage icon) {
        int[] b = IconImage.bounds(icon);
        if (b == null) return true;
        int w = b[2] - b[0] + 1, h = b[3] - b[1] + 1;
        return Math.max(w, h) >= 3 * Math.max(1, Math.min(w, h));
    }

    static final String PACK_DIR = "MobMapIcons-Generated";
    static final String PACK_ID = "file/" + PACK_DIR;
    /** Icon style. Bump when the look changes: packs made in another style are rebuilt on the next run. */
    static final String STYLE = "8-both-maps";

    static Path packDir(Minecraft mc) { return mc.gameDirectory.toPath().resolve("resourcepacks").resolve(PACK_DIR); }

    /** The pack without icons. Both asset folders must exist when the game loads its resources, or it won't look in them later. */
    static void writeSkeleton(Path pack) throws IOException {
        Files.createDirectories(pack.resolve("assets/ftblibrary/textures/faces"));
        Files.createDirectories(pack.resolve("assets").resolve(MobMapIcons.MODID).resolve("textures"));
        Path meta = pack.resolve("pack.mcmeta");
        if (!Files.exists(meta)) Files.writeString(meta,
                "{\"pack\":{\"pack_format\":34,\"description\":\"Mob Map Icons: generated icons\"}}\n", StandardCharsets.UTF_8);
        Path style = pack.resolve("mobmapicons-style.txt");
        if (!Files.exists(style) && !hasFiles(pack.resolve("assets"))) Files.writeString(style, STYLE + "\n", StandardCharsets.UTF_8);
    }

    /** How many mobs have an icon in our pack. */
    static long count(Minecraft mc) {
        Path assets = packDir(mc).resolve("assets");
        Set<String> mobs = new HashSet<>();
        for (Path dir : List.of(assets.resolve("ftblibrary/textures/faces"), assets.resolve(MobMapIcons.MODID).resolve("textures/mob"), assets.resolve(MobMapIcons.MODID).resolve("textures/journeymap"))) {
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> s = Files.walk(dir)) {
                s.filter(Files::isRegularFile).forEach(p -> mobs.add(dir.relativize(p).toString().replaceFirst("\\.[a-z]+$", "")));
            } catch (IOException ignored) {}
        }
        return mobs.size();
    }

    private static boolean hasFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) { return s.anyMatch(Files::isRegularFile); }
    }

    /** Where FTB Library looks for a mob's icon. ext = png or json. */
    static ResourceLocation faceLocation(ResourceLocation id, String ext) {
        return ResourceLocation.fromNamespaceAndPath("ftblibrary", "textures/faces/" + id.getNamespace() + "/" + id.getPath() + "." + ext);
    }

    /** Our own drawn picture of a mob that has a live or replaced icon on FTB's map. */
    static ResourceLocation stillLocation(ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath(MobMapIcons.MODID, "textures/mob/" + id.getNamespace() + "/" + id.getPath() + ".png");
    }

    /** The picture for JourneyMap: larger and without a frame, because its marker already has the colour. */
    static ResourceLocation journeyMapLocation(ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath(MobMapIcons.MODID, "textures/journeymap/" + id.getNamespace() + "/" + id.getPath() + ".png");
    }

    static Path file(Path assets, ResourceLocation loc) { return assets.resolve(loc.getNamespace()).resolve(loc.getPath()); }

    /** made = icons written this run; failed = the files could not be written. */
    record Result(int made, boolean failed) {}

    /** This many files that can't be written means the disk is the problem, not one mob's name. */
    private static final int MAX_WRITE_ERRORS = 20;
    /** Key in our own live icons that says what they are: "live" (the mob's skin) or "still" (our picture). */
    private static final String KIND = "mob_map_icons";

    private final Minecraft mc;
    private final boolean rebuild, previews;
    private final Path work, pack, assets, sources, drawing, skippedFile;
    private final Set<String> changedMods = new HashSet<>(), skipped = new HashSet<>();
    private final List<EntityType<?>> types = BuiltInRegistries.ENTITY_TYPE.stream().toList();
    private final List<String> report = new ArrayList<>(List.of("entity,category,ftb_icon_before,head,icon,note"));
    private final TextureTarget target;
    private int next, made, heads, bodies, eggs, failed, framedExisting, steps, writeErrors;
    private long busy, longest;     // nanoseconds spent, in total and on the slowest mob
    private String longestAt = "";

    /**
     * Starts a run that draws a few mobs at a time, so the game keeps going. Call step() until it returns a result, then close().
     * rebuild = false: only what is missing or out of date: mobs without an icon, all mobs of a mod whose version changed,
     * and everything when the look, the settings or the player's resource packs changed.
     * rebuild = true: make everything again. That happens next to the pack and is swapped in at the end, so the map never
     * misses an icon.
     * previews = also write the head/body/side previews.
     */
    IconGenerator(Minecraft mc, boolean rebuild, boolean previews) throws IOException {
        this.mc = mc;
        this.previews = previews;
        work = mc.gameDirectory.toPath().resolve("mobmapicons");
        pack = packDir(mc);
        sources = pack.resolve("mobmapicons-sources.txt");
        drawing = work.resolve("drawing-now.txt");
        skippedFile = work.resolve("skipped.txt");
        Files.createDirectories(work);
        if (rebuild) Files.deleteIfExists(skippedFile);
        else if (Files.exists(skippedFile)) skipped.addAll(Files.readAllLines(skippedFile));
        if (Files.exists(drawing)) {    // the game stopped in the middle of a mob: don't let that happen on every join
            String mob = Files.readString(drawing).trim();
            Files.delete(drawing);
            if (!rebuild && skipped.add(mob)) {
                Files.write(skippedFile, skipped.stream().sorted().toList());
                MobMapIcons.LOG.warn("The game stopped while {} was being drawn, so it's skipped from now on. /mapicons regenerate tries it again", mob);
            }
        }
        // Icons made by an older version in a different style are all redone once.
        Path styleFile = pack.resolve("mobmapicons-style.txt");
        boolean all = rebuild || Files.isDirectory(pack)
                && !(Files.exists(styleFile) && Files.readString(styleFile).trim().equals(STYLE));
        if (!all && Files.exists(sources)) {
            Set<String> before = new HashSet<>(Files.readAllLines(sources)), now = new LinkedHashSet<>(sources(mc));
            now.removeAll(before);
            for (String line : now) {
                if (line.startsWith("mod ")) changedMods.add(line.substring(4, line.indexOf('=')));
                else all = true;
            }
        }
        this.rebuild = all;
        writeSkeleton(pack);
        assets = all ? work.resolve("new-icons") : pack.resolve("assets");
        if (all) deleteTree(assets);
        if (previews) deleteTree(work.resolve("preview"));
        target = new TextureTarget(N, N, true, Minecraft.ON_OSX);
        mc.getMainRenderTarget().bindWrite(true);
    }

    /** What the icons are made from, one thing per line. A line that is new since the last run makes its icons out of date. */
    private static List<String> sources(Minecraft mc) {
        List<String> out = new ArrayList<>();
        out.add("look " + Config.look());
        // Only packs the player chose: mods bring their own, and a server's pack comes and goes with the server.
        out.add("packs " + mc.getResourcePackRepository().getSelectedIds().stream()
                .filter(p -> p.startsWith("file/") && !p.equals(PACK_ID)).toList());
        Set<String> mods = new TreeSet<>();
        BuiltInRegistries.ENTITY_TYPE.keySet().forEach(id -> mods.add(id.getNamespace()));
        for (String mod : mods)
            ModList.get().getModContainerById(mod).ifPresent(c -> out.add("mod " + mod + "=" + c.getModInfo().getVersion()));
        return out;
    }

    @Override
    public void close() { target.destroyBuffers(); }

    /** Works on mobs until the time is used up, at least on one. Returns the result when all are done, else null. */
    Result step(long budgetNanos) {
        long start = System.nanoTime(), now = start;
        steps++;
        try {
            while (next < types.size() && now - start < budgetNanos) {
                EntityType<?> type = types.get(next++);
                ResourceLocation id = EntityType.getKey(type);
                int before = made;
                try {
                    one(type, id);
                    made = Math.min(made, before + 1);      // count mobs, not pictures: each map can have its own
                } catch (IOException ex) {      // one mob with a name the disk doesn't like must not stop the rest
                    if (++writeErrors >= MAX_WRITE_ERRORS) throw ex;
                    MobMapIcons.LOG.warn("Could not write the icon of {}", id, ex);
                }
                long t = System.nanoTime();
                if (t - now > longest) { longest = t - now; longestAt = id.toString(); }
                now = t;
            }
            Files.deleteIfExists(drawing);
            if (next >= types.size()) finishFiles();
        } catch (IOException ex) {
            MobMapIcons.LOG.error("Could not write icons", ex);
            return new Result(0, true);
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
            busy += System.nanoTime() - start;
        }
        if (next < types.size()) return null;
        MobMapIcons.LOG.info("{} new map icons ({} existing icons framed; drew {} mobs: {} heads, {} whole mobs, {} egg badges, {} not drawable) in {} s of work over {} ticks, longest {} ms ({})",
                made, framedExisting, heads + bodies + eggs + failed, heads, bodies, eggs, failed,
                String.format(Locale.ROOT, "%.1f", busy / 1e9), steps, longest / 1_000_000, longestAt);
        return new Result(made, false);
    }

    int made() { return made; }
    int percent() { return types.isEmpty() ? 100 : 100 * next / types.size(); }

    private void finishFiles() throws IOException {
        if (rebuild) {
            Files.createDirectories(assets);
            deleteTree(pack.resolve("assets"));
            Files.move(assets, pack.resolve("assets"));
        }
        writeSkeleton(pack);
        Files.writeString(pack.resolve("mobmapicons-style.txt"), STYLE + "\n", StandardCharsets.UTF_8);
        Files.write(sources, sources(mc), StandardCharsets.UTF_8);
        Files.write(work.resolve("report.csv"), report, StandardCharsets.UTF_8);
    }

    private void one(EntityType<?> type, ResourceLocation id) throws IOException {
        if (Config.ignored(id)) return;
        ResourceManager rm = mc.getResourceManager();
        boolean redo = rebuild || changedMods.contains(id.getNamespace());
        String ftb = Maps.FTB ? ftbIcon(rm, id) : "none";
        if (ftb.equals("invisible")) return;
        Path still = file(assets, stillLocation(id)), round = file(assets, journeyMapLocation(id));
        boolean needRound = Maps.JOURNEYMAP && (redo || !Files.exists(round));
        if (ftb.equals("none")) {
            Path icon = file(assets, faceLocation(id, "png"));
            if (Maps.FTB && (redo || previews || !Files.exists(icon)) || needRound) draw(type, id, ftb, Maps.FTB ? icon : null, round, null);
        } else if (ftb.equals("png")) {     // a picture from FTB, a mod or another pack: frame it
            if (Config.frames() && (redo || !Files.exists(file(assets, faceLocation(id, "png"))))) wrap(type, id, ftb, null);
            if (needRound) draw(type, id, ftb, null, round, null);
        } else {                            // cut from the mob's own skin as it is drawn
            Entity e = create(type, id);
            try {
                JsonObject json = IconWrapper.read(rm, id);
                boolean live = json != null && IconWrapper.fits(mc, rm, json, id, e);
                Path icon = file(assets, faceLocation(id, "json"));
                String kind = live ? "live" : "still", before = kindOf(icon);
                if (live && !Config.frames()) {
                    if (Files.deleteIfExists(icon)) made++;
                } else if (redo || !kind.equals(before)) {
                    if (live) wrap(type, id, ftb, e);
                    else if (draw(type, id, ftb, still, round, e)) {
                        JsonObject ours = new JsonObject();
                        ours.addProperty(KIND, kind);
                        ours.addProperty("texture", stillLocation(id).toString());
                        Files.createDirectories(icon.getParent());
                        Files.writeString(icon, ours.toString(), StandardCharsets.UTF_8);
                    }
                }
                if (needRound || Maps.JOURNEYMAP && live && before.equals("still")) draw(type, id, ftb, null, round, e);
            } finally {
                if (e != null) e.discard();
            }
        }
    }

    private void wrap(EntityType<?> type, ResourceLocation id, String ext, Entity e) {
        try {
            if (IconWrapper.wrap(mc, mc.getResourceManager(), id, ext, hostile(type, e), assets, e, KIND)) { made++; framedExisting++; }
        } catch (Throwable t) {
            MobMapIcons.LOG.warn("Could not frame the existing icon of {}", id, t);
        }
    }

    /** Hostile is what FTB gives a red dot (Enemy), and what the game counts as a monster. */
    private static boolean hostile(EntityType<?> type, Entity e) { return e instanceof Enemy || type.getCategory() == MobCategory.MONSTER; }

    /** "live" or "still" for a live icon that we made, else "". */
    private static String kindOf(Path json) {
        if (!Files.exists(json)) return "";
        try {
            return JsonParser.parseString(Files.readString(json)).getAsJsonObject().get(KIND).getAsString();
        } catch (IOException | RuntimeException ex) {
            return "";
        }
    }

    private static Object modelOf(EntityRenderer<?> r) { return r instanceof LivingEntityRenderer<?, ?> lr ? lr.getModel() : null; }

    private Entity create(EntityType<?> type, ResourceLocation id) throws IOException {
        if (skipped.contains(id.toString())) return null;
        Files.writeString(drawing, id.toString());
        try { return type.create(mc.level); } catch (Throwable t) { return null; }
    }

    /** Draws a mob into the files: one for FTB's map (or null) and one for JourneyMap. given = the mob if it was already made. Returns false when there is nothing to draw. */
    private boolean draw(EntityType<?> type, ResourceLocation id, String ftb, Path file, Path round, Entity given) throws IOException {
        Entity e = given != null ? given : create(type, id);
        boolean skip = skipped.contains(id.toString());
        if (!skip && (!(e instanceof LivingEntity) || e instanceof Player || e instanceof ArmorStand)) {
            if (e != null && given == null) e.discard();
            return false;
        }
        String headHow = "none", used, note = "";
        int tries = 0;
        NativeImage head = null, body = null, side = null, icon, large = null;
        EntityRenderDispatcher d = mc.getEntityRenderDispatcher();
        if (skip) note = "skipped after a crash";
        else try {
            LivingEntity le = (LivingEntity) e;
            EntityRenderer<?> renderer = d.getRenderer(le);
            Object model;
            do {        // some renderers only choose the model for this mob while drawing it: then look for the head again
                if (head != null) { head.close(); head = null; }
                model = modelOf(renderer);
                HeadIsolator.Isolation iso = HeadIsolator.isolate(renderer, le);
                headHow = iso.how();
                if (iso.found()) {
                    try { head = framed(mc, target, le, 180f, 180f, 0f); } finally { iso.restore(); }
                } else if (model != null) draw(mc, target, le, 1f, N / 2f, N / 2f, 180f, 180f, 0f).close();
            } while (modelOf(renderer) != model && tries++ < 2);
            boolean needBody = head == null || previews;    // the whole mob is only drawn when it's used
            if (needBody) body = framed(mc, target, le, 168f, 156f, 0f);
            if (previews) side = framed(mc, target, le, 90f, 90f, 0f);
            // Flat mobs (butterflies, rays, starfish) are edge-on from the front: look from above instead.
            if (needBody && (body == null || flat(body))) {
                NativeImage top = framed(mc, target, le, 180f, 180f, TOP_PITCH);
                if (top != null) {
                    if (body != null) body.close();
                    body = top;
                    note = "top view";
                }
            }
        } catch (Throwable t) {
            note = (t.getClass().getSimpleName() + ": " + t.getMessage()).replace(',', ';').replace('\n', ' ');
            MobMapIcons.LOG.warn("Render failed for {}", id, t);
        }
        NativeImage drawn = head != null ? head : body;
        if (drawn != null) {
            int[] box = IconImage.bounds(drawn);
            icon = IconImage.shrink(drawn, box, ICON - 2);
            if (Maps.JOURNEYMAP) large = IconImage.shrink(drawn, box, ICON);
            used = head != null ? "head" : "body";
            if (head != null) heads++; else bodies++;
        }
        else {
            SpawnEggItem egg = SpawnEggItem.byId(type);
            if (egg != null) { icon = IconImage.eggBadge(egg.getColor(0), egg.getColor(1), ICON - 2); large = IconImage.eggBadge(egg.getColor(0), egg.getColor(1), ICON); used = "egg"; eggs++; }
            else { icon = null; used = "failed"; failed++; }
        }
        int size = icon != null ? icon.getWidth() : 0;
        if (icon != null && Config.frames()) {   // 14x14 picture inside a 1-pixel frame in the colour for hostile or other mobs
            NativeImage ringed = IconImage.ring(icon, ICON, Config.edge(hostile(type, e)));
            icon.close();
            icon = ringed;
        }
        try {
            if (previews) {
                String flat = id.getNamespace() + "__" + id.getPath().replace('/', '_');
                if (head != null) save(head, work.resolve("preview/head/" + flat + ".png"));
                if (body != null) save(body, work.resolve("preview/body/" + flat + ".png"));
                if (side != null) save(side, work.resolve("preview/side/" + flat + ".png"));
                if (icon != null) save(icon, work.resolve("preview/final/" + flat + ".png"));
            }
            if (icon != null && file != null) save(icon, file);
            if (large != null && Maps.JOURNEYMAP) {
                try (NativeImage lined = IconImage.outline(large)) { save(lined, round); }
            }
            if (icon != null) made++;
        } finally {
            if (side != null) side.close();
            if (icon != null) icon.close();
            if (large != null) large.close();
            if (head != null) head.close();
            if (body != null) body.close();
            if (e != null && given == null) e.discard();
        }
        report.add(String.join(",", id.toString(), type.getCategory().getName(), ftb, headHow, used, note));
        return size > 0;
    }

    /**
     * "png", "json", "invisible" when FTB Library, a mod or another resource pack already has an icon (or a hide marker)
     * for this mob, else "none". Icons from our own pack don't count.
     */
    private static String ftbIcon(ResourceManager rm, ResourceLocation id) {
        for (String ext : new String[]{"png", "json", "invisible"}) {
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("ftblibrary",
                    "textures/faces/" + id.getNamespace() + "/" + id.getPath() + "." + ext);
            for (net.minecraft.server.packs.resources.Resource r : rm.getResourceStack(loc))
                if (!PACK_ID.equals(r.sourcePackId())) return ext;
        }
        return "none";
    }

    /** Render, find the drawn area, render again scaled to fill the canvas. Null if nothing drew. */
    private static NativeImage framed(Minecraft mc, TextureTarget t, LivingEntity e, float bodyDeg, float headDeg, float pitch) {
        float size = Math.max(0.25f, Math.max(e.getBbHeight(), e.getBbWidth()));
        float s = N * 0.35f / size, c = N / 2f;
        NativeImage img = null;
        int[] b = null;
        for (int i = 0; i < 4; i++) {
            img = draw(mc, t, e, s, c, c, bodyDeg, headDeg, pitch);
            b = IconImage.bounds(img);
            if (b == null) { img.close(); return null; }
            if (b[0] > 0 && b[1] > 0 && b[2] < N - 1 && b[3] < N - 1) break;
            if (i < 3) { img.close(); s *= 0.5f; }
        }
        float f = N * 0.8f / Math.max(b[2] - b[0] + 1, b[3] - b[1] + 1);
        float bx = (b[0] + b[2]) / 2f, by = (b[1] + b[3]) / 2f;
        NativeImage img2 = draw(mc, t, e, s * f, c - (bx - c) * f, c - (by - c) * f, bodyDeg, headDeg, pitch);
        int[] b2 = IconImage.bounds(img2);
        (b2 != null ? img : img2).close();
        return b2 != null ? img2 : img;
    }

    /** One off-screen render, the same way the inventory draws the player, onto a transparent canvas. */
    private static NativeImage draw(Minecraft mc, TextureTarget t, LivingEntity e, float s, float cx, float cy, float bodyDeg, float headDeg, float pitch) {
        t.setClearColor(0, 0, 0, 0);
        t.clear(Minecraft.ON_OSX);
        t.bindWrite(true);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, N, N, 0, 1000, 21000), VertexSorting.ORTHOGRAPHIC_Z);
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.translation(0, 0, -11000);
        RenderSystem.applyModelViewMatrix();
        float bodyRot = e.yBodyRot, bodyRotO = e.yBodyRotO, yRot = e.getYRot(), yRotO = e.yRotO, xRot = e.getXRot(), xRotO = e.xRotO;
        float headRot = e.yHeadRot, headRotO = e.yHeadRotO;
        EntityRenderDispatcher d = mc.getEntityRenderDispatcher();
        try {
            PoseStack pose = new PoseStack();
            pose.translate(cx, cy, 50);
            pose.scale(s, s, -s);
            pose.translate(0, e.getBbHeight() / 2f, 0);
            pose.mulPose(new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(pitch)));
            e.yBodyRot = e.yBodyRotO = bodyDeg;
            e.setYRot(headDeg); e.yRotO = headDeg;
            e.setXRot(0); e.xRotO = 0;
            e.yHeadRot = e.yHeadRotO = e.getYRot();
            Lighting.setupForEntityInInventory();
            d.setRenderShadow(false);
            MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
            RenderSystem.runAsFancy(() -> d.render(e, 0, 0, 0, 0, 1f, pose, buf, 0xF000F0));
            buf.endBatch();
        } catch (Throwable ex) {        // a mob that fails halfway must not leave its half to be drawn on the screen
            for (int i = 0; i < 8; i++)     // each broken part stops it once and is gone after that
                try { mc.renderBuffers().bufferSource().endBatch(); break; } catch (Throwable ignored) {}
            throw ex;
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            d.setRenderShadow(true);
            Lighting.setupFor3DItems();
            e.yBodyRot = bodyRot; e.yBodyRotO = bodyRotO; e.setYRot(yRot); e.yRotO = yRotO; e.setXRot(xRot); e.xRotO = xRotO;
            e.yHeadRot = headRot; e.yHeadRotO = headRotO;
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
        NativeImage img = new NativeImage(N, N, false);
        RenderSystem.bindTexture(t.getColorTextureId());
        img.downloadTexture(0, false);
        img.flipY();
        return img;
    }

    private static void save(NativeImage img, Path p) throws IOException {
        Files.createDirectories(p.getParent());
        img.writeToFile(p);
    }

    private static void deleteTree(Path p) throws IOException {
        if (!Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) {
            for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(x);
        }
    }
}
