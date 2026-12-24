package dev.coha;

import com.google.gson.*;
import com.mojang.blaze3d.platform.NativeImage;
import dev.coha.mixin.GeneratorAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.cuboid.*;
import net.minecraft.client.resources.model.geometry.*;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.joml.Vector3fc;
import java.io.*;
import java.util.*;

final class Skin {
    private static final ModelState IDENTITY = new ModelState(){};
    private final Map<Identifier,List<BakedQuad>> groups = new LinkedHashMap<>();
    private final Map<Identifier,NativeImage> pixels = new HashMap<>();
    private final ItemTransforms transforms;
    private final Vector3fc[] bounds;
    private final boolean light;
    private final Map<String,Sprite> sprites = new HashMap<>();

    private static final class Sprite extends TextureAtlasSprite {
        Sprite(Identifier id, NativeImage image) {
            super(id,new SpriteContents(id,new FrameSize(image.getWidth(),image.getHeight()),image),
                    image.getWidth(),image.getHeight(),0,0,0);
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
            var parent = Identifier.parse(model.get("parent").getAsString());
            try (var reader = manager.openAsReader(parent.withPath("models/"+parent.getPath()+".json"))) {
                var base = JsonParser.parseReader(reader).getAsJsonObject();
                if (base.has("display")) model.add("display",base.get("display"));
            }
        }
        var parsed = CuboidModel.fromStream(new StringReader(model.toString()));
        transforms = parsed.transforms()==null ? ItemTransforms.NO_TRANSFORMS : parsed.transforms();
        light = "side".equals(model.has("gui_light") ? model.get("gui_light").getAsString() : "front");
        for (var entry : textures.entrySet()) {
            String ref = entry.getValue().getAsString();
            if (ref.startsWith("#") || entry.getKey().equals("particle")) continue;
            NativeImage img;
            if (images.has(ref)) img = NativeImage.read(Base64.getDecoder().decode(images.get(ref).getAsString()));
            else {
                if (!Set.of("item/netherite_sword","item/breeze_rod").contains(ref)) throw new IOException(ref);
                try (var input = manager.open(Identifier.withDefaultNamespace("textures/"+ref+".png"))) {
                    img = NativeImage.read(input);
                }
            }
            var id = Identifier.fromNamespaceAndPath("openmodels",key+"/"+pixels.size());
            pixels.put(id,img);
            sprites.put(entry.getKey(),new Sprite(id,img));
        }
        // Generated items need the actual alpha mask to build the thin side faces.
        var interner = new ModelBaker.Interner() {
            public Vector3fc vector(Vector3fc v) { return v; }
            public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo m) { return m; }
        };
        if (parsed.geometry() instanceof UnbakedCuboidGeometry mesh) {
            for (var part : mesh.elements()) {
                part.faces().forEach((direction,face)->{
                    var sprite = sprites.get(face.texture().replace("#",""));
                    if (sprite==null) return;
                    var material = info(sprite,part.shadeDirectionOverride(),part.lightEmission());
                    var uv = face.uvs()==null ? new CuboidFace.UVs(0,0,16,16) : face.uvs();
                    var quad = FaceBakery.bakeQuad(interner,part.from(),part.to(),uv,face.rotation(),
                            material,direction,IDENTITY,part.rotation());
                    groups.computeIfAbsent(sprite.atlasLocation(),k->new ArrayList<>()).add(quad);
                });
            }
        } else {
            var sprite = sprites.get("layer0");
            var builder = new QuadCollection.Builder();
            GeneratorAccess.bake(builder,interner,IDENTITY,info(sprite,null,0));
            groups.put(sprite.atlasLocation(),builder.build().getAll());
        }
        if (groups.isEmpty()) throw new IOException("Empty model "+key);
        bounds = CuboidItemModelWrapper.computeExtents(groups.values().stream().flatMap(List::stream).toList());
    }

    private BakedQuad.MaterialInfo info(Sprite sprite, net.minecraft.core.Direction direction, int light) {
        var type = RenderTypes.entityCutout(sprite.atlasLocation());
        return new BakedQuad.MaterialInfo(sprite,ChunkSectionLayer.CUTOUT,type,type,type,-1,direction,light);
    }

    // Item components are unavailable before joining a world in 26.3.
    void preview(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        var state = new TrackingItemStackRenderState();
        ((dev.coha.mixin.ContextAccess)state).openmodels$context(ItemDisplayContext.GUI);
        draw(state,false,ItemDisplayContext.GUI);
        var gui = ((dev.coha.mixin.GuiAccess)g).openmodels$state();
        gui.addItem(new net.minecraft.client.renderer.state.gui.GuiItemRenderState(
                new org.joml.Matrix3x2f(g.pose()),state,0,0,null));
    }

    void upload() {
        var textures = Minecraft.getInstance().getTextureManager();
        pixels.forEach((id,img)->textures.register(id,new DynamicTexture(id::toString,img)));
    }

    void release() {
        pixels.keySet().forEach(Minecraft.getInstance().getTextureManager()::release);
    }

    void draw(ItemStackRenderState state, boolean foil, ItemDisplayContext context) {
        state.appendModelIdentityElement(this);
        state.appendModelIdentityElement(foil);
        groups.forEach((id,quads)->{
            var layer = state.newLayer();
            layer.setQuads(ItemQuads.split(quads));
            layer.setItemTransform(transforms.getTransform(context));
            layer.setUsesBlockLight(light);
            layer.setParticleMaterial(new Material.Baked(quads.getFirst().materialInfo().sprite(),false));
            layer.setExtents(()->bounds);

            if (foil) layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
        });
    }
}
