package cubicdreams.mobmapicons;

import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Hides everything but the head before a render, and puts it back after. Vanilla-style models use ModelPart.skipDraw
 * (the part's own cubes are skipped, its children still draw); GeckoLib models are handled in GeckoHeads.
 */
final class HeadIsolator {
    private HeadIsolator() {}

    /** Undo handle. found = false means no head was found and nothing was changed. */
    interface Isolation { boolean found(); String how(); void restore(); }

    static final Isolation NONE = new Isolation() {
        public boolean found() { return false; }
        public String how() { return "none"; }
        public void restore() {}
    };

    static Isolation isolate(EntityRenderer<?> renderer, Entity entity) {
        if (GeckoSupport.LOADED) {
            Isolation g = GeckoHeads.isolate(renderer, entity);
            if (g != null) return g;
        }
        if (!(renderer instanceof LivingEntityRenderer<?, ?> lr)) return NONE;
        Model main = lr.getModel();
        Set<ModelPart> head = headParts(main);
        if (head.isEmpty()) return NONE;
        Map<ModelPart, Boolean> saved = new IdentityHashMap<>();
        hideAllBut(allParts(main), head, saved);
        // Layers with their own model (wool, saddles, armour, overlays): keep only their head too, or hide them.
        for (Object layer : layers(lr))
            for (Model m : modelsIn(layer)) if (m != main) hideAllBut(allParts(m), headParts(m), saved);
        return new Isolation() {
            public boolean found() { return true; }
            public String how() { return "model"; }
            public void restore() { saved.forEach((p, v) -> p.skipDraw = v); }
        };
    }

    private static void hideAllBut(Set<ModelPart> all, Set<ModelPart> keep, Map<ModelPart, Boolean> saved) {
        for (ModelPart p : all) {
            saved.putIfAbsent(p, p.skipDraw);
            p.skipDraw = !keep.contains(p);
        }
    }

    /** The head part and everything attached to it, or empty. */
    static Set<ModelPart> headParts(Model model) {
        Set<ModelPart> out = Collections.newSetFromMap(new IdentityHashMap<>());
        List<ModelPart> roots = new ArrayList<>();
        if (model instanceof HeadedModel hm) roots.add(hm.getHead());
        else if (model instanceof AgeableListModel<?> alm) {
            for (ModelPart p : invokeParts(alm, "headParts")) roots.add(p);
        }
        if (roots.isEmpty() && model instanceof HierarchicalModel<?> hm) {
            ModelPart h = findNamed(hm.root());
            if (h != null) roots.add(h);
        }
        if (roots.isEmpty()) {
            for (Map.Entry<String, ModelPart> f : partFields(model).entrySet())
                if (f.getKey().equalsIgnoreCase("head")) { roots.add(f.getValue()); break; }
        }
        if (roots.isEmpty()) {
            for (ModelPart p : partFields(model).values()) {
                ModelPart h = findNamed(p);
                if (h != null) { roots.add(h); break; }
            }
        }
        for (ModelPart r : roots) r.getAllParts().forEach(out::add);
        return out;
    }

    static Set<ModelPart> allParts(Model model) {
        Set<ModelPart> out = Collections.newSetFromMap(new IdentityHashMap<>());
        if (model instanceof HierarchicalModel<?> hm) hm.root().getAllParts().forEach(out::add);
        if (model instanceof AgeableListModel<?> alm) {
            for (ModelPart p : invokeParts(alm, "headParts")) p.getAllParts().forEach(out::add);
            for (ModelPart p : invokeParts(alm, "bodyParts")) p.getAllParts().forEach(out::add);
        }
        for (ModelPart p : partFields(model).values()) p.getAllParts().forEach(out::add);
        return out;
    }

    /** Breadth-first: a part called exactly "head", else the shallowest whose name contains "head", else one with "neck". */
    private static ModelPart findNamed(ModelPart root) {
        ModelPart partial = null, neck = null;
        Deque<ModelPart> queue = new ArrayDeque<>(List.of(root));
        while (!queue.isEmpty()) {
            ModelPart p = queue.poll();
            for (Map.Entry<String, ModelPart> c : children(p).entrySet()) {
                String n = c.getKey().toLowerCase(Locale.ROOT);
                if (n.equals("head")) return c.getValue();
                if (partial == null && n.contains("head") && !n.contains("wear")) partial = c.getValue();
                if (neck == null && n.contains("neck")) neck = c.getValue();
                queue.add(c.getValue());
            }
        }
        return partial != null ? partial : neck;
    }

    // ---- reflection (the game runs with Mojang names, so field and method names are stable within 1.21.1) ----

    private static final Field CHILDREN = field(ModelPart.class, "children");
    private static final Field LAYERS = field(LivingEntityRenderer.class, "layers");

    @SuppressWarnings("unchecked")
    private static Map<String, ModelPart> children(ModelPart p) {
        try { return (Map<String, ModelPart>) CHILDREN.get(p); } catch (Exception e) { return Map.of(); }
    }

    private static List<?> layers(LivingEntityRenderer<?, ?> r) {
        try { return (List<?>) LAYERS.get(r); } catch (Exception e) { return List.of(); }
    }

    private static Iterable<ModelPart> invokeParts(AgeableListModel<?> m, String name) {
        try {
            Method meth = AgeableListModel.class.getDeclaredMethod(name);
            meth.setAccessible(true);
            @SuppressWarnings("unchecked") Iterable<ModelPart> it = (Iterable<ModelPart>) meth.invoke(m);
            return it;
        } catch (Exception e) { return List.of(); }
    }

    /** ModelPart fields declared on the model's classes, by field name. */
    private static Map<String, ModelPart> partFields(Object model) {
        Map<String, ModelPart> out = new LinkedHashMap<>();
        for (Class<?> c = model.getClass(); c != null && c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) {
                if (!ModelPart.class.isAssignableFrom(f.getType()) || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                try { f.setAccessible(true); Object v = f.get(model); if (v != null) out.putIfAbsent(f.getName(), (ModelPart) v); }
                catch (Exception ignored) {}
            }
        return out;
    }

    /** Models held by a render layer (for example the wool model of the sheep fur layer). */
    private static List<Model> modelsIn(Object layer) {
        List<Model> out = new ArrayList<>();
        for (Class<?> c = layer.getClass(); c != null && c != RenderLayer.class && c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) {
                if (!Model.class.isAssignableFrom(f.getType()) || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                try { f.setAccessible(true); Object v = f.get(layer); if (v != null) out.add((Model) v); } catch (Exception ignored) {}
            }
        return out;
    }

    private static Field field(Class<?> c, String name) {
        try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; }
        catch (Exception e) { throw new IllegalStateException("Mob Map Icons: field " + name + " not found in " + c.getName(), e); }
    }
}
