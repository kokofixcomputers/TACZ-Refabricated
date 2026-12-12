package cn.sh1rocu.tacz.api.event;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.SbmBufferSource;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.player.Player;

@Environment(EnvType.CLIENT)
public class RenderPlayerEvent extends PlayerEvent {
    private final AvatarRenderer<?> renderer;
    private final float partialTick;
    private final PoseStack poseStack;
    private final SbmBufferSource multiBufferSource;
    private final int packedLight;

    public static final Event<PreCallback> PRE = EventFactory.createArrayBacked(PreCallback.class, callbacks -> event -> {
        for (PreCallback callback : callbacks) {
            callback.post(event);
        }
    });

    public static final Event<PostCallback> POST = EventFactory.createArrayBacked(PostCallback.class, callbacks -> event -> {
        for (PostCallback callback : callbacks)
            callback.post(event);
    });


    public interface PreCallback {
        void post(Pre event);
    }

    public interface PostCallback {
        void post(Post event);
    }

    protected RenderPlayerEvent(Player player, AvatarRenderer<?> renderer, float partialTick, PoseStack poseStack, SbmBufferSource multiBufferSource, int packedLight) {
        super(player);
        this.renderer = renderer;
        this.partialTick = partialTick;
        this.poseStack = poseStack;
        this.multiBufferSource = multiBufferSource;
        this.packedLight = packedLight;
    }

    public AvatarRenderer<?> getRenderer() {
        return renderer;
    }

    public float getPartialTick() {
        return partialTick;
    }

    public PoseStack getPoseStack() {
        return poseStack;
    }

    public SbmBufferSource getMultiBufferSource() {
        return multiBufferSource;
    }

    public int getPackedLight() {
        return packedLight;
    }

    public static class Pre extends RenderPlayerEvent implements ICancellableEvent {
        public Pre(Player player, AvatarRenderer<?> renderer, float partialTick, PoseStack poseStack, SbmBufferSource multiBufferSource, int packedLight) {
            super(player, renderer, partialTick, poseStack, multiBufferSource, packedLight);
        }
    }

    public static class Post extends RenderPlayerEvent {
        public Post(Player player, AvatarRenderer<?> renderer, float partialTick, PoseStack poseStack, SbmBufferSource multiBufferSource, int packedLight) {
            super(player, renderer, partialTick, poseStack, multiBufferSource, packedLight);
        }
    }
}