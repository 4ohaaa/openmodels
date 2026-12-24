def legacy(name,s):
    if name=='openmodels.mixins.json':
        return s.replace('"GeneratorAccess"', '"GeneratorAccess","ElementsAccess"')
    if name=='GeneratorAccess.java':
        s=s.replace('static List<BlockElement> frames','List<BlockElement> frames')
        return s[:s.index('sprite) {')]+'sprite);\n}\n'
    if name!='Skin.java':
        return s
    s=s.replace('parsed.transforms()', 'parsed.getTransforms()').replace('new DynamicTexture(id::toString,img)','new DynamicTexture(img)')
    s=s.replace('parsed.geometry() instanceof SimpleUnbakedGeometry mesh ? mesh.elements()', 'model.has("elements") ? ((dev.coha.mixin.ElementsAccess)parsed).elements()')
    s=s.replace('GeneratorAccess.frames','((GeneratorAccess)new ItemModelGenerator()).frames')
    for key in ('faces','from','to','rotation','shade','lightEmission'):
        s=s.replace('part.'+key+'()', 'part.'+key)
    s=s.replace('    private final Vector3f[] bounds;', '    private final Map<ResourceLocation,net.minecraft.client.resources.model.BakedModel> baked = new HashMap<>();')
    s=s.replace('        bounds = BlockModelWrapper.computeExtents(groups.values().stream().flatMap(List::stream).toList());','''        groups.forEach((id,quads)->{
            var sides = new EnumMap<net.minecraft.core.Direction,List<BakedQuad>>(net.minecraft.core.Direction.class);
            for (var face:net.minecraft.core.Direction.values()) sides.put(face,List.of());
            baked.put(id,new net.minecraft.client.resources.model.SimpleBakedModel(
                    quads,sides,false,true,light,quads.getFirst().getSprite(),transforms));
        });''')
    s=s[:s.index('            layer.setRenderType')] + '''            layer.setupBlockModel(baked.get(id),RenderType.entityCutoutNoCull(id));
''' + s[s.index('            if (stack.hasFoil()'):]
    return s

