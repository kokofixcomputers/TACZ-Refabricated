package com.tacz.guns.compat.shouldersurfing;

import com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing;

public class ShoulderSurfingCompatInner {
    public static boolean showCrosshair() {
        IShoulderSurfing api = IShoulderSurfing.getInstance();
        return api.isShoulderSurfing() && !api.isFreeLooking();
    }
}
