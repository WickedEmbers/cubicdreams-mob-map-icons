package cubicdreams.mobmapicons;

import com.google.gson.*;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;

import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Gives existing FTB Chunks icons (from FTB Library, mods like CubicDreams - Fairy Companion, or other packs) the same ring,
 * by writing a replacement into our pack, which sits above them.
 * <ul>
 * <li>Picture icons (.png): the picture is scaled up by a whole number, so the pixel art stays sharp, and framed.</li>
 * <li>Live icons (.json, cut from the mob's own skin as it is drawn, so variants such as sheep colours keep working):
 *     the json is kept and a ring layer ("children" entry with its own texture) is added on the face's outer edge.
 *     A json without a face cut-out but with a picture gets that picture framed instead.</li>
 * </ul>
 */
final class IconWrapper {
    private IconWrapper() {}
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Wraps the icon of one mob. ext = "png" or "json" (what FTB uses for it). Returns true when a file was written. */
    static boolean wrap(Minecraft mc, ResourceManager rm, ResourceLocation id, String ext, boolean hostile,
                        Path packAssets, Entity entityOrNull, String kindKey) throws Exception {
        String rel = id.getNamespace() + "/" + id.getPath();
        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("ftblibrary", "textures/faces/" + rel + "." + ext);
        Resource src = topOther(rm, loc).orElse(null);
        if (src == null) return false;
        Path out = packAssets.resolve("ftblibrary/textures/faces/" + rel + "." + ext);
        if (ext.equals("png")) {
            try (InputStream in = src.open(); NativeImage img = NativeImage.read(in); NativeImage ringed = framed(img, hostile)) {
                save(ringed, out);
            }
            return true;
        }
        JsonObject json = read(rm, id);
        if (json.has("slice")) {
            JsonObject sl = json.getAsJsonObject("slice");
            int w = sl.get("width").getAsInt(), h = sl.get("height").getAsInt();
            int[] def = null;
            if (json.has("default_image_size")) {
                JsonObject d = json.getAsJsonObject("default_image_size");
                def = new int[]{d.get("width").getAsInt(), d.get("height").getAsInt()};
            } else {
                int[] dims = mainTextureSize(mc, rm, json, entityOrNull);
                if (dims != null) {   // same as the real size, so the face cut-out is unchanged
                    def = dims;
                    JsonObject d = new JsonObject();
                    d.addProperty("width", dims[0]); d.addProperty("height", dims[1]);
                    json.add("default_image_size", d);
                }
            }
            // FTB draws layers in face pixels, with a whole-pixel offset. The ring texture is k times finer so the
            // ring can be as thin as on our own icons (1/16 of the icon).
            int k = def == null ? 1 : Math.max(1, Math.max(ceilDiv(16, w), ceilDiv(16, h)));
            int tx = def == null ? 1 : Math.max(1, Math.round(k * w / 16f));
            int ty = def == null ? 1 : Math.max(1, Math.round(k * h / 16f));
            int texW = def == null ? w + 2 : def[0] * k, texH = def == null ? h + 2 : def[1] * k;
            int edge = IconImage.abgrOf(Config.edge(hostile));
            try (NativeImage ring = new NativeImage(texW, texH, true)) {
                // The ring lies on the face's outer edge (inside it), like on our own icons, so FTB's dark rim
                // still shows around it. (Just outside the face it covered that rim: fixed in 0.7.1.)
                int x0 = k, y0 = k, x1 = k + w * k - 1, y1 = k + h * k - 1;
                for (int y = y0; y <= y1; y++)
                    for (int x = x0; x <= x1; x++)
                        if (x < x0 + tx || x > x1 - tx || y < y0 + ty || y > y1 - ty) ring.setPixelRGBA(x, y, edge);
                save(ring, packAssets.resolve("cubicdreams_mob_map_icons/textures/ring/" + rel + ".png"));
            }
            JsonObject child = new JsonObject();
            child.addProperty("texture", MobMapIcons.MODID + ":textures/ring/" + rel + ".png");
            JsonObject cs = new JsonObject();
            cs.addProperty("x", 0); cs.addProperty("y", 0); cs.addProperty("width", w + 2); cs.addProperty("height", h + 2);
            child.add("slice", cs);
            JsonObject off = new JsonObject();
            off.addProperty("x", -1); off.addProperty("y", -1);
            child.add("offset", off);
            JsonArray children = json.has("children") ? json.getAsJsonArray("children") : new JsonArray();
            children.add(child);
            json.add("children", children);
        } else if (json.has("texture") && !(json.has("use_mob_texture") && json.get("use_mob_texture").getAsBoolean())) {
            ResourceLocation tex = ResourceLocation.parse(json.get("texture").getAsString());
            Resource t = topOther(rm, tex).orElse(null);   // not our framed copy, if another mob shares it
            if (t == null) return false;
            try (InputStream in = t.open(); NativeImage img = NativeImage.read(in); NativeImage ringed = framed(img, hostile)) {
                save(ringed, packAssets.resolve("cubicdreams_mob_map_icons/textures/wrapped/" + rel + ".png"));
            }
            json.addProperty("texture", MobMapIcons.MODID + ":textures/wrapped/" + rel + ".png");
        } else {
            return false;   // whole mob skin with no cut-out: nothing sensible to frame
        }
        json.addProperty(kindKey, "live");
        Files.createDirectories(out.getParent());
        Files.writeString(out, GSON.toJson(json), StandardCharsets.UTF_8);
        return true;
    }

    /** The live icon of FTB Library, a mod or another pack, or null. */
    static JsonObject read(ResourceManager rm, ResourceLocation id) {
        Resource src = topOther(rm, IconGenerator.faceLocation(id, "json")).orElse(null);
        if (src == null) return null;
        try (Reader r = src.openAsReader()) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * False when a live icon would cut the face out of the wrong place, because another mod gives the mob a different
     * model with its own skin (Creeper Overhaul at Christmas, for example). Checked on every run, as such skins come and go.
     */
    static boolean fits(Minecraft mc, ResourceManager rm, JsonObject json, ResourceLocation id, Entity e) {
        if (e == null || !json.has("use_mob_texture") || !json.get("use_mob_texture").getAsBoolean()) return true;
        try {
            ResourceLocation skin = mc.getEntityRenderDispatcher().getRenderer(e).getTextureLocation(e);
            if (id.getNamespace().equals("minecraft") && !skin.getNamespace().equals("minecraft")) return false;
            if (!json.has("default_image_size")) return true;
            JsonObject d = json.getAsJsonObject("default_image_size");
            int[] real = mainTextureSize(mc, rm, json, e);
            return real == null || real[0] * d.get("height").getAsInt() == real[1] * d.get("width").getAsInt();
        } catch (Throwable t) {
            return true;
        }
    }

    /** The picture scaled up by a whole number (to about 14 pixels) with a ring about 1/16 of the result around it. */
    static NativeImage framed(NativeImage img, boolean hostile) {
        int w = img.getWidth(), h = img.getHeight(), n = Math.max(w, h);
        int s = Math.max(1, Math.round(14f / n));
        int t = Math.max(1, Math.round(n * s / 14f));
        int ow = w * s + 2 * t, oh = h * s + 2 * t;
        int edge = IconImage.abgrOf(Config.edge(hostile));
        NativeImage out = new NativeImage(ow, oh, true);
        for (int y = 0; y < oh; y++)
            for (int x = 0; x < ow; x++) {
                boolean ring = x < t || y < t || x >= ow - t || y >= oh - t;
                out.setPixelRGBA(x, y, ring ? edge : img.getPixelRGBA((x - t) / s, (y - t) / s));
            }
        return out;
    }

    /** Size of the texture the face is cut from, or null when it can't be found. */
    private static int[] mainTextureSize(Minecraft mc, ResourceManager rm, JsonObject json, Entity e) {
        try {
            ResourceLocation tex;
            if (json.has("use_mob_texture") && json.get("use_mob_texture").getAsBoolean()) {
                if (e == null) return null;
                tex = mc.getEntityRenderDispatcher().getRenderer(e).getTextureLocation(e);
            } else if (json.has("texture")) tex = ResourceLocation.parse(json.get("texture").getAsString());
            else return null;
            Resource r = topOther(rm, tex).orElse(null);
            if (r == null) return null;
            try (InputStream in = r.open(); NativeImage img = NativeImage.read(in)) {
                return new int[]{img.getWidth(), img.getHeight()};
            }
        } catch (Throwable t) {
            return null;
        }
    }

    /** The highest-priority copy that is not from our own pack. */
    static Optional<Resource> topOther(ResourceManager rm, ResourceLocation loc) {
        List<Resource> stack = rm.getResourceStack(loc);   // lowest priority first
        for (int i = stack.size() - 1; i >= 0; i--)
            if (!IconGenerator.PACK_ID.equals(stack.get(i).sourcePackId())) return Optional.of(stack.get(i));
        return Optional.empty();
    }

    private static int ceilDiv(int a, int b) { return (a + b - 1) / b; }

    private static void save(NativeImage img, Path p) throws java.io.IOException {
        Files.createDirectories(p.getParent());
        img.writeToFile(p);
    }
}
