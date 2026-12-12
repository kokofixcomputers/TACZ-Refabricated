package com.tacz.guns.compat.iris;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;

/** STAGE1 stub: shader-pack compat is redone against Iris for 26.3 in the compat stage. */
public final class IrisCompat {
    public static void initCompat() {
    }

    public static SbmBufferSource getHandBufferSource() {
        return null;
    }

    public static boolean isPackInUseQuick() {
        return false;
    }

    public static boolean isRenderShadow() {
        return false;
    }

    public static boolean isUsingRenderPack() {
        return false;
    }

    public static boolean endBatch(SbmBufferSource bufferSource) {
        return false;
    }
}
