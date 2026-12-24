package dev.coha.mixin;

import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.SpriteContents;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemModelGenerator.class)
public interface GeneratorAccess {
    @Invoker("processFrames")
    static List<BlockElement> frames(int layer, String name, SpriteContents sprite) {
        throw new AssertionError();
    }
}

