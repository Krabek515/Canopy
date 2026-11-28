package io.github.krabek515.canopy.entity;

import io.github.krabek515.canopy.Canopy;
import io.github.krabek515.canopy.config.CanopyConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Множитель плотности зверей из конфига. При значении ниже 1 часть естественных
 * спавнов отменяется, при значении выше 1 рядом с появившимся зверем иногда
 * спавнится второй того же вида.
 */
@Mod.EventBusSubscriber(modid = Canopy.MOD_ID)
public final class BeastDensityControl {
    private BeastDensityControl() {
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        if (!isCanopyBeast(mob)) {
            return;
        }
        if (event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION) {
            return;
        }
        double mult = CanopyConfig.BEAST_DENSITY_MULTIPLIER.get();
        if (mult <= 0) {
            event.setCanceled(true);
            return;
        }
        if (mult < 1 && ThreadLocalRandom.current().nextDouble() > mult) {
            event.setCanceled(true);
            return;
        }
        if (mult > 1 && event.getSpawnType() == MobSpawnType.CHUNK_GENERATION
                && ThreadLocalRandom.current().nextDouble() < mult - 1) {
            Mob copy = (Mob) mob.getType().create(event.getLevel().getLevel());
            if (copy != null) {
                copy.moveTo(mob.getX() + ThreadLocalRandom.current().nextDouble(2) - 1,
                        mob.getY(), mob.getZ() + ThreadLocalRandom.current().nextDouble(2) - 1,
                        mob.getYRot(), 0);
                copy.finalizeSpawn(event.getLevel(), event.getLevel().getCurrentDifficultyAt(copy.blockPosition()),
                        MobSpawnType.NATURAL, null, null);
                event.getLevel().getLevel().addFreshEntity(copy);
            }
        }
    }

    private static boolean isCanopyBeast(Entity entity) {
        return net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()) != null
                && Canopy.MOD_ID.equals(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()).getNamespace());
    }
}
