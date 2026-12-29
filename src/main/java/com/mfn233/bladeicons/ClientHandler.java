package com.mfn233.bladeicons;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 客户端事件：用 ClientTick 驱动烘焙队列（每帧最多处理一张）。 */
public final class ClientHandler {

    private ClientHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            BladeIconBaker.onClientTick();
        }
    }
}
