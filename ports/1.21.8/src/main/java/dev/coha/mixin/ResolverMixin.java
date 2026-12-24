package dev.coha.mixin;

import dev.coha.OpenModels;
import net.minecraft.client.renderer.item.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class ResolverMixin {
    @Inject(method="appendItemLayers", at=@At("HEAD"), cancellable=true)
    private void resolve(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context,
                         Level level, LivingEntity owner, int seed, CallbackInfo callback) {
        if (OpenModels.render(state,stack,context,owner)) callback.cancel();
    }
}

