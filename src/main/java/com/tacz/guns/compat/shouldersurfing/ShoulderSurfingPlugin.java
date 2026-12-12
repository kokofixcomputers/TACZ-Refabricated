package com.tacz.guns.compat.shouldersurfing;

import com.github.exopandora.shouldersurfing.api.event.IEventBus;
import com.github.exopandora.shouldersurfing.api.plugin.IShoulderSurfingPlugin;
import com.tacz.guns.api.item.IGun;

public class ShoulderSurfingPlugin implements IShoulderSurfingPlugin {
    @Override
    public void register(IEventBus eventBus) {
        // holding a gun counts as "aiming" so the camera couples to the crosshair like it does for bows
        eventBus.register((com.github.exopandora.shouldersurfing.api.client.event.handler.ComputePlayerAimStateEventHandler) event -> {
            if (event.getEntity().getMainHandItem().getItem() instanceof IGun) {
                event.setResult(true);
            }
        });
    }
}
