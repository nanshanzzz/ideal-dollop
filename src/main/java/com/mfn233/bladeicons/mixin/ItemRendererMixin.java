package com.mfn233.bladeicons.mixin;

import com.mfn233.bladeicons.BladeIconRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拦截原版物品 GUI 渲染。选 renderGuiItem(GuiGraphics, ItemStack, int, int) 作锚点：
 * 它是原版类的方法，不依赖重锋/拔刀剑内部实现，因此不会因为重锋改代码就注入失败。
 *
 * 1.20.1（Forge 47.x）要点：GUI 物品渲染类就是 ItemRenderer
 * （net.minecraft.client.renderer.ItemRenderer），其 renderGuiItem(GuiGraphics, ItemStack, int, int)
 * 即 GUI 绘制入口。ItemRenderDispatcher 是 1.21.2+ 才拆出的类，1.20.1 并不存在，
 * 不能用它做 @Mixin 目标，否则编译报 “cannot find symbol: class ItemRenderDispatcher”。
 *
 * 另外 @Cancellable 不是标准 Mixin 注解（那是 MixinExtras 的语法），
 * 标准 Mixin 只要在 @Inject 上写 cancellable = true 即可。
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {

    @Inject(method = "renderGuiItem(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/ItemStack;II)V",
            at = @At("HEAD"), cancellable = true)
    private void bladeicons$onRenderGuiItem(GuiGraphics guiGraphics, ItemStack stack, int x, int y, CallbackInfo ci) {
        try {
            if (BladeIconRenderer.tryDraw(guiGraphics, stack, x, y)) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // 图标路径任何异常都放行原版渲染，绝不能因为本模组把游戏画崩
        }
    }
}
