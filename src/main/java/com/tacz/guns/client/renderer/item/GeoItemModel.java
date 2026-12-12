package com.tacz.guns.client.renderer.item;

import com.github.mcmodderanchor.simplebedrockmodel.v1.client.render.RecordingBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tacz.guns.util.RenderHelper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Client item model type {@code tacz:geo}. It behaves like {@code minecraft:special} but, unlike a
 * {@link SpecialModelRenderer}, it knows the {@link ItemDisplayContext} (via {@link Arg}), which TACZ's
 * renderers need. Items reference it from {@code assets/tacz/items/<id>.json}.
 */
@Environment(EnvType.CLIENT)
public final class GeoItemModel implements ItemModel {
    public static final Identifier TYPE_ID = Identifier.fromNamespaceAndPath("tacz", "geo");

    /** Not a record: identity semantics (the stack changes every tick for animated guns). */
    public static final class Arg {
        public final ItemStack stack;
        public final ItemDisplayContext ctx;

        Arg(ItemStack stack, ItemDisplayContext ctx) {
            this.stack = stack;
            this.ctx = ctx;
        }
    }

    private static final Vector3fc[] EXTENTS = {new Vector3f(0, 0, 0), new Vector3f(1, 1, 1)};

    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;
    private final SpecialModelRenderer<Arg> renderer = new SpecialModelRenderer<>() {
        @Override
        public void submit(@Nullable Arg arg, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
            if (arg == null) {
                return;
            }
            TaczItemRenderers.ItemDraw draw = TaczItemRenderers.get(arg.stack.getItem());
            if (draw == null) {
                return;
            }
            RecordingBufferSource source = new RecordingBufferSource();
            RenderHelper.begin(source);
            try {
                draw.draw(arg.stack, arg.ctx, poseStack, source, light, overlay);
            } finally {
                RenderHelper.end();
            }
            source.flush(collector);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            for (Vector3fc v : EXTENTS) {
                output.accept(v);
            }
        }

        @Override
        public @Nullable Arg extractArgument(ItemStack stack) {
            return null; // the context is only known in update(); see below
        }
    };

    private GeoItemModel(ModelRenderProperties properties, Matrix4fc transformation) {
        this.properties = properties;
        this.transformation = transformation;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
                       @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        // The GUI item atlas caches by this identity list; without distinct elements every geo item shares one slot.
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(item.getItem());
        output.appendModelIdentityElement(item.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
        output.appendModelIdentityElement(displayContext);
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        output.setAnimated(); // guns animate every frame; never cache
        layer.setExtents(() -> EXTENTS);
        layer.setLocalTransform(this.transformation);
        layer.setupSpecialModel(this.renderer, new Arg(item, displayContext));
        this.properties.applyToLayer(layer, displayContext);
    }

    public record Unbaked(Identifier base) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base)).apply(i, Unbaked::new));

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(this.base);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel model = baker.getModel(this.base);
            ModelRenderProperties props = ModelRenderProperties.fromResolvedModel(baker, model, model.getTopTextureSlots());
            return new GeoItemModel(props, transformation);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }

    public static void register() {
        net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.ITEM_MODEL_TYPE, TYPE_ID, Unbaked.MAP_CODEC);
    }
}
