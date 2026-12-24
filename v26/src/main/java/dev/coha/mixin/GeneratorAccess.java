package dev.coha.mixin;

import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import net.minecraft.client.resources.model.geometry.*;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemModelGenerator.class)
public interface GeneratorAccess {
    @Invoker("bakeExtrudedSprite")
    static void bake(QuadCollection.Builder builder, ModelBaker.Interner interner,
                     ModelState state, BakedQuad.MaterialInfo material) {
        throw new AssertionError();
    }
}
