package com.mfn233.bladeicons.command;

import com.mfn233.bladeicons.BladeIconBaker;
import com.mfn233.bladeicons.BladeIconConfig;
import com.mfn233.bladeicons.BladeIconRenderer;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

import java.io.File;

import static net.minecraft.commands.Commands.literal;

/** /bladeicons status|auto|build|tune|dump|clear */
public final class BladeIconsCommand {

    private BladeIconsCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(literal("bladeicons")
                // status
                .then(literal("status").executes(c -> {
                    var s = c.getSource();
                    s.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
                            "BladeIcons 1.20.1 | enabled=" + BladeIconConfig.enabled.get()
                                    + " policy=" + BladeIconConfig.policy.get()
                                    + " size=" + BladeIconConfig.size.get()
                                    + "\n  guiCalls=" + BladeIconRenderer.guiCalls
                                    + " iconDraws=" + BladeIconRenderer.iconDraws
                                    + " loadAttempts=" + BladeIconRenderer.loadAttempts
                                    + " loadFails=" + BladeIconRenderer.loadFails
                                    + " drawErrors=" + BladeIconRenderer.drawErrors
                                    + "\n  pending=" + BladeIconBaker.pendingCount()
                                    + " dir=" + BladeIconBaker.dir().getAbsolutePath()),
                            false);
                    return 1;
                }))
                // auto on|off
                .then(literal("auto")
                        .then(literal("on").executes(c -> {
                            BladeIconConfig.enabled.set(true);
                            BladeIconConfig.autoBake.set(true);
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BladeIcons: enabled+autoBake=ON"), true);
                            return 1;
                        }))
                        .then(literal("off").executes(c -> {
                            BladeIconConfig.enabled.set(false);
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BladeIcons: enabled=OFF"), true);
                            return 1;
                        }))
                )
                // build [all]
                .then(literal("build")
                        .executes(c -> {
                            int n = buildAll(false);
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BladeIcons: 已入队 " + n + " 把（当前持有的刀）"), false);
                            return 1;
                        })
                        .then(literal("all").executes(c -> {
                            int n = buildAll(true);
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BladeIcons: 已入队 " + n + " 个物品"), false);
                            return 1;
                        }))
                )
                // tune scale|offx|offy <value>
                .then(literal("tune")
                        .then(literal("scale").then(Commands.argument("v", DoubleArgumentType.doubleArg(0.05, 4.0)).executes(c -> {
                            BladeIconConfig.iconScale.set(DoubleArgumentType.getDouble(c, "v"));
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("iconScale=" + BladeIconConfig.iconScale.get()), true);
                            return 1;
                        })))
                        .then(literal("offx").then(Commands.argument("v", DoubleArgumentType.doubleArg(-4.0, 4.0)).executes(c -> {
                            BladeIconConfig.iconOffsetX.set(DoubleArgumentType.getDouble(c, "v"));
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("iconOffsetX=" + BladeIconConfig.iconOffsetX.get()), true);
                            return 1;
                        })))
                        .then(literal("offy").then(Commands.argument("v", DoubleArgumentType.doubleArg(-4.0, 4.0)).executes(c -> {
                            BladeIconConfig.iconOffsetY.set(DoubleArgumentType.getDouble(c, "v"));
                            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("iconOffsetY=" + BladeIconConfig.iconOffsetY.get()), true);
                            return 1;
                        })))
                )
                // dump：导出当前手持刀的 key/签名，便于排查"撞车"
                .then(literal("dump").executes(c -> {
                    var held = c.getSource().getPlayer().getMainHandItem();
                    String key = BladeIconRenderer.keyOf(held);
                    String sig = BladeIconRenderer.signatureOf(held);
                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(
                            "key=" + key + "\nsig=" + sig), false);
                    return 1;
                }))
                // clear：清空缓存
                .then(literal("clear").executes(c -> {
                    File dir = BladeIconBaker.dir();
                    int n = 0;
                    if (dir.isDirectory()) {
                        File[] fs = dir.listFiles();
                        if (fs != null) {
                            for (File f : fs) {
                                if (f.isFile() && (f.getName().endsWith(".png") || f.getName().endsWith(".sig"))) {
                                    if (f.delete()) {
                                        n++;
                                    }
                                }
                            }
                        }
                    }
                    BladeIconRenderer.forgetAll();
                    final int deleted = n;
                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BladeIcons: 已清 " + deleted + " 个缓存文件"), true);
                    return 1;
                }))
        );
    }

    /** 把当前玩家背包里的可识别刀入队。all=true 时额外扫描物品注册表（量大，慎用）。 */
    private static int buildAll(boolean all) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) {
            return 0;
        }
        int n = 0;
        for (var stack : mc.player.getInventory().items) {
            if (!stack.isEmpty() && BladeIconRenderer.keyOf(stack) != null) {
                BladeIconBaker.enqueue(BladeIconRenderer.keyOf(stack), stack);
                n++;
            }
        }
        if (all) {
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                var stack = new net.minecraft.world.item.ItemStack(item);
                if (BladeIconRenderer.keyOf(stack) != null) {
                    BladeIconBaker.enqueue(BladeIconRenderer.keyOf(stack), stack);
                    n++;
                }
            }
        }
        return n;
    }
}
