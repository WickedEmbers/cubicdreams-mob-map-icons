package cubicdreams.mobmapicons;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.event.EntityRadarUpdateEvent;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows the icons on JourneyMap, through its official API: whenever JourneyMap updates a mob on the map, it asks its
 * plugins, and this one names our picture. JourneyMap itself finds and loads this class; without JourneyMap it's never used.
 */
@JourneyMapPlugin(apiVersion = "2.0.0")
public final class JourneyMapIcons implements IClientPlugin {
    private static final Map<EntityType<?>, Optional<ResourceLocation>> ICONS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Boolean> READY_MADE = new ConcurrentHashMap<>();

    @Override
    public String getModId() { return MobMapIcons.MODID; }

    @Override
    public void initialize(IClientAPI api) {
        ClientEventRegistry.ENTITY_RADAR_UPDATE_EVENT.subscribe(MobMapIcons.MODID, JourneyMapIcons::onUpdate);
    }

    /** Forgets which icons exist, after new ones were made or resources were reloaded. */
    static void clear() { ICONS.clear(); READY_MADE.clear(); }

    private static void onUpdate(EntityRadarUpdateEvent e) {
        Config.JourneyMap use = Config.journeyMap();
        if (use == Config.JourneyMap.OFF || e.getType() == EntityRadarUpdateEvent.EntityType.PLAYER) return;
        Entity mob = e.getWrappedEntity().getEntityRef().get();
        if (mob == null) return;
        ResourceLocation theirs = e.getWrappedEntity().getEntityIconLocation();
        if (use == Config.JourneyMap.MISSING && theirs != null && READY_MADE.computeIfAbsent(theirs, JourneyMapIcons::readyMade)) return;
        ICONS.computeIfAbsent(mob.getType(), JourneyMapIcons::find).ifPresent(e.getWrappedEntity()::setEntityIconLocation);
    }

    /** JourneyMap names an icon for every mob. Those that aren't a file, it cuts from the mob's skin itself, which can go wrong. */
    private static boolean readyMade(ResourceLocation icon) {
        return !icon.getNamespace().equals(MobMapIcons.MODID) && Minecraft.getInstance().getResourceManager().getResource(icon).isPresent();
    }

    private static Optional<ResourceLocation> find(EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        var rm = Minecraft.getInstance().getResourceManager();
        // A mod or resource pack with its own JourneyMap icon for this mob wins (path from JourneyMap's documentation).
        if (rm.getResource(ResourceLocation.fromNamespaceAndPath("journeymap", "icon/entity/" + id.getNamespace() + "/" + id.getPath() + ".png")).isPresent())
            return Optional.empty();
        return Optional.of(IconGenerator.journeyMapLocation(id)).filter(loc -> rm.getResource(loc).isPresent());
    }
}
