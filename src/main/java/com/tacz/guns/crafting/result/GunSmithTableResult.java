package com.tacz.guns.crafting.result;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.tacz.guns.GunMod;
import com.tacz.guns.resource.pojo.data.block.TabConfig;
import com.tacz.guns.resource.pojo.data.recipe.GunResult;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GunSmithTableResult {
    public static final Codec<GunSmithTableResult> CODEC = ExtraCodecs.catchDecoderException(Codec.of(GunSmithTableResult::encode, GunSmithTableResult::decode));
    public static final StreamCodec<RegistryFriendlyByteBuf, GunSmithTableResult> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, GunSmithTableResult::getResult,
            Identifier.STREAM_CODEC, GunSmithTableResult::getGroup,
            GunSmithTableResult::new
    );

    public static <T> DataResult<T> encode(GunSmithTableResult input, DynamicOps<T> ops, T prefix) {
        throw new UnsupportedOperationException();
    }

    public static <T> DataResult<Pair<GunSmithTableResult, T>> decode(DynamicOps<T> ops, T input) {
        return ops.getMap(input).map(map -> {
            String typeName = Codec.STRING.fieldOf("type").decode(ops, map).getOrThrow();
            int count = Codec.INT.optionalFieldOf("count", 1).decode(ops, map).getOrThrow();
            CompoundTag extraTag = CompoundTag.CODEC.optionalFieldOf("nbt", null).decode(ops, map).getOrThrow();
            if (map.get("nbt") != null && map.get("components") != null) {
                throw new IllegalArgumentException("Recipe result cannot specify both nbt and components");
            }
            DataComponentPatch components = DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
                    .decode(ops, map).getOrThrow();
            Identifier tabOverride = Codec.STRING.optionalFieldOf("group").decode(ops, map).getOrThrow()
                    .map(raw -> raw.contains(":") ? raw : GunMod.MOD_ID + ":" + raw)
                    .map(Identifier::tryParse).orElse(null);

            GunSmithTableResult result;
            switch (typeName) {
                case GunSmithTableResult.GUN,
                     GunSmithTableResult.AMMO,
                     GunSmithTableResult.ATTACHMENT -> {
                    Identifier id = Identifier.CODEC.fieldOf("id").decode(ops, map).getOrThrow();
                    RawGunTableResult raw = new RawGunTableResult(typeName, id, count);
                    if (extraTag != null) raw.setNbt(extraTag);
                    raw.setComponents(components);
                    if (typeName.equals(GunSmithTableResult.GUN)) {
                        GunResult.CODEC.parse(ops, input).result().ifPresent(raw::setExtraData);
                    }
                    result = new GunSmithTableResult(raw, tabOverride);
                }
                case GunSmithTableResult.CUSTOM -> {
                    // 26.x: item prototypes have no components while recipes load (registry phase), so the stack is built in init().
                    net.minecraft.world.item.ItemStackTemplate template = net.minecraft.world.item.ItemStackTemplate.CODEC.fieldOf("item").decode(ops, map).getOrThrow();
                    result = new GunSmithTableResult(ItemStack.EMPTY, tabOverride);
                    result.pendingTemplate = template;
                    result.pendingComponents = components;
                    result.pendingExtraTag = extraTag;
                }
                default -> result = new GunSmithTableResult(ItemStack.EMPTY, TabConfig.TAB_EMPTY);
            }
            return Pair.of(result, input);
        });
    }

    public static final String GUN = "gun";
    public static final String AMMO = "ammo";
    public static final String ATTACHMENT = "attachment";
    public static final String CUSTOM = "custom";

    private ItemStack result = ItemStack.EMPTY;
    private Identifier group = null;

    @Nullable
    private RawGunTableResult raw = null;
    @Nullable
    private net.minecraft.world.item.ItemStackTemplate pendingTemplate = null;
    private DataComponentPatch pendingComponents = DataComponentPatch.EMPTY;
    @Nullable
    private CompoundTag pendingExtraTag = null;

    public GunSmithTableResult(ItemStack result, @Nullable Identifier group) {
        this.result = result;
        this.group = group == null ? TabConfig.TAB_EMPTY : group;
    }


    public GunSmithTableResult(@NotNull RawGunTableResult raw) {
        this.raw = raw;
    }

    public GunSmithTableResult(@NotNull RawGunTableResult raw, @Nullable Identifier group) {
        this.raw = raw;
        this.group = group == null ? TabConfig.TAB_EMPTY : group;
    }

    public void init(HolderLookup.Provider provider) {
        if (pendingTemplate != null) {
            ItemStack itemStack = pendingTemplate.create();
            RawGunTableResult.applyComponents(itemStack, pendingComponents);
            if (pendingExtraTag != null) {
                CompoundTag extraTag = pendingExtraTag;
                itemStack.update(DataComponents.CUSTOM_DATA, CustomData.EMPTY, data -> data.update(tag -> {
                    for (String key : extraTag.keySet()) {
                        Tag value = extraTag.get(key);
                        if (value != null) {
                            tag.put(key, value);
                        }
                    }
                }));
            }
            this.result = itemStack;
            this.pendingTemplate = null;
            this.pendingExtraTag = null;
        }
        if (raw != null) {
            GunSmithTableResult result = RawGunTableResult.init(provider, raw);
            this.result = result.getResult();
            if (group == null || group.equals(TabConfig.TAB_EMPTY)) {
                this.group = result.getGroup();
            }
            this.raw = null;
        }
    }

    public ItemStack getResult() {
        return result;
    }

    public Identifier getGroup() {
        return group;
    }
}
