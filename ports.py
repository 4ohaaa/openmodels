from pathlib import Path
import shutil
import sys
from legacy import legacy

targets = {
    '26.2': ('0.161.2','20.0.5'),
    '26.1.2': ('0.155.5','18.0.2'),
    '1.21.10': ('0.138.4','16.0.0'),
    '1.21.8': ('0.136.1','15.0.2'),
    '1.21.5': ('0.128.2','14.0.1'),
    '1.21.4': ('0.119.4','13.0.3'),
}

def port(version):
    api,menu=targets[version]
    modern=version.startswith('26.')
    base=Path('v26') if modern else Path('.')
    dest=Path('ports')/version
    dest.mkdir(parents=True,exist_ok=True)
    shutil.copy('settings.gradle',dest)
    old='26.3' if modern else '1.21.11'
    build=(base/'build.gradle').read_text().replace('0.161.0' if modern else '0.141.6',api)
    build=build.replace('21.0.3' if modern else '17.0.1',menu).replace(old,version)
    (dest/'build.gradle').write_text(build)
    for f in (base/'src').rglob('*.*'):
        path=dest/f.relative_to(base)
        path.parent.mkdir(parents=True,exist_ok=True)
        if f.suffix=='.png':
            shutil.copyfile(f,path)
            continue
        s=f.read_text('utf8').replace(old,version)
        if modern:
            if version=='26.1.2': s=s.replace('mc.gui.screen()','mc.screen').replace('.gui.setScreen(','.setScreen(')
            s=s.replace('Type.KEYBOARD','Type.KEYSYM')
            s=s.replace('part.shadeDirectionOverride()','null').replace('type,type,type,-1,direction,light','type,-1,true,light')
            s=s.replace('layer.setQuads(ItemQuads.split(quads));','layer.prepareQuadList().addAll(quads);')
            s=s.replace('com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(telegram','Util.getPlatform().openUri(telegram').replace('tg/d/Xiv"));','tg/d/Xiv");')
        else:
            s=s.replace('Identifier','ResourceLocation').replace('net.minecraft.util.Util','net.minecraft.Util')
            s=s.replace('rendertype.RenderTypes','RenderType').replace('RenderTypes.entity','RenderType.entity')
            s=s.replace('image.getHeight(),0,0,0','image.getHeight(),0,0').replace('bakeQuad(v->v,','bakeQuad(')
            s=s.replace('Vector3fc','Vector3f')
            if int(version.split('.')[-1])<=8:
                s=s.replace('ItemOwner','LivingEntity').replace('KeyMapping.Category.MISC','"key.categories.misc"')
                s=s.replace('mc.services().sessionService()', 'mc.getMinecraftSessionService()').replace('getProfile().id()', 'getProfile().getId()')
                s=s.replace('image.getHeight()),image),','image.getHeight()),image,net.minecraft.server.packs.resources.ResourceMetadata.EMPTY),')
                s=s.replace('import net.minecraft.client.input.KeyEvent;','').replace('import net.minecraft.client.input.MouseButtonEvent;','')
                s=s.replace('keyPressed(KeyEvent event)','keyPressed(int code,int scan,int mods)').replace('keyPressed(event)','keyPressed(code,scan,mods)')
                s=s.replace('event.key()', 'code').replace('getKey(event)','getKey(code,scan)')
                s=s.replace('mouseClicked(MouseButtonEvent e,boolean twice)','mouseClicked(double mx,double my,int button)')
                s=s.replace('hit.inside(e.x(),e.y())','hit.inside(mx,my)').replace('mouseClicked(e,twice)','mouseClicked(mx,my,button)')
                if version in ('1.21.5','1.21.4'):
                    s=s.replace('g.nextStratum();','g.flush();').replace('pushMatrix()','pushPose()').replace('popMatrix()','popPose()')
                    s=s.replace('g.pose().translate(x+15.5f,y+4f).scale(scale,scale);','g.pose().translate(x+15.5f,y+4f,0); g.pose().scale(scale,scale,1);')
                    s='\n'.join(line for line in s.splitlines() if 'appendModelIdentityElement' not in line)+'\n'
        if version=='1.21.4':
            s=legacy(f.name,s)
        if f.name=='fabric.mod.json':
            import json
            variants={'1.21.8':['1.21.6','1.21.7','1.21.8'], '1.21.10':['1.21.9','1.21.10'], '26.1.2':['26.1','26.1.1','26.1.2']}
            meta=json.loads(s)
            meta['depends']['minecraft']=variants.get(version,version)
            s=json.dumps(meta,indent=2)+'\n'
        path.write_text(s,'utf8')

for version in sys.argv[1:]:
    port(version)
