package com.mfn233.bladeicons;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * BladeIcons —— 1.20.1 移植版。
 * 纯客户端：把拔刀剑每把刀离屏烘焙成缓存图标，在创造栏 / JEI 里用 2D 图标替代 3D 渲染。
 * 拦截点在原版 ItemRenderer（经 Mixin），不依赖重锋内部实现，故不受重锋版本变动影响。
 */
@Mod(Tags.MOD_ID)
public class BladeIcons {

    public static final Logger LOGGER = LogUtils.getLogger();

    public BladeIcons() {
        // 配置：Forge 1.20.1 用 ForgeConfigSpec
        BladeIconConfig.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, BladeIconConfig.spec(), "bladeicons-client.toml");
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onClientSetup);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void onClientSetup(final FMLClientSetupEvent event) {
        LOGGER.info("BladeIcons 1.20.1 loaded: enabled={} autoBake={} size={} policy={}",
                BladeIconConfig.enabled.get(),
                BladeIconConfig.autoBake.get(),
                BladeIconConfig.size.get(),
                BladeIconConfig.policy.get());
        // 注册客户端 tick（驱动烘焙队列）
        MinecraftForge.EVENT_BUS.register(ClientHandler.class);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        com.mfn233.bladeicons.command.BladeIconsCommand.register(event.getDispatcher());
    }
}
