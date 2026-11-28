package io.github.krabek515.canopy.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class CanopyConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue WOUND_MINUTES;
    public static final ForgeConfigSpec.DoubleValue DOWNPOUR_MINUTES;
    public static final ForgeConfigSpec.DoubleValue EVENT_COOLDOWN_MINUTES;
    public static final ForgeConfigSpec.IntValue FLOOD_WARNING_SECONDS;
    public static final ForgeConfigSpec.IntValue DRY_SEASON_DAYS;
    public static final ForgeConfigSpec.IntValue WET_SEASON_DAYS;
    public static final ForgeConfigSpec.DoubleValue HEAT_GAIN_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue WETNESS_GAIN_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DRY_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue SPOILAGE_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue REPLACE_VANILLA_JUNGLES;
    public static final ForgeConfigSpec.DoubleValue BEAST_DENSITY_MULTIPLIER;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Джунглевые опасности. Сложность мира умножает эти числа, но не выключает механики.").push("body");
        WOUND_MINUTES = builder
                .comment("Сколько минут грязная открытая рана идёт до воспаления, и сколько ещё до лихорадки. Одинаково на всех сложностях.")
                .defineInRange("woundMinutesUntended", 10.0, 1.0, 60.0);
        DOWNPOUR_MINUTES = builder
                .comment("Сколько минут длится скриптованный ливень.")
                .defineInRange("downpourMinutes", 3.0, 1.0, 20.0);
        EVENT_COOLDOWN_MINUTES = builder
                .comment("Сколько минут после ливня или налёта следующее такое событие не начинается. Первый раз в сессии короче.")
                .defineInRange("eventCooldownMinutes", 40.0, 1.0, 180.0);
        FLOOD_WARNING_SECONDS = builder
                .comment("Сколько секунд гудит паводок, прежде чем вода сбивает тех, кто остался на дне русла.")
                .defineInRange("floodWarningSeconds", 45, 15, 90);
        DRY_SEASON_DAYS = builder
                .comment("Сколько игровых дней подряд длится сухой сезон.")
                .defineInRange("drySeasonDays", 6, 1, 60);
        WET_SEASON_DAYS = builder
                .comment("Сколько игровых дней подряд длится мокрый сезон: ливни и паводки вдвое чаще, дождь почти не прекращается.")
                .defineInRange("wetSeasonDays", 3, 1, 60);
        builder.pop();

        builder.comment("Множители скорости процессов тела. 1.0 — задуманная сложность, 0.0 выключает накопление.").push("rates");
        HEAT_GAIN_MULTIPLIER = builder
                .comment("Как быстро тело греется в джунглевой жаре. 0.0 — жара не убивает, но визуальные эффекты остаются.")
                .defineInRange("heatGainMultiplier", 1.0, 0.0, 3.0);
        WETNESS_GAIN_MULTIPLIER = builder
                .comment("Как быстро игрок промокает под дождём и в воде.")
                .defineInRange("wetnessGainMultiplier", 1.0, 0.0, 3.0);
        DRY_SPEED_MULTIPLIER = builder
                .comment("Как быстро игрок сохнет. Больше — быстрее сохнет.")
                .defineInRange("drySpeedMultiplier", 1.0, 0.1, 3.0);
        SPOILAGE_MULTIPLIER = builder
                .comment("Как быстро сырое мясо портится в инвентаре. 0.0 — не портится вовсе.")
                .defineInRange("spoilageMultiplier", 1.0, 0.0, 3.0);
        builder.pop();

        builder.comment("Мир и население.").push("world");
        REPLACE_VANILLA_JUNGLES = builder
                .comment("Подменять ли ванильные джунгли биомами Canopy. false — биомы мода можно найти только через /canopy locate в мире, где они уже есть.")
                .define("replaceVanillaJungles", true);
        BEAST_DENSITY_MULTIPLIER = builder
                .comment("Множитель частоты спавна зверей Canopy. 0.0 — звери не появляются сами (яйца и команды работают).")
                .defineInRange("beastDensityMultiplier", 1.0, 0.0, 2.0);
        builder.pop();
        SPEC = builder.build();
    }

    private CanopyConfig() {
    }
}
