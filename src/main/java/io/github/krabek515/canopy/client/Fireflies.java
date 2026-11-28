package io.github.krabek515.canopy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Светлячки тёплой ночи: после заката в наших биомах у земли вспыхивают
 * медленные мошки. Частица end_rod — тёплая искра, единственная в 1.20.1,
 * похожая на светлячка. Вспышки редки и угасают сами — частица живёт секунды.
 */
@Mod.EventBusSubscriber(modid = "canopy", value = Dist.CLIENT)
public final class Fireflies {
    private static final RandomSource RNG = RandomSource.create();

    private Fireflies() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        long time = level.getDayTime() % 24000;
        boolean night = time >= 13000 && time <= 23000;
        if (!night || level.getGameTime() % 6 != 0) {
            return;
        }
        Vec3 c = mc.player.position();
        BlockPos base = BlockPos.containing(c);
        String biome = level.getBiome(base).unwrapKey().map(k -> k.location().toString()).orElse("");
        if (!biome.startsWith("canopy:")) {
            return;
        }
        // одна вспышка в радиусе 6-18 блоков, у самой земли, где есть небо над головой
        double x = c.x + RNG.nextInt(25) - 12;
        double z = c.z + RNG.nextInt(25) - 12;
        double y = c.y + RNG.nextInt(5) - 1;
        level.addParticle(ParticleTypes.END_ROD, x, y, z,
                (RNG.nextDouble() - 0.5) * 0.02, 0.005 + RNG.nextDouble() * 0.01, (RNG.nextDouble() - 0.5) * 0.02);
    }
}
