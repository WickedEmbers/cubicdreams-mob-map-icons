package cubicdreams.mobmapicons;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

import java.util.*;

/** GeckoLib mobs: hide every bone outside the head bone. Only loaded when GeckoLib is installed. */
final class GeckoHeads {
    private GeckoHeads() {}

    /** null = not a GeckoLib renderer (let the vanilla path try). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static HeadIsolator.Isolation isolate(EntityRenderer<?> renderer, Entity entity) {
        GeoRenderer gr;
        GeoAnimatable anim;
        if (renderer instanceof GeoEntityRenderer g && entity instanceof GeoAnimatable a) { gr = g; anim = a; }
        else if (renderer instanceof GeoReplacedEntityRenderer g) { gr = g; anim = g.getAnimatable(); }  // another mod's model for this mob
        else return null;
        BakedGeoModel baked;
        try {
            GeoModel model = gr.getGeoModel();
            ResourceLocation loc = model.getModelResource(anim, gr);
            baked = model.getBakedModel(loc);
        } catch (Throwable t) {
            return HeadIsolator.NONE;
        }
        GeoBone head = find(baked.topLevelBones());
        if (head == null) return HeadIsolator.NONE;
        Set<GeoBone> keep = Collections.newSetFromMap(new IdentityHashMap<>());
        collect(head, keep);
        Map<GeoBone, boolean[]> saved = new IdentityHashMap<>();
        Deque<GeoBone> queue = new ArrayDeque<>(baked.topLevelBones());
        while (!queue.isEmpty()) {
            GeoBone b = queue.poll();
            saved.put(b, new boolean[]{b.isHidden(), b.isHidingChildren()});
            b.setHidden(!keep.contains(b));
            b.setChildrenHidden(false);
            queue.addAll(b.getChildBones());
        }
        return new HeadIsolator.Isolation() {
            public boolean found() { return true; }
            public String how() { return "geckolib"; }
            public void restore() {
                saved.forEach((b, v) -> { b.setHidden(v[0]); b.setChildrenHidden(v[1]); });
            }
        };
    }

    private static void collect(GeoBone b, Set<GeoBone> out) {
        out.add(b);
        for (GeoBone c : b.getChildBones()) collect(c, out);
    }

    /** Breadth-first: a bone called "head", else the shallowest whose name contains "head", else one with "neck". */
    private static GeoBone find(List<GeoBone> top) {
        GeoBone partial = null, neck = null;
        Deque<GeoBone> queue = new ArrayDeque<>(top);
        while (!queue.isEmpty()) {
            GeoBone b = queue.poll();
            String n = b.getName().toLowerCase(Locale.ROOT);
            if (n.equals("head")) return b;
            if (partial == null && n.contains("head") && !n.contains("wear")) partial = b;
            if (neck == null && n.contains("neck")) neck = b;
            queue.addAll(b.getChildBones());
        }
        return partial != null ? partial : neck;
    }
}
