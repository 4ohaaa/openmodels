package dev.coha.mixin;

import java.util.List;
import net.minecraft.client.renderer.block.model.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockModel.class)
public interface ElementsAccess {
    @Accessor("elements") List<BlockElement> elements();
}
