from pathlib import Path
import json, zipfile, shutil, hashlib

out=Path('release')
out.mkdir(exist_ok=True)
versions=[]
hashes=[]
for target,path in [
    ('1.21.4','ports/1.21.4'),
    ('1.21.5','ports/1.21.5'),
    ('1.21.6-1.21.8','ports/1.21.8'),
    ('1.21.9-1.21.10','ports/1.21.10'),
    ('1.21.11','.'),
    ('26.1-26.1.2','ports/26.1.2'),
    ('26.2','ports/26.2'),
    ('26.3','v26')
]:
    src,=list((Path(path)/'build/libs').glob('OpenModels-0.2.5+*.jar'))
    with zipfile.ZipFile(src) as z:
        assert z.testzip() is None
        meta=json.loads(z.read('fabric.mod.json'))
        assert meta['version']=='0.2.5' and meta['id']=='openmodels' and meta['authors']==['4oha']
        assert 'dev/coha/mixin/ResolverMixin.class' in z.namelist()
        assert b'om.tested' not in z.read('dev/coha/OpenModels.class')
        assert [n for n in z.namelist() if n.endswith('.png')]==[meta['icon']]
        assert z.read(meta['icon'])==Path('src/main/resources/assets/openmodels/icon.png').read_bytes()
        v=meta['depends']['minecraft']
        versions+=v if isinstance(v,list) else [v]
    jar=out/('OpenModels-'+target+'.jar')
    shutil.copyfile(src,jar)
    hashes.append(hashlib.sha256(jar.read_bytes()).hexdigest()+'  '+jar.name)
assert versions==['1.21.'+str(i) for i in range(4,12)]+['26.1','26.1.1','26.1.2','26.2','26.3']
print('Minecraft',versions)
(out/'SHA256SUMS').write_text('\n'.join(hashes)+'\n')
