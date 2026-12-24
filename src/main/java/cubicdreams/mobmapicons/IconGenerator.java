package cubicdreams.mobmapicons;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Renders each mob off screen (head only when a head is found, else the whole mob, else a spawn egg badge),
 * crops and shrinks it to 14x14 inside a 1-pixel red (hostile) or white square frame, and writes a resource pack for FTB Chunks plus a report.
 */
final class IconGenerator {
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
    private IconGenerator() {}

    static final String PACK_DIR = "MobMapIcons-Generated";
    static final String PACK_ID = "file/" + PACK_DIR;
    /** Icon style. Bump when the look changes: packs made in another style are rebuilt on the next run. */
    static final String STYLE = "6-ring-all-inside";

    static Path packDir(Minecraft mc) { return mc.gameDirectory.toPath().resolve("resourcepacks").resolve(PACK_DIR); }

    /** The pack without icons. Both asset folders must exist when the game loads its resources, or it won't look in them later. */
    static void writeSkeleton(Path pack) throws IOException {
        Files.createDirectories(pack.resolve("assets/ftblibrary/textures/faces"));
        Files.createDirectories(pack.resolve("assets").resolve(MobMapIcons.MODID));
        Path meta = pack.resolve("pack.mcmeta");
        if (!Files.exists(meta)) Files.writeString(meta,
                "{\"pack\":{\"pack_format\":34,\"description\":\"Mob Map Icons: generated icons\"}}\n", StandardCharsets.UTF_8);
        Path style = pack.resolve("mobmapicons-style.txt");
        if (!Files.exists(style) && !hasFiles(pack.resolve("assets"))) Files.writeString(style, STYLE + "\n", StandardCharsets.UTF_8);
    }

