package com.mfn233.bladeicons;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderBuffers;

import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把一把刀离屏渲染进 RenderTarget，读像素存成 PNG。
 * 每帧只处理一张，避免卡顿。1.20.1 移植：GlStateManager-&gt;RenderSystem，Framebuffer-&gt;RenderTarget，
 * renderItemIntoGUI-&gt;ItemRenderer.renderGuiItem(GuiGraphics,...)。
 *
 * 注意：离屏渲染是本项目最容易因版本/环境差异出问题的一环。若烘焙出的图标全透明或花屏，
 * 优先对照 1.20.1 原版 GuiGraphics/ItemRenderer 的投影矩阵设置调整 bake() 里的矩阵部分。
 */
public final class BladeIconBaker {

    /** 烘焙覆盖的槽位范围：1.5 个槽位 */
    public static final float AREA = 24.0F;
    /** 物品在画布里的起点，使 16x16 槽位居中 */
    public static final int MARGIN = 4;

    private static final LinkedList<Object[]> QUEUE = new LinkedList<>();
    private static final Map<String, Long> ENQUEUED_AT = new HashMap<>();
    private static final Set<String> PENDING = new HashSet<>();
    private static boolean baking = false;
    private static final Map<String, Long> VERIFY = new HashMap<>();
    private static final Map<String, ItemStack> VERIFY_STACK = new HashMap<>();

    private BladeIconBaker() {
    }

    public static boolean isBaking() {
        return baking;
    }

    public static int pendingCount() {
        return PENDING.size();
    }

    public static void enqueue(String key, ItemStack stack) {
        if (PENDING.add(key)) {
            QUEUE.add(new Object[]{key, stack.copy()});
            ENQUEUED_AT.put(key, System.currentTimeMillis());
        }
    }

    public static File dir() {
        return new File(Minecraft.getInstance().gameDirectory, "config/mfn_bladeicons/icons");
    }

    public static File fileFor(String key) {
        return new File(dir(), key + ".png");
    }

