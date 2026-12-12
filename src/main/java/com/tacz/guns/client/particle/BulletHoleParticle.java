package com.tacz.guns.client.particle;

import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.compat.sable.SableCompat;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.particles.BulletHoleOption;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Author: Forked from MrCrayfish, continued by Timeless devs
 */
public class BulletHoleParticle extends SingleQuadParticle {
    private final Direction direction;
    private final BlockPos pos;
    private final SableCompat.BulletHoleAttachment subLevelAttachment;
    private final float surfaceOffset;
    private int uOffset;
    private int vOffset;
    private float textureDensity;
    private boolean validAttachment = true;

    public BulletHoleParticle(ClientLevel world, double x, double y, double z, Direction direction, BlockPos pos, String ammoId, String gunId, String gunDisplayId, boolean incendiary) {
        super(world, x, y, z, getSprite(pos));
        this.initSpriteOffsets();
        this.direction = direction;
        this.pos = pos;
        this.subLevelAttachment = SableCompat.attachBulletHole(world, pos, new Vec3(x, y, z));
        if (this.subLevelAttachment != null) {
            Vec3 worldPosition = this.subLevelAttachment.worldPosition();
            this.setPos(worldPosition.x, worldPosition.y, worldPosition.z);
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
        }
        this.lifetime = this.getLifetimeFromConfig(world);
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.quadSize = 0.05F;

        BlockState state = world.getBlockState(pos);
        if (state.is(ModBlocks.TARGET) || shouldRemove() || !isBulletHoleEnabled(ammoId, gunId, gunDisplayId)) {
            this.validAttachment = false;
            this.lifetime = 1;
            this.alpha = 0.0F;
        }
        TimelessAPI.getGunDisplay(Identifier.parse(gunDisplayId), Identifier.parse(gunId)).ifPresent(gunIndex -> {
            float[] gunTracerColor = gunIndex.getTracerColor();
            if (gunTracerColor != null) {
                this.rCol = gunTracerColor[0];
                this.gCol = gunTracerColor[1];
                this.bCol = gunTracerColor[2];
            } else {
                TimelessAPI.getClientAmmoIndex(Identifier.parse(ammoId)).ifPresent(ammoIndex -> {
                    float[] ammoTracerColor = ammoIndex.getTracerColor();
                    this.rCol = ammoTracerColor[0];
                    this.gCol = ammoTracerColor[1];
                    this.bCol = ammoTracerColor[2];
                });
            }
        });
        this.alpha = 0.9F;

        this.surfaceOffset = this.random.nextFloat() * 0.005F + 0.005F;
    }

    public static boolean isBulletHoleEnabled(String ammoId, String gunId, String gunDisplayId) {
        try {
            var gunDisplay = TimelessAPI.getGunDisplay(Identifier.tryParse(gunDisplayId), Identifier.tryParse(gunId));
            if (gunDisplay.isPresent() && gunDisplay.get().getBulletHoleEnabled() != null) {
                return gunDisplay.get().getBulletHoleEnabled();
            }
            return TimelessAPI.getClientAmmoIndex(Identifier.tryParse(ammoId))
                    .map(ammoIndex -> ammoIndex.isBulletHoleEnabled())
                    .orElse(true);
        } catch (Exception ignored) {
            return true;
        }
    }

    private int getLifetimeFromConfig(ClientLevel world) {
        int configLife = RenderConfig.BULLET_HOLE_PARTICLE_LIFE.get();
        if (configLife <= 1) {
            return configLife;
        }
        return configLife + world.getRandom().nextInt(configLife / 2);
    }

    private void initSpriteOffsets() {
        TextureAtlasSprite sprite = this.sprite;
        this.uOffset = this.random.nextInt(16);
        this.vOffset = this.random.nextInt(16);
        // 材质应该都是方形
        this.textureDensity = (sprite.getU1() - sprite.getU0()) / 16.0F;
    }

