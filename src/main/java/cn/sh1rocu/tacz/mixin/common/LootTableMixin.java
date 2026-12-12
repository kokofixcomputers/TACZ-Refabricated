package cn.sh1rocu.tacz.mixin.common;

import com.tacz.guns.loot.LootTableInjectorModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(LootTable.class)
public class LootTableMixin {
    @Inject(method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V", at = @At("TAIL"))
    private void tacz$globalModifier(LootContext lootContext, Consumer<ItemStack> output, CallbackInfo ci) {
        LootTableInjectorModifier.doApply(lootContext, (LootTable) (Object) this, output);
    }
}
