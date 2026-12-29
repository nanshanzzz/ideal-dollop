package com.mfn233.bladeicons;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 在物品界面用烘焙好的图标替代拔刀剑的 3D 渲染（1.20.1）。
 * 与原版思路一致：key/签名定位 PNG -> 注册成动态纹理 -> GuiGraphics.blit 画出来。
 */
public final class BladeIconRenderer {

    private static final Map<String, ResourceLocation> ICONS = new HashMap<>();
    private static final Set<String> QUEUED = new HashSet<>();
    private static final Set<String> BROKEN = new HashSet<>();
    private static final Map<String, Long> RETRY_AFTER = new HashMap<>();

    public static int guiCalls = 0;
    public static int iconDraws = 0;
    public static int loadAttempts = 0;
    public static int loadFails = 0;
    public static int drawErrors = 0;

    private BladeIconRenderer() {
    }

    /** 由 Mixin 在 ItemRenderer.renderGuiItem 头部调用。返回 true 表示已画图标、应取消原渲染。 */
    public static boolean tryDraw(GuiGraphics guiGraphics, ItemStack stack, int x, int y) {
        if (!BladeIconConfig.enabled.get() || BladeIconBaker.isBaking()) {
            return false;
        }
        String key = keyOf(stack);
        if (key == null) {
            return false;
        }
        if (!RenderPolicy.shouldSubstitute(Minecraft.getInstance(), stack)) {
            return false;
        }
        guiCalls++;

        Long retryAt = RETRY_AFTER.get(key);
        if (retryAt != null && System.currentTimeMillis() < retryAt) {
            return false;
        }
        if (!BladeIconBaker.signatureMatches(key, signatureOf(stack))) {
            ICONS.remove(key);
            BladeIconBaker.invalidate(key);
            return false;
        }
        ResourceLocation rl = ICONS.get(key);
        if (rl == null) {
            loadAttempts++;
            rl = load(key);
            if (rl == null) {
                loadFails++;
                RETRY_AFTER.put(key, System.currentTimeMillis() + 30000L);
                if (BladeIconConfig.autoBake.get() && !BROKEN.contains(key) && !QUEUED.contains(key)) {
                    QUEUED.add(key);
                    BladeIconBaker.enqueue(key, stack);
                }
                return false;
            }
            ICONS.put(key, rl);
        }
        try {
            draw(guiGraphics, rl, x, y);
        } catch (Throwable t) {
            drawErrors++;
            if (drawErrors <= 5) {
                BladeIcons.LOGGER.warn("Icon draw failed ({})", drawErrors, t);
            }
            return false;
        }
        iconDraws++;
        return true;
    }

    private static void draw(GuiGraphics g, ResourceLocation rl, int x, int y) {
        int size = (int) Math.round(16.0D * 1.5D * BladeIconConfig.iconScaleF());
        int cx = x + Math.round(8 + BladeIconConfig.iconOffsetXF() * 16.0F) - size / 2;
        int cy = y + Math.round(8 + BladeIconConfig.iconOffsetYF() * 16.0F) - size / 2;
        // GuiGraphics.blit(tex, x, y, z, uOffset, vOffset, width, height, texWidth, texHeight)
        g.blit(rl, cx, cy, 0, 0.0F, 0.0F, size, size, size, size);
        // 确保混合正确（图标带透明通道）
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static ResourceLocation load(String key) {
        File file = BladeIconBaker.fileFor(key);
        if (!file.isFile()) {
            return null;
        }
        try {
            // 1.20.1：DynamicTexture 构造只认 NativeImage，不再接受 BufferedImage。
            // PNG 直接从文件流读成 NativeImage。
            NativeImage nativeImage;
            try (java.io.InputStream in = java.nio.file.Files.newInputStream(file.toPath())) {
                nativeImage = NativeImage.read(in);
            }
            if (nativeImage == null) {
                return null;
            }
            DynamicTexture tex = new DynamicTexture(nativeImage);
            ResourceLocation rl = new ResourceLocation(Tags.MOD_ID, "icons/" + key);
            Minecraft.getInstance().getTextureManager().register(rl, tex);
            return rl;
        } catch (Exception e) {
            BladeIcons.LOGGER.warn("Failed to load icon {}: {}", key, e.toString());
            return null;
        }
    }

    public static void forgetAll() {
        ICONS.clear();
        QUEUED.clear();
        BROKEN.clear();
        RETRY_AFTER.clear();
        guiCalls = 0;
        iconDraws = 0;
        loadAttempts = 0;
        loadFails = 0;
        drawErrors = 0;
    }

    public static void forgetKey(String key) {
        BROKEN.remove(key);
        ICONS.remove(key);
        QUEUED.remove(key);
    }

    public static void onBaked(String key) {
        QUEUED.remove(key);
        BROKEN.remove(key);
        ICONS.remove(key);
    }

    public static void onFailed(String key) {
        QUEUED.remove(key);
        BROKEN.add(key);
    }

    /** 图标"身份签名"：只取稳定字段（registry + ModelName + TextureName），不含会变的击杀数等。 */
    public static String signatureOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation reg = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (reg == null) {
            return null;
        }
        String model = "";
        String texture = "";
        if (stack.hasTag()) {
            var tag = stack.getTag();
            if (tag != null) {
                model = tag.getString("ModelName");
                texture = tag.getString("TextureName");
            }
        }
        return reg.toString() + "|" + stack.getDamageValue() + "|" + model + "|" + texture;
    }

    /** 缓存键：签名哈希 + 可读前缀，确保不同刀不同键。 */
    public static String keyOf(ItemStack stack) {
        String sig = signatureOf(stack);
        if (sig == null) {
            return null;
        }
        String full = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem()).toString().toLowerCase();
        if (!full.contains("slashblade") && !isSlashBladeClass(stack.getItem().getClass())) {
            return null;
        }
        String prefix = sanitize(full);
        if (prefix.length() > 40) {
            prefix = prefix.substring(0, 40);
        }
        return prefix + "__" + Integer.toHexString(sig.hashCode());
    }

    private static boolean isSlashBladeClass(Class<?> c) {
        while (c != null && c != Object.class) {
            String n = c.getName().toLowerCase();
            if (n.contains("slashblade") || n.contains("slashblades")) {
                return true;
            }
            c = c.getSuperclass();
        }
        return false;
    }

    static String sanitize(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "none";
        }
        String s = raw.toLowerCase();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }
}
