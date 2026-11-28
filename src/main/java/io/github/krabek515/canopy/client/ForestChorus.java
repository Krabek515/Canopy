package io.github.krabek515.canopy.client;

import io.github.krabek515.canopy.sound.CanopySounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Хор леса: дальние позиционные крики, не привязанные к конкретным мобам.
 * Зоологически честно — ревуны подают голос на рассвете и в сумерках,
 * туканы перекликаются днём. Источник размещается в 25-50 блоках от игрока:
 * крик доносится тихо и с направления, лес ощущается большим и населённым.
 */
@Mod.EventBusSubscriber(modid = "canopy", value = Dist.CLIENT)
public final class ForestChorus {
    private static final RandomSource RNG = RandomSource.create();
    private static int cooldown = 300;

    private ForestChorus() {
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
        if (--cooldown > 0) {
            return;
        }
        cooldown = 400 + RNG.nextInt(600); // 20-50 секунд между криками
        Vec3 c = mc.player.position();
        String biome = level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("");
        if (!biome.startsWith("canopy:")) {
            return;
        }
        long time = level.getDayTime() % 24000;
        boolean dawn = time >= 22500 || time <= 1500;
        boolean day = time > 1500 && time < 11500;
        boolean dusk = time >= 11500 && time < 13500;
        var sound = dawn || dusk ? CanopySounds.MONKEY_AMBIENT.get()
                : day ? CanopySounds.TOUCAN_AMBIENT.get()
                : null;
        if (sound == null) {
            return; // глубокой ночью лес молчит — так страшнее и честнее
        }
        double angle = RNG.nextDouble() * Math.PI * 2;
        double dist = 25 + RNG.nextInt(25);
        double x = c.x + Math.cos(angle) * dist;
        double z = c.z + Math.sin(angle) * dist;
        double y = c.y + 8 + RNG.nextInt(10); // кричат с высоты полога
        float volume = dawn || dusk ? 0.5f : 0.35f;
        level.playLocalSound(x, y, z, sound, SoundSource.AMBIENT, volume, 0.9f + RNG.nextFloat() * 0.2f, false);
    }
}
