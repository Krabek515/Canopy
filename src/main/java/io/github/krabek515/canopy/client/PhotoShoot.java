package io.github.krabek515.canopy.client;

import com.mojang.datafixers.util.Pair;
import io.github.krabek515.canopy.Canopy;
import io.github.krabek515.canopy.network.SyncJournalPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Автоматическая фотосессия для визуальной проверки мода.
 * Активируется файлом run/photoshoot.flag. Команды выполняются через
 * интегрированный сервер с правами 4 — читы в мире не нужны.
 * Скриншоты пишутся в run/shots/, финальный маркер — run/shots/_done.txt.
 */
@Mod.EventBusSubscriber(modid = Canopy.MOD_ID, value = Dist.CLIENT)
public final class PhotoShoot {
    private static final String[] BEASTS = {"jaguar", "agouti", "snake", "monkey", "capybara", "tapir", "caiman", "gorilla", "toucan"};
    private static final String[] ITEMS = {
            "bamboo_flask", "journal", "stone_machete", "metal_machete", "stone_gouge", "nugget", "respirator",
            "taro_root", "cooked_taro", "raw_meat", "cooked_meat", "spoiled_meat", "bandage", "bitter_herb",
            "bad_brew", "antidote", "silk", "rope", "hide", "heliconia", "ginger_lily", "bromeliad", "orchid",
            "banana", "feather_tuft", "bone_shard", "bone_machete", "rubber_sap", "stew",
            "jaguar_fang", "caiman_scute", "gorilla_sinew", "trophy_machete",
            "fiber_hood", "fiber_tunic", "fiber_leggings", "fiber_sandals",
            "hide_hood", "hide_coat", "hide_leggings", "hide_boots",
            "jaguar_spawn_egg", "agouti_spawn_egg", "snake_spawn_egg", "monkey_spawn_egg", "capybara_spawn_egg",
            "tapir_spawn_egg", "caiman_spawn_egg", "gorilla_spawn_egg", "toucan_spawn_egg"
    };
    private static final String[] BLOCKS_ROW_A = {
            "canopy:taro", "canopy:bitter_herb", "canopy:thorny_brush", "canopy:heliconia",
            "canopy:ginger_lily", "canopy:bromeliad", "canopy:log_fungus", "canopy:clay_oven",
            "canopy:stilt_platform", "canopy:rubber_knot", "canopy:silk_pod", "canopy:exposed_vein"
    };
    private static final String[] BLOCKS_ROW_B = {
            "canopy:gas_seep", "canopy:air_plant", "canopy:rotten_deck", "canopy:marked_cargo",
            "canopy:expedition_cache", "canopy:rope", "canopy:water_liana"
    };

    private static int tick = -1;
    private static boolean finished = true;
    private static volatile BlockPos biomePos;
    private static int guiScaleBackup = -1;

    private record Step(int at, Runnable run) {
    }

    private static final List<Step> steps = new ArrayList<>();

