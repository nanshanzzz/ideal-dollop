package com.mfn233.bladeicons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.ItemStack;

/**
 * 决定是否在当前场合用图标替代 3D 渲染。
 * 1.20.1：创造栏是 {@link CreativeModeInventoryScreen}；JEI/其它容器界面按 policy 处理。
 */
public final class RenderPolicy {

    private RenderPolicy() {
    }

    public static boolean shouldSubstitute(Minecraft mc, ItemStack stack) {
        if (!BladeIconConfig.enabled.get()) {
            return false;
        }
        if (BladeIconBaker.isBaking()) {
            return false;
        }
        if (BladeIconConfig.skipDamaged.get() && stack.isDamaged()) {
            return false;
        }
        String policy = BladeIconConfig.policy.get();
        boolean inCreative = mc.screen instanceof CreativeModeInventoryScreen;
        if (BladeIconConfig.POLICY_CREATIVE_ONLY.equals(policy)) {
            return inCreative;
        }
        if (BladeIconConfig.POLICY_ALL_GUI.equals(policy)) {
            return true;
        }
        // CREATIVE_AND_JEI：创造栏 + 任何非创造容器界面（JEI 覆盖、配方界面等都算）
        return true;
    }

    /** 统计用：判断当前是否创造栏 */
    public static boolean isCreativeScreen(Minecraft mc) {
        return mc.screen instanceof CreativeModeInventoryScreen;
    }
}
