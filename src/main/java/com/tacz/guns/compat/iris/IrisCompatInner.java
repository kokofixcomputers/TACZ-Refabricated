package com.tacz.guns.compat.iris;

import net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.shadows.ShadowRenderingState;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;

public class IrisCompatInner {
    public static SbmBufferSource getHandBufferSource() {
        var renderer = net.irisshaders.iris.pathways.HandRenderer.INSTANCE;
        return Iris.isPackInUseQuick() && renderer.isActive() ? renderer.getBufferSource() : null;
    }

    public static boolean isPackInUseQuick() {
        return Iris.isPackInUseQuick();
    }

    public static boolean isRenderShadow() {
        return ShadowRenderingState.areShadowsCurrentlyBeingRendered();
    }

    public static boolean endBatch(SbmBufferSource bufferSource) {
        if (bufferSource instanceof FullyBufferedMultiBufferSource fullyBufferedMultiBufferSource) {
            fullyBufferedMultiBufferSource.endBatch();
            return true;
        }
        return false;
    }
}