    private static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gameDirectory != null && new File(mc.gameDirectory, "photoshoot.flag").exists();
    }

    private static void server(String command) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer srv = mc.getSingleplayerServer();
        if (srv != null) {
            srv.execute(() -> srv.getCommands().performPrefixedCommand(
                    srv.createCommandSourceStack().withSuppressedOutput(), command));
        }
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        File dir = new File(mc.gameDirectory, "shots");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        Screenshot.grab(dir, name + ".png", mc.getMainRenderTarget(), c -> {
        });
    }

    private static void camera(CameraType type, boolean hideGui) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.setCameraType(type);
        mc.options.hideGui = hideGui;
    }

    private static void buildSteps() {
        steps.clear();
        // --- подготовка мира и площадки ---
        at(20, () -> {
            server("gamerule doDaylightCycle false");
            server("gamerule doWeatherCycle false");
            server("gamerule doMobSpawning false");
            server("gamerule keepInventory true");
            server("time set noon");
            server("weather clear 100000");
            server("gamemode creative @p");
            server("effect give @p minecraft:night_vision infinite 0 true");
        });
        at(30, () -> {
            server("fill -14 99 -14 14 99 14 minecraft:stone");
            server("fill -14 100 -14 14 118 14 minecraft:air");
            server("fill -14 119 -14 14 130 14 minecraft:air");
            // крыша от ливня: брызги не портят кадр, небо затеняет — компенсирует ночное зрение
            server("fill -16 112 -16 16 112 16 minecraft:stone");
        });
        at(40, () -> server("tp @p 0.5 100.5 -10.5 0 0"));
        // поиск биома Canopy в фоне, пока идут остальные сцены
        at(25, PhotoShoot::locateCanopyBiome);

        // --- броня на манекенах: камера вплотную, вид как на игроке ---
        // волокно: манекен в (0,100,2) лицом на север
        at(60, () -> {
            server("kill @e[type=!player]");
            server("summon minecraft:armor_stand 0.5 100.0 2.5 {ShowArms:1b,NoGravity:1b,Rotation:[180f,0f]}");
        });
        at(66, () -> {
            server("item replace entity @e[type=armor_stand] armor.head with canopy:fiber_hood");
            server("item replace entity @e[type=armor_stand] armor.chest with canopy:fiber_tunic");
            server("item replace entity @e[type=armor_stand] armor.legs with canopy:fiber_leggings");
            server("item replace entity @e[type=armor_stand] armor.feet with canopy:fiber_sandals");
        });
        at(74, () -> {
            server("tp @p 0.5 100.4 -0.2 0 6");
            camera(CameraType.FIRST_PERSON, true);
        });
        at(82, () -> shot("armor_fiber_front"));
        at(84, () -> server("tp @p 0.5 100.4 5.2 180 6"));
        at(92, () -> shot("armor_fiber_back"));
        // шкура
        at(96, () -> {
            server("item replace entity @e[type=armor_stand] armor.head with canopy:hide_hood");
            server("item replace entity @e[type=armor_stand] armor.chest with canopy:hide_coat");
            server("item replace entity @e[type=armor_stand] armor.legs with canopy:hide_leggings");
            server("item replace entity @e[type=armor_stand] armor.feet with canopy:hide_boots");
        });
        at(104, () -> server("tp @p 0.5 100.4 -0.2 0 6"));
        at(112, () -> shot("armor_hide_front"));
        at(114, () -> server("tp @p 0.5 100.4 5.2 180 6"));
        at(122, () -> shot("armor_hide_back"));
        // респиратор
        at(126, () -> {
            server("item replace entity @e[type=armor_stand] armor.head with canopy:respirator");
            server("item replace entity @e[type=armor_stand] armor.chest with minecraft:air");
            server("item replace entity @e[type=armor_stand] armor.legs with minecraft:air");
            server("item replace entity @e[type=armor_stand] armor.feet with minecraft:air");
        });
        at(134, () -> server("tp @p 0.5 100.4 -0.2 0 6"));
        at(142, () -> shot("armor_respirator_front"));
        at(144, () -> server("tp @p 0.5 100.4 5.2 180 6"));
        at(152, () -> shot("armor_respirator_back"));
        at(158, () -> server("kill @e[type=armor_stand]"));

        // --- звери: линейка взрослых и детёнышей ---
        at(170, () -> {
            server("item replace entity @p armor.head with minecraft:air");
            server("kill @e[type=!player]");
            for (int i = 0; i < BEASTS.length; i++) {
                int x = -12 + i * 3;
                server("summon canopy:" + BEASTS[i] + " " + x + ".5 100.0 0.5 {NoAI:1b,Rotation:[180f,0f]}");
                server("summon canopy:" + BEASTS[i] + " " + x + ".5 100.0 4.5 {NoAI:1b,Rotation:[180f,0f],Age:-24000}");
            }
        });
        at(195, () -> {
            server("tp @p 0.5 100.5 -6.5 0 0");
            camera(CameraType.FIRST_PERSON, true);
        });
        at(203, () -> shot("beasts_wide"));
        // крупные планы каждого зверя
        int t = 210;
        for (int i = 0; i < BEASTS.length; i++) {
            int x = -12 + i * 3;
            String name = BEASTS[i];
            int at1 = t;
            at(at1, () -> server("tp @p " + x + ".5 100.2 -1.3 0 8"));
            at(at1 + 7, () -> shot("beast_" + name));
            // детёныш того же вида — камера с юга, малыш в 2 блоках
            at(at1 + 10, () -> server("tp @p " + x + ".5 100.2 6.4 180 8"));
            at(at1 + 17, () -> shot("beast_" + name + "_baby"));
            t += 22;
        }

        // --- блоки ---
        int blocksStart = t + 10;
        at(blocksStart, () -> {
            server("kill @e[type=!player]");
            for (int i = 0; i < BLOCKS_ROW_A.length; i++) {
                server("setblock " + (-11 + i * 2) + " 100 0 " + BLOCKS_ROW_A[i]);
            }
        });
        at(blocksStart + 12, () -> server("tp @p 0.5 100.6 -3.6 0 16"));
        at(blocksStart + 20, () -> shot("blocks_row_a"));
        at(blocksStart + 24, () -> {
            for (int i = 0; i < BLOCKS_ROW_B.length; i++) {
                server("setblock " + (-11 + i * 2) + " 100 4 " + BLOCKS_ROW_B[i]);
            }
            // банановые стадии под листвой
            server("setblock 6 101 4 minecraft:jungle_leaves[persistent=true]");
            server("setblock 6 100 4 canopy:banana_bunch[age=0]");
            server("setblock 8 101 4 minecraft:jungle_leaves[persistent=true]");
            server("setblock 8 100 4 canopy:banana_bunch[age=1]");
            server("setblock 10 101 4 minecraft:jungle_leaves[persistent=true]");
            server("setblock 10 100 4 canopy:banana_bunch[age=2]");
        });
        at(blocksStart + 36, () -> server("tp @p 0.5 100.6 0.6 0 16"));
        at(blocksStart + 44, () -> shot("blocks_row_b"));
        // гамак между двумя опорами
        at(blocksStart + 48, () -> {
            server("setblock -3 100 8 minecraft:jungle_log");
            server("setblock -3 101 8 minecraft:jungle_log");
            server("setblock 1 100 8 minecraft:jungle_log");
            server("setblock 1 101 8 minecraft:jungle_log");
            server("setblock -2 100 8 canopy:hammock[part=foot,facing=east]");
            server("setblock -1 100 8 canopy:hammock[part=head,facing=east]");
        });
        at(blocksStart + 60, () -> server("tp @p -1.0 101.8 4.5 0 25"));
        at(blocksStart + 68, () -> shot("blocks_hammock"));

        // --- предметы в инвентаре ---
        int itemsStart = blocksStart + 76;
        at(itemsStart, () -> {
            server("clear @p");
            for (String item : ITEMS) {
                server("give @p canopy:" + item);
            }
        });
        at(itemsStart + 12, () -> server("gamemode survival @p"));
        at(itemsStart + 15, () -> {
            Minecraft mc = Minecraft.getInstance();
            camera(CameraType.FIRST_PERSON, false);
            guiScaleBackup = mc.options.guiScale().get();
            mc.options.guiScale().set(2);
            if (mc.player != null) {
                mc.setScreen(new InventoryScreen(mc.player));
            }
        });
        at(itemsStart + 25, () -> shot("items_inventory"));
        at(itemsStart + 27, () -> {
            Minecraft.getInstance().setScreen(null);
            server("gamemode creative @p");
        });

        // --- дневник: все узлы открыты ---
        int journalStart = itemsStart + 32;
        at(journalStart, () -> {
            List<String> facts = new ArrayList<>();
            for (int tab = 0; tab < 5; tab++) {
                for (JournalEntries.Node node : JournalEntries.nodes(tab)) {
                    facts.add(node.fact());
                }
            }
            ClientJournal.apply(new SyncJournalPacket(facts, true));
        });
        at(journalStart + 12, () -> shot("journal_tab0"));
        for (int tabI = 1; tabI < 5; tabI++) {
            int idx = tabI;
            at(journalStart + 12 + idx * 8, () -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.screen instanceof JournalScreen journal) {
                    journal.debugTab(idx);
                }
            });
            at(journalStart + 12 + idx * 8 + 5, () -> shot("journal_tab" + idx));
        }
        at(journalStart + 12 + 5 * 8 + 2, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(null);
            if (guiScaleBackup >= 0) {
                mc.options.guiScale().set(guiScaleBackup);
            }
        });

        // --- вид на биом ---
        int vistaStart = journalStart + 62;
        at(vistaStart, () -> {
            camera(CameraType.FIRST_PERSON, true);
            BlockPos pos = biomePos != null ? biomePos : BlockPos.ZERO;
            server("tp @p " + pos.getX() + ".5 " + (pos.getY() + 34) + " " + pos.getZ() + ".5 0 32");
        });
        // чанкам нужно время на генерацию после телепорта — кадр через 50 тиков, не через 12
        // пауза от потери фокуса может перекрыть кадр — закрываем любые экраны перед съёмкой
        at(vistaStart + 49, () -> Minecraft.getInstance().setScreen(null));
        at(vistaStart + 50, () -> shot("vista_overview"));
        at(vistaStart + 54, () -> {
            BlockPos pos = biomePos != null ? biomePos : BlockPos.ZERO;
            // над пологом, а не внутри него: +13 по y, взгляд чуть вниз — вид и под крону, и вдаль
            server("execute positioned " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                    + " run tp @p ~ ~13 ~ 45 14");
        });
        at(vistaStart + 73, () -> Minecraft.getInstance().setScreen(null));
        at(vistaStart + 74, () -> shot("vista_ground_a"));
        at(vistaStart + 78, () -> {
            BlockPos pos = biomePos != null ? biomePos : BlockPos.ZERO;
            server("execute positioned " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                    + " run tp @p ~30 ~13 ~30 225 14");
        });
        at(vistaStart + 97, () -> Minecraft.getInstance().setScreen(null));
        at(vistaStart + 98, () -> shot("vista_ground_b"));

        // --- ночь: светлячки под пологом ---
        at(vistaStart + 100, () -> {
            server("time set 15000");
            BlockPos pos = biomePos != null ? biomePos : BlockPos.ZERO;
            server("execute positioned " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                    + " run tp @p ~8 ~3 ~8 45 6");
        });
        at(vistaStart + 116, () -> Minecraft.getInstance().setScreen(null));
        at(vistaStart + 118, () -> shot("night_fireflies"));
        at(vistaStart + 120, () -> server("time set 6000"));

        // --- финал ---
        at(vistaStart + 126, () -> {
            Minecraft mc = Minecraft.getInstance();
            camera(CameraType.FIRST_PERSON, false);
            try {
                Files.writeString(new File(mc.gameDirectory, "shots/_done.txt").toPath(), "done");
                // одноразовость: убираем флаг, чтобы сессия не зацикливалась
                Files.deleteIfExists(new File(mc.gameDirectory, "photoshoot.flag").toPath());
            } catch (IOException ignored) {
            }
            finished = true;
        });
    }

    private static void equip(String head, String chest, String legs, String feet) {
        server("item replace entity @p armor.head with " + head);
        server("item replace entity @p armor.chest with " + chest);
        server("item replace entity @p armor.legs with " + legs);
        server("item replace entity @p armor.feet with " + feet);
    }

    private static void locateCanopyBiome() {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer srv = mc.getSingleplayerServer();
        if (srv == null) {
            return;
        }
        srv.execute(() -> {
            ServerLevel level = srv.overworld();
            Predicate<Holder<Biome>> canopy = h -> h.unwrapKey()
                    .map(k -> k.location().getNamespace().equals(Canopy.MOD_ID))
                    .orElse(false);
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(canopy,
                    level.getSharedSpawnPos(), 6400, 32, 64);
            if (found != null) {
                biomePos = found.getFirst();
            }
        });
    }

    private static void at(int at, Runnable run) {
        steps.add(new Step(at, run));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (finished) {
            if (active()) {
                finished = false;
                tick = -1;
                biomePos = null;
                buildSteps();
                // чистим старые снимки
                Minecraft mc = Minecraft.getInstance();
                File dir = new File(mc.gameDirectory, "shots");
                File[] old = dir.listFiles();
                if (old != null) {
                    for (File f : old) {
                        //noinspection ResultOfMethodCallIgnored
                        f.delete();
                    }
                }
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }
        tick++;
        if (tick > 0 && tick % 55 == 0) {
            server("weather clear 100000");
        }
        for (Step step : steps) {
            if (step.at == tick) {
                try {
                    step.run.run();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
