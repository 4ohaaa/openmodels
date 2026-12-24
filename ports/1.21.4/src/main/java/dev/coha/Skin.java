package dev.coha;

import com.google.gson.*;
import com.mojang.blaze3d.platform.NativeImage;
import dev.coha.mixin.GeneratorAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import org.joml.Vector3f;
import java.io.*;
import java.util.*;

final class Skin {
    private static final ModelState IDENTITY = new ModelState(){};
    private final Map<ResourceLocation,List<BakedQuad>> groups = new LinkedHashMap<>();
    private final Map<ResourceLocation,NativeImage> pixels = new HashMap<>();
    private final ItemTransforms transforms;
    private final Map<ResourceLocation,net.minecraft.client.resources.model.BakedModel> baked = new HashMap<>();
    private final boolean light;
    private final Map<String,Sprite> sprites = new HashMap<>();

    private static final class Sprite extends TextureAtlasSprite {
        Sprite(ResourceLocation id, NativeImage image) {
            super(id,new SpriteContents(id,new FrameSize(image.getWidth(),image.getHeight()),image,net.minecraft.server.packs.resources.ResourceMetadata.EMPTY),
                    image.getWidth(),image.getHeight(),0,0);
        }
    }

    private final int category;
    boolean accepts(String target) {
        return switch(category) {
            case 0 -> target.equals("netherite_sword");
            case 1 -> target.equals("mace");
            case 2 -> target.equals("golden_apple");
            default -> true;
        };
    }

    Skin(String key, String json) throws IOException {
        var data = JsonParser.parseString(json).getAsJsonObject();
        category = data.get("category").getAsInt();
        var model = data.getAsJsonObject("model");
        var textures = model.getAsJsonObject("textures");
        var images = data.getAsJsonObject("images");
        var manager = Minecraft.getInstance().getResourceManager();
        if (model.has("parent") && !model.has("display")) {
            var parent = ResourceLocation.parse(model.get("parent").getAsString());
            try (var reader = manager.openAsReader(parent.withPath("models/"+parent.getPath()+".json"))) {
                var base = JsonParser.parseReader(reader).getAsJsonObject();
                if (base.has("display")) model.add("display",base.get("display"));
            }
        }
        var parsed = BlockModel.fromStream(new StringReader(model.toString()));
        transforms = parsed.getTransforms()==null ? ItemTransforms.NO_TRANSFORMS : parsed.getTransforms();
        light = "side".equals(model.has("gui_light") ? model.get("gui_light").getAsString() : "front");
        for (var entry : textures.entrySet()) {
            String ref = entry.getValue().getAsString();
            if (ref.startsWith("#") || entry.getKey().equals("particle")) continue;
            NativeImage img;
            if (images.has(ref)) img = NativeImage.read(Base64.getDecoder().decode(images.get(ref).getAsString()));
            else {
                if (!Set.of("item/netherite_sword","item/breeze_rod").contains(ref)) throw new IOException(ref);
                try (var input = manager.open(ResourceLocation.withDefaultNamespace("textures/"+ref+".png"))) {
                    img = NativeImage.read(input);
                }
            }
            var id = ResourceLocation.fromNamespaceAndPath("openmodels",key+"/"+pixels.size());
            pixels.put(id,img);
            sprites.put(entry.getKey(),new Sprite(id,img));
        }
        // Generated items need the actual alpha mask to build the thin side faces.
        var parts = model.has("elements") ? ((dev.coha.mixin.ElementsAccess)parsed).elements()
                : ((GeneratorAccess)new ItemModelGenerator()).frames(-1,"layer0",sprites.get("layer0").contents());
        for (var part : parts) {
            part.faces.forEach((direction,face)->{
                var sprite = sprites.get(face.texture().replace("#",""));
                if (sprite==null) return;
                var quad = FaceBakery.bakeQuad(part.from,part.to,face,sprite,direction,
                        IDENTITY,part.rotation,part.shade,part.lightEmission);
                groups.computeIfAbsent(sprite.atlasLocation(),k->new ArrayList<>()).add(quad);
            });
        }
        if (groups.isEmpty()) throw new IOException("Empty model "+key);
        groups.forEach((id,quads)->{
            var sides = new EnumMap<net.minecraft.core.Direction,List<BakedQuad>>(net.minecraft.core.Direction.class);
            for (var face:net.minecraft.core.Direction.values()) sides.put(face,List.of());
            baked.put(id,new net.minecraft.client.resources.model.SimpleBakedModel(
                    quads,sides,false,true,light,quads.getFirst().getSprite(),transforms));
        });
    }

    void upload() {
        var textures = Minecraft.getInstance().getTextureManager();
        pixels.forEach((id,img)->textures.register(id,new DynamicTexture(img)));
    }

    void release() {
        pixels.keySet().forEach(Minecraft.getInstance().getTextureManager()::release);
    }

    void draw(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context) {
        groups.forEach((id,quads)->{
            var layer = state.newLayer();
            layer.setupBlockModel(baked.get(id),RenderType.entityCutoutNoCull(id));
            if (stack.hasFoil()) layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
        });
    }
}