    /** 客户端 tick：驱动队列与核验（在 ClientTickEvent END 调用）。 */
    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        processVerify();
        if (QUEUE.isEmpty()) {
            return;
        }
        if (mc.player == null || mc.level == null) {
            return;
        }
        Object[] job = QUEUE.peek();
        if (job == null) {
            return;
        }
        String key = (String) job[0];
        Long at = ENQUEUED_AT.get(key);
        if (at != null && System.currentTimeMillis() - at < BladeIconConfig.bakeDelayMs.get()) {
            return;
        }
        QUEUE.poll();
        ENQUEUED_AT.remove(key);
        ItemStack stack = (ItemStack) job[1];
        try {
            if (bake(key, stack)) {
                if (BladeIconConfig.debug.get()) {
                    BladeIcons.LOGGER.info("Baked {}", key);
                }
            } else {
                BladeIconRenderer.onFailed(key);
            }
        } catch (Throwable t) {
            BladeIconRenderer.onFailed(key);
            BladeIcons.LOGGER.warn("Bake failed for " + key, t);
        }
        PENDING.remove(key);
    }

    public static List<String> drainQueue() {
        List<String> keys = new ArrayList<>();
        for (Object[] job : QUEUE) {
            keys.add((String) job[0]);
        }
        QUEUE.clear();
        PENDING.clear();
        return keys;
    }

    /** 离屏渲染一把刀到 PNG。返回是否成功。 */
    public static boolean bake(String key, ItemStack stack) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        int size = BladeIconConfig.size.get();

        // 1.20.1: RenderTarget is abstract; TextureTarget provides a usable off-screen texture target.
        RenderTarget rt = new TextureTarget(size, size, true, Minecraft.ON_OSX);
        rt.bindWrite(true);

        // 清屏为全透明
        RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);

        // GUI 正交投影：可见 z 为 [-3000,-1000]，坐标系需推到 -2000（对齐原版 setupOverlay）
        Matrix4f proj = new Matrix4f().setOrtho(0.0F, AREA, AREA, 0.0F, 1000.0F, 3000.0F);
        RenderSystem.setProjectionMatrix(proj, VertexSorting.ORTHOGRAPHIC_Z);

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        // 构造一个 GuiGraphics 走原版物品渲染路径；bufferSource 用 RenderBuffers 的
        RenderBuffers buffers = mc.renderBuffers();
        GuiGraphics g = new GuiGraphics(mc, buffers.bufferSource());

        baking = true;
        try {
            // 1.20.1：GUI 物品绘制入口是 GuiGraphics.renderItem，不是 ItemRenderer.renderGuiItem
            // 预热两遍：第一遍触发模型/贴图加载，第二遍才拍到完整画面
            g.renderItem(stack, MARGIN, MARGIN);
            buffers.bufferSource().endBatch();
            rt.bindWrite(true);
            RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            g.renderItem(stack, MARGIN, MARGIN);
            buffers.bufferSource().endBatch();
        } catch (Throwable t) {
            baking = false;
            rt.unbindWrite();
            rt.destroyBuffers();
            throw new RuntimeException(t);
        } finally {
            baking = false;
        }

        // 读像素
        ByteBuffer buffer = ByteBuffer.allocateDirect(size * size * 4);
        RenderSystem.bindTexture(rt.getColorTextureId());
        GL11.glReadPixels(0, 0, size, size, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);

        rt.unbindWrite();
        rt.destroyBuffers();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int yy = 0; yy < size; yy++) {
            for (int xx = 0; xx < size; xx++) {
                int i = ((size - 1 - yy) * size + xx) * 4;
                int r = buffer.get(i) & 0xFF;
                int gg = buffer.get(i + 1) & 0xFF;
                int b = buffer.get(i + 2) & 0xFF;
                int a = buffer.get(i + 3) & 0xFF;
                image.setRGB(xx, yy, (a << 24) | (r << 16) | (gg << 8) | b);
            }
        }

        File file = fileFor(key);
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            return false;
        }
        ImageIO.write(image, "PNG", file);
        writeSignature(key, BladeIconRenderer.signatureOf(stack));
        BladeIconRenderer.onBaked(key);

        if (BladeIconConfig.verifyDelayMs.get() > 0) {
            VERIFY.put(key, System.currentTimeMillis() + BladeIconConfig.verifyDelayMs.get());
            VERIFY_STACK.put(key, stack.copy());
        }
        return true;
    }

    private static void processVerify() {
        if (VERIFY.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<String> due = new ArrayList<>();
        for (Map.Entry<String, Long> e : VERIFY.entrySet()) {
            if (now >= e.getValue()) {
                due.add(e.getKey());
            }
        }
        for (String key : due) {
            VERIFY.remove(key);
            ItemStack stack = VERIFY_STACK.remove(key);
            if (stack == null) {
                continue;
            }
            File target = fileFor(key);
            byte[] before = readBytes(target);
            try {
                if (bake(key, stack)) {
                    byte[] after = readBytes(target);
                    if (before != null && after != null && !java.util.Arrays.equals(before, after)) {
                        BladeIcons.LOGGER.info("[BladeIcons] icon updated on verify: {}", key);
                    }
                }
            } catch (Throwable t) {
                BladeIcons.LOGGER.warn("Verify bake failed for " + key, t);
            }
        }
    }

    private static byte[] readBytes(File f) {
        try {
            return java.nio.file.Files.readAllBytes(f.toPath());
        } catch (Exception e) {
            return null;
        }
    }

    private static File sigFile(String key) {
        return new File(dir(), key + ".sig");
    }

    public static void writeSignature(String key, String signature) {
        try {
            File f = sigFile(key);
            File parent = f.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                parent.mkdirs();
            }
            java.nio.file.Files.write(f.toPath(),
                    (signature == null ? "" : signature).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    public static boolean signatureMatches(String key, String signature) {
        File f = sigFile(key);
        if (!new File(dir(), key + ".png").isFile()) {
            return true;
        }
        if (!f.isFile()) {
            return false;
        }
        try {
            String stored = new String(java.nio.file.Files.readAllBytes(f.toPath()),
                    java.nio.charset.StandardCharsets.UTF_8).trim();
            return stored.equals(signature == null ? "" : signature.trim());
        } catch (Exception e) {
            return false;
        }
    }

    public static void invalidate(String key) {
        File png = new File(dir(), key + ".png");
        File sig = sigFile(key);
        if (png.isFile()) {
            png.delete();
        }
        if (sig.isFile()) {
            sig.delete();
        }
    }
}