    private static TextureAtlasSprite getSprite(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        Level world = minecraft.level;
        if (world != null) {
            BlockState state = world.getBlockState(pos);
            return minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
        }
        return minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()).sprite();
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT_TERRAIN;
    }

    @Override
    protected float getU0() {
        return this.sprite.getU0() + this.uOffset * this.textureDensity;
    }

    @Override
    protected float getV0() {
        return this.sprite.getV0() + this.vOffset * this.textureDensity;
    }

    @Override
    protected float getU1() {
        return this.getU0() + this.textureDensity;
    }

    @Override
    protected float getV1() {
        return this.getV0() + this.textureDensity;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.validAttachment) {
            this.remove();
            return;
        }
        if (shouldRemove()) {
            this.remove();
            return;
        }
        if (this.subLevelAttachment != null) {
            Vec3 position = this.subLevelAttachment.worldPosition();
            // Keep the particle's culling bounds near the moving ship as well as its rendered quad.
            this.setPos(position.x, position.y, position.z);
        }
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera renderInfo, float partialTicks) {
        if (!this.validAttachment || this.subLevelAttachment != null && this.subLevelAttachment.isRemoved()) {
            return;
        }
        Vec3 view = renderInfo.position();
        SableCompat.BulletHolePose attachmentPose = this.subLevelAttachment == null
                ? null : this.subLevelAttachment.renderPose(this.direction, partialTicks);
        Vec3 position = attachmentPose == null
                ? new Vec3(Mth.lerp(partialTicks, this.xo, this.x), Mth.lerp(partialTicks, this.yo, this.y),
                Mth.lerp(partialTicks, this.zo, this.z)) : attachmentPose.position();
        Quaternionf quaternion = attachmentPose == null ? this.direction.getRotation() : attachmentPose.rotation();
        // Use the same surface normal for the offset and quad, including the Sable sublevel rotation.
        Vector3f offset = new Vector3f(0.0F, this.surfaceOffset, 0.0F).rotate(quaternion);
        float particleX = (float) (position.x - view.x()) + offset.x;
        float particleY = (float) (position.y - view.y()) + offset.y;
        float particleZ = (float) (position.z - view.z()) + offset.z;
        // The vanilla quad lies in the local XY plane; the old renderer drew in the XZ plane (normal = local Y).
        Quaternionf rotation = new Quaternionf(quaternion).rotateX((float) (-Math.PI / 2));

        float u0 = this.getU0();
        float u1 = this.getU1();
        float v0 = this.getV0();
        float v1 = this.getV1();

        // 0 - 30 tick 内，从 15 亮度到 0 亮度
        int light = Math.max(15 - this.age / 2, 0);
        int lightColor = LightCoordsUtil.pack(light, light);

        // 颜色，逐渐渐变到 0 0 0，也就是黑色
        float colorPercent = light / 15.0f;
        float red = this.rCol * colorPercent;
        float green = this.gCol * colorPercent;
        float blue = this.bCol * colorPercent;

        // 透明度，逐渐变成 0，也就是透明
        double threshold = RenderConfig.BULLET_HOLE_PARTICLE_FADE_THRESHOLD.get() * this.lifetime;
        float fade = 1.0f - (float) (Math.max(this.age - threshold, 0) / (this.lifetime - threshold));
        float alphaFade = this.alpha * fade;

        state.add(this.getLayer(), particleX, particleY, particleZ, rotation.x, rotation.y, rotation.z, rotation.w,
                this.getQuadSize(partialTicks), u0, u1, v0, v1,
                net.minecraft.util.ARGB.colorFromFloat(alphaFade, red, green, blue), lightColor);
    }

    private boolean shouldRemove() {
        if (this.subLevelAttachment != null && this.subLevelAttachment.isRemoved()) {
            return true;
        }
        final BlockState blockState = this.level.getBlockState(this.pos);
        if (blockState.isAir()) {
            return true;
        } else {
            // 阻止弹孔在与方块不构成有效附着时继续渲染
            VoxelShape shape = blockState.getCollisionShape(this.level, this.pos);
            if (shape.isEmpty()) {
                return true;
            }
            AABB baseBlockBoundingBox = shape.bounds();
            AABB blockBoundingBox = baseBlockBoundingBox.move(this.pos);
            Vec3 position = this.subLevelAttachment == null ? new Vec3(this.x, this.y, this.z)
                    : this.subLevelAttachment.localPosition();
            boolean intersects = blockBoundingBox.intersects(
                    position.x - 0.1, position.y - 0.1, position.z - 0.1,
                    position.x + 0.1, position.y + 0.1, position.z + 0.1);
            return !intersects;
        }
    }

    @Environment(EnvType.CLIENT)
    public static class Provider implements ParticleProvider<BulletHoleOption> {
        public Provider() {
        }

        @Override
        public BulletHoleParticle createParticle(@NotNull BulletHoleOption option, @NotNull ClientLevel world, double x, double y, double z, double pXSpeed, double pYSpeed, double pZSpeed, net.minecraft.util.RandomSource random) {
            BulletHoleParticle particle = new BulletHoleParticle(world, x, y, z, option.getDirection(), option.getPos(), option.getAmmoId(), option.getGunId(), option.getGunDisplayId(), option.isIncendiary());
            return particle;
        }
    }

}
