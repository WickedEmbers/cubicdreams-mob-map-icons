package cubicdreams.mobmapicons;

import com.mojang.brigadier.arguments.BoolArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client-only. /mapicons generate [all] makes icons for mobs that have no FTB Chunks map icon. */
@Mod(value = MobMapIcons.MODID, dist = Dist.CLIENT)
public final class MobMapIcons {
    public static final String MODID = "cubicdreams_mob_map_icons";
    public static final Logger LOG = LoggerFactory.getLogger("MobMapIcons");
    private static final boolean AUTORUN = Boolean.getBoolean("cubicdreams_mob_map_icons.autorun");
    private static boolean autoWorldRequested;
    private static int autoTicks;
    private static Boolean pending; // set by the command, run on the next client tick (outside command handling)

    public MobMapIcons(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        LOG.info("Mob Map Icons {}", container.getModInfo().getVersion());
        NeoForge.EVENT_BUS.addListener(MobMapIcons::commands);
        NeoForge.EVENT_BUS.addListener(MobMapIcons::tick);
        if (AUTORUN) NeoForge.EVENT_BUS.addListener(MobMapIcons::titleScreen);
        if (Boolean.getBoolean("cubicdreams_mob_map_icons.mapcheck")) {
            try { Class.forName("cubicdreams.mobmapicons.dev.MapCheck").getMethod("init").invoke(null); } // dev source set only
            catch (ReflectiveOperationException ex) { LOG.warn("Map check not available in this build"); }
        }
    }

    private static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("mapicons").then(Commands.literal("generate")
                .executes(c -> { pending = false; return 1; })
                .then(Commands.argument("all", BoolArgumentType.bool())
                        .executes(c -> { pending = BoolArgumentType.getBool(c, "all"); return 1; }))));
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (pending != null) {
            boolean all = pending;
            pending = null;
            Component msg = IconGenerator.run(mc, all);
            mc.player.displayClientMessage(msg, false);
        } else if (AUTORUN) {
            // Test runs go through the real chat command, so the command itself is tested too.
            if (++autoTicks == 60) mc.player.connection.sendCommand("mapicons generate true");
            else if (autoTicks == 120 && !Boolean.getBoolean("cubicdreams_mob_map_icons.mapcheck")) mc.stop();
        }
    }

    /** Test runs only: make (or open) a creative test world straight from the title screen. */
    private static void titleScreen(ScreenEvent.Opening e) {
        if (!(e.getNewScreen() instanceof TitleScreen) || autoWorldRequested) return;
        autoWorldRequested = true;
        Minecraft mc = Minecraft.getInstance();
        String name = "iconworld";
        mc.execute(() -> {
            if (mc.getLevelSource().levelExists(name)) {
                mc.createWorldOpenFlows().openWorld(name, () -> mc.setScreen(new TitleScreen()));
            } else {
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(1L, false, false),
                        WorldPresets::createNormalWorldDimensions, new TitleScreen());
            }
        });
    }
}
