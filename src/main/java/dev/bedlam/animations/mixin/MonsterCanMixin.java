package dev.bedlam.animations.mixin;

import dev.bedlam.animations.BedlamAnimations;
import dev.bedlam.item.MonsterCanItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MonsterCanItem.class, remap = false)
abstract class MonsterCanMixin {
    @Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
    private void bedlamAnimations$duration(ItemStack stack, LivingEntity entity,
                                          CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(BedlamAnimations.USE_TICKS);
    }
}