    private static boolean hasFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) { return s.anyMatch(Files::isRegularFile); }
    }

    /** made = icons written this run; message = one line for chat and log. */
    record Result(int made, Component message) {}

    /**
     * rebuild = false: only mobs with no icon at all (not in other packs or mods, and not already in our pack folder).
     * rebuild = true: empty our pack first and make everything again. previews = also write the head/body/side previews.
     */
    static Result run(Minecraft mc, boolean rebuild, boolean previews) {
        long start = System.currentTimeMillis();
        Path game = mc.gameDirectory.toPath();
        Path work = game.resolve("mobmapicons");
        Path pack = packDir(mc);
        Path faces = pack.resolve("assets/ftblibrary/textures/faces");
        List<String> report = new ArrayList<>();
        report.add("entity,category,ftb_icon_before,head,icon,note");
        int made = 0, heads = 0, bodies = 0, eggs = 0, failed = 0, framedExisting = 0;
        TextureTarget target = new TextureTarget(N, N, true, Minecraft.ON_OSX);
        try {
            // Icons made by an older version in a different style are all redone once.
            Path styleFile = pack.resolve("mobmapicons-style.txt");
            if (!rebuild && Files.isDirectory(pack)
                    && !(Files.exists(styleFile) && Files.readString(styleFile).trim().equals(STYLE))) rebuild = true;
            if (rebuild) deleteTree(pack);
            if (previews) deleteTree(work.resolve("preview"));
            writeSkeleton(pack);
            Files.writeString(styleFile, STYLE + "\n", StandardCharsets.UTF_8);
            ResourceManager rm = mc.getResourceManager();
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                String ftb = ftbIcon(rm, id);
                Path file = faces.resolve(id.getNamespace() + "/" + id.getPath() + ".png");
                if (!ftb.equals("none")) {                          // has an icon from FTB, a mod or another pack: frame it
                    Path ours = faces.resolve(id.getNamespace() + "/" + id.getPath() + "." + ftb);
                    if (!ftb.equals("invisible") && !Files.exists(ours)) {
                        Entity ent = null;
                        try {
                            if (ftb.equals("json")) ent = type.create(mc.level);
                            if (IconWrapper.wrap(mc, rm, id, ftb, type.getCategory() == MobCategory.MONSTER, pack.resolve("assets"), ent)) {
                                made++; framedExisting++;
                            }
                        } catch (Throwable t) {
                            MobMapIcons.LOG.warn("Could not frame the existing icon of {}", id, t);
                        } finally {
                            if (ent != null) ent.discard();
                        }
                    }
                    if (!previews) continue;
                }
                if (Files.exists(file) && !previews) continue;      // we made it in an earlier run
                Entity e;
                try { e = type.create(mc.level); } catch (Throwable t) { e = null; }
                if (!(e instanceof LivingEntity le) || e instanceof Player || e instanceof ArmorStand) continue;
                String headHow = "none", used, note = "";
                NativeImage head = null, body = null, side = null, icon;
                EntityRenderDispatcher d = mc.getEntityRenderDispatcher();
                try {
                    HeadIsolator.Isolation iso = HeadIsolator.isolate(d.getRenderer(le), le);
                    headHow = iso.how();
                    if (iso.found()) {
                        try { head = framed(mc, target, le, 180f, 180f, 0f); } finally { iso.restore(); }
                    }
                    body = framed(mc, target, le, 168f, 156f, 0f);
                    side = framed(mc, target, le, 90f, 90f, 0f);
                    // Flat mobs (butterflies, rays, starfish) are edge-on from the front: look from above instead.
                    if (body == null || flat(body)) {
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
                if (head != null) { icon = head; used = "head"; heads++; }
                else if (body != null) { icon = body; used = "body"; bodies++; }
                else {
                    SpawnEggItem egg = SpawnEggItem.byId(type);
                    if (egg != null) { icon = IconImage.eggBadge(egg.getColor(0), egg.getColor(1), ICON - 2); used = "egg"; eggs++; }
                    else { icon = null; used = "failed"; failed++; }
                }
                if (icon != null) {   // 14x14 picture inside a 1-pixel red (hostile) or white frame
                    NativeImage ringed = IconImage.ring(icon, ICON, type.getCategory() == MobCategory.MONSTER);
                    if (icon != head && icon != body) icon.close();
                    icon = ringed;
                }
                String flat = id.getNamespace() + "__" + id.getPath().replace('/', '_');
                if (previews) {
                    if (head != null) save(head, work.resolve("preview/head/" + flat + ".png"));
                    if (body != null) save(body, work.resolve("preview/body/" + flat + ".png"));
                    if (side != null) save(side, work.resolve("preview/side/" + flat + ".png"));
                    if (icon != null) save(icon, work.resolve("preview/final/" + flat + ".png"));
                }
                if (side != null) side.close();
                if (icon != null && ftb.equals("none") && !Files.exists(file)) { save(icon, file); made++; }
                if (head != null) head.close();
                if (body != null) body.close();
                if (icon != null) icon.close();
                report.add(String.join(",", id.toString(), type.getCategory().getName(), ftb, headHow, used, note));
                e.discard();
            }
            Files.createDirectories(work);
            Files.write(work.resolve("report.csv"), report, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            MobMapIcons.LOG.error("Could not write icons", ex);
            return new Result(0, Component.literal("Mob Map Icons: could not write files: " + ex.getMessage()));
        } finally {
            target.destroyBuffers();
            mc.getMainRenderTarget().bindWrite(true);
        }
        String msg = String.format("Mob Map Icons: %d new map icons (%d existing icons framed; drew %d mobs: %d heads, %d whole mobs, %d egg badges, %d not drawable) in %.1f s",
                made, framedExisting, heads + bodies + eggs + failed, heads, bodies, eggs, failed, (System.currentTimeMillis() - start) / 1000.0);
        MobMapIcons.LOG.info(msg);
        return new Result(made, Component.literal(msg));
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

    /** Render, find the drawn area, render again scaled to fill the canvas, then shrink and outline. Null if nothing drew. */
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
        NativeImage use = b2 != null ? img2 : img;
        NativeImage out = IconImage.shrink(use, b2 != null ? b2 : b, ICON - 2);
        img.close();
        img2.close();
        return out;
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
        } finally {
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
