package com.tacz.guns.compat.iris;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;

/** Exposes the actual Iris buffer so stencil passes can flush before changing render state. */
public interface IUnflushableWrapper {
    SbmBufferSource tacz$getWrapped();
}