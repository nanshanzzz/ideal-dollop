package com.mfn233.bladeicons;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 配置（Forge 1.20.1 ForgeConfigSpec）。
 * 语义与原 1.12.2 版保持一致：enabled / autoBake / size / policy / skipDamaged / blacklist / 调参项。
 */
public final class BladeIconConfig {

    public static ForgeConfigSpec.BooleanValue enabled;
    public static ForgeConfigSpec.BooleanValue autoBake;
    public static ForgeConfigSpec.IntValue size;
    public static ForgeConfigSpec.ConfigValue<String> policy;
    public static ForgeConfigSpec.BooleanValue skipDamaged;
    public static ForgeConfigSpec.BooleanValue debug;
    public static ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> blacklist;

    public static ForgeConfigSpec.DoubleValue iconScale;
    public static ForgeConfigSpec.DoubleValue iconOffsetX;
    public static ForgeConfigSpec.DoubleValue iconOffsetY;
    public static ForgeConfigSpec.IntValue bakeDelayMs;
    public static ForgeConfigSpec.IntValue verifyDelayMs;

    public static final String POLICY_CREATIVE_AND_JEI = "CREATIVE_AND_JEI";
    public static final String POLICY_CREATIVE_ONLY = "CREATIVE_ONLY";
    public static final String POLICY_ALL_GUI = "ALL_GUI";

    private static ForgeConfigSpec SPEC;

    private BladeIconConfig() {
    }

    public static ForgeConfigSpec spec() {
        return SPEC;
    }

    public static void init() {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("general");
        enabled = b.comment("是否在物品界面用烘焙图标替代 3D 模型").define("enabled", true);
        autoBake = b.comment("自动补缺：缺少图标的刀会被排队烘焙（每帧 1 张）").define("autoBake", true);
        policy = b.comment("替换策略：CREATIVE_AND_JEI=创造栏与JEI用图标；CREATIVE_ONLY=仅创造栏；ALL_GUI=任何界面")
                .defineInList("policy", POLICY_CREATIVE_AND_JEI,
                        java.util.Arrays.asList(POLICY_CREATIVE_AND_JEI, POLICY_CREATIVE_ONLY, POLICY_ALL_GUI));
        skipDamaged = b.comment("破损的刀（耐久不满）是否强制显示模型").define("skipDamaged", false);
        size = b.comment("图标边长（像素）；改后需重建缓存").defineInRange("size", 128, 32, 512);
        debug = b.comment("在日志里输出烘焙细节").define("debug", false);
        blacklist = b.comment("注册名路径含这些词的物品不当作刀（刀魂、材料等）。不要排除 wrapper（包装状态的刀）")
                .define("blacklist", java.util.Arrays.asList(
                        "proudsoul", "fpn_core", "ofuda", "fluorite",
                        "sphere", "ingot", "crystal", "bladesoul"));
        b.pop();

        b.push("tuning");
        iconScale = b.comment("图标相对槽位缩放；可用 /bladeicons tune scale 热调")
                .defineInRange("iconScale", 1.0D, 0.05D, 4.0D);
        iconOffsetX = b.comment("图标横向偏移（槽位单位）").defineInRange("iconOffsetX", 0.5D, -4.0D, 4.0D);
        iconOffsetY = b.comment("图标纵向偏移（槽位单位）").defineInRange("iconOffsetY", 0.5D, -4.0D, 4.0D);
        bakeDelayMs = b.comment("入队后等待多少毫秒再烘焙，让模型贴图先加载完")
                .defineInRange("bakeDelayMs", 8000, 0, 60000);
        verifyDelayMs = b.comment("烘完多久再核验一次；结果不同则用新覆盖")
                .defineInRange("verifyDelayMs", 12000, 0, 120000);
        b.pop();

        SPEC = b.build();
    }

    public static String[] getBlacklist() {
        java.util.List<? extends String> l = blacklist.get();
        return l.toArray(new String[0]);
    }

    public static float iconScaleF() {
        return iconScale.get().floatValue();
    }

    public static float iconOffsetXF() {
        return iconOffsetX.get().floatValue();
    }

    public static float iconOffsetYF() {
        return iconOffsetY.get().floatValue();
    }
}
