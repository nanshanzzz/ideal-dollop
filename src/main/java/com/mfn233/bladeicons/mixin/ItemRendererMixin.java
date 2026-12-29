package com.mfn233.bladeicons.mixin;

import com.mfn233.bladeicons.BladeIconRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Cancellable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拦截原版物品 GUI 渲染。选 renderGuiItem(GuiGraphics, ItemStack, int, int) 作锚点：
 * 它是原版类的方法，不依赖重锋/拔刀剑内部实现，因此不会因为重锋改代码就注入失败
 * （rough_blade 就是注入拔刀剑自身类才崩的）。
 *
 * 注意：renderGuiItem 内部还会被调用很多次（物品栏、容器、手持、配方书图标等），
 * 是否真的替换成图标由 RenderPolicy + 配置 policy 决定。
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {

    @Inject(method = "renderGuiItem(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/ItemStack;II)V",
            at = @At("HEAD"), cancellable = true)
    private void bladeicons$onRenderGuiItem(GuiGraphics guiGraphics, ItemStack stack, int x, int y, @Cancellable CallbackInfo ci) {
        try {
            if (BladeIconRenderer.tryDraw(guiGraphics, stack, x, y)) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // 图标路径任何异常都放行原版渲染，绝不能因为本模组把游戏画崩
        }
    }
}
