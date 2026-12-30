"""Generate a pinned, redistributable upstream index without embedding vendor binaries."""
from pathlib import Path
from zipfile import ZipFile
from hashlib import sha256
import json
def make(out,archives,slim):
    index=dict(schema=1,abi='arm64-v8a',upstream={},packages={})
    lookup={}
    for alias,filename,url,digest in [
        ('pojav','pj.apk','https://github.com/PojavLauncherTeam/PojavLauncher/releases/download/gladiolus/PojavLauncher.apk','cc8479e1600e3a094d2184bbb88b19809ce41a0f8f7882aefd4527c9d032fc56'),
        ('fcl','fcl.apk','https://github.com/FCL-Team/FoldCraftLauncher/releases/download/1.3.5.5/FCL-release-1.3.5.5-arm64-v8a.apk','92f09b7fdc61c18c58d2133b076a66c86e0bb09d50ad6c14d4a0ae9df36e57b5')]:
        assert sha256(Path(filename).read_bytes()).hexdigest()==digest
        index['upstream'][alias]=dict(url=url,sha256=digest)
        with ZipFile(filename) as src:
            for n in src.namelist():
                if n.endswith(('.jar','.so')) and ('arm64-v8a/' in n or n.startswith('assets/')):
                    lookup.setdefault(sha256(src.read(n)).hexdigest(),[alias,n])
    for archive,src in archives.items():
        name=archive[:-4]
        item=index['packages'][name]=dict(files={},tar=[])
        with ZipFile(src) as z:
            if name=='java8':
                item['bundled']=True
                continue
            if name!='graphics':
                alias,base={'java17':('pojav','assets/components/jre-new/'),'java21':('pojav','assets/components/jre-21/'),'java25':('fcl','assets/app_runtime/java/jre25/')}[name]
                item['tar']=[[alias,base+p+'.tar.xz'] for p in ['universal','bin-arm64']]
            for n in z.namelist():
                if n.startswith('jre/') and not (name in ('java17','java21') and n.endswith('/libawt_xawt.so')): continue
                if n.startswith('jna/') or n=='modern/00-bridge.jar' or (name=='java25' and n=='lwjgl-glfw-classes.jar'):
                    item['files'][n]=['app','seeds/'+name+'/'+n]
                    if slim:out.writestr('assets/seeds/'+name+'/'+n,z.read(n))
                else:item['files'][n]=lookup[sha256(z.read(n)).hexdigest()]
    raw=(json.dumps(index,indent=2,sort_keys=True)+'\n').encode()
    Path('components.json').write_bytes(raw)
    out.writestr('assets/components.hash',sha256(raw).hexdigest())
