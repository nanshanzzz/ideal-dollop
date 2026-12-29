package com.mfn233.bladeicons.mixin;

import com.mfn233.bladeicons.BladeIconRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 拦截原版物品 GUI 渲染。
 *
 * 1.20.1（Forge 47.x）要点：GUI 物品图标的真正绘制入口是
 * GuiGraphics.renderItem(ItemStack, int, int)，而不是 ItemRenderer.renderGuiItem。
 * 1.20.1 里 net.minecraft.client.renderer.ItemRenderer 这个类已经不存在
 * （GUI 渲染逻辑挪到了 GuiGraphics；ItemRenderer 只剩实体/手上3D渲染，且在 entity 子包）。
 * 所以 @Mixin 目标必须是 GuiGraphics，方法锚点用 renderItem。
 *
 * 另外 @Cancellable 不是标准 Mixin 注解（那是 MixinExtras 语法），
 * 标准 Mixin 在 @Inject 上写 cancellable = true 即可。
 * renderItem 返回 GuiGraphics，所以回调用 CallbackInfoReturnable<GuiGraphics>。
 */
@Mixin(GuiGraphics.class)
public abstract class ItemRendererMixin {

    @Inject(method = "renderItem(Lnet/minecraft/world/item/ItemStack;II)Lnet/minecraft/client/gui/GuiGraphics;",
            at = @At("HEAD"), cancellable = true)
    private void bladeicons$onRenderItem(ItemStack stack, int x, int y,
                                         CallbackInfoReturnable<GuiGraphics> cir) {
        try {
            if (BladeIconRenderer.tryDraw((GuiGraphics) (Object) this, stack, x, y)) {
                cir.setReturnValue((GuiGraphics) (Object) this);
            }
        } catch (Throwable ignored) {
            // 图标路径任何异常都放行原版渲染，绝不能因为本模组把游戏画崩
        }
    }
}
