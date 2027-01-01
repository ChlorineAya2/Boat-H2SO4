import zipfile,hashlib,os,pathlib
slim=os.environ.get("BOAT_SLIM")=="1"
graphics={"libgl4es_114.so","libltw.so","libmobileglues.so"}
renderers={}
archives={}
def native(out,name,data):
    base=name.split("/")[-1]
    if base in graphics:
        renderers[base]=data
        if slim:return
    out.writestr(name,data)

with zipfile.ZipFile('pj.apk') as src,zipfile.ZipFile('unsigned.apk','a',8,compresslevel=1) as out:
    for name in src.namelist():
        if name.startswith('lib/arm64-v8a/') and name.endswith('.so') and not any(x in name for x in ['OSMesa','vulkan_freedreno','VkLayer','unpack200']):
            native(out,name,src.read(name))
    for picture in ('grove.png','grove-night.png'):
        out.write('boat/art/'+picture,'assets/'+picture,compress_type=0)
    out.write('dex/classes.dex','classes.dex')
    out.write('session-entry.jar','assets/session-entry.jar')
    import io,json
    bridge=io.BytesIO()
    with zipfile.ZipFile(bridge,"w") as early:
        path="org/mcpel/launcher/h2so4/boot/GlfwInit.class"
        early.write("boatglfw/"+path,path)
        early.writestr("fabric.mod.json",json.dumps(dict(schemaVersion=1,id="boat_glfw_init",version="1.0.0",
            name="Boat GLFW Bootstrap",environment="client",entrypoints={"preLaunch":["org.mcpel.launcher.h2so4.boot.GlfwInit::initialize"]})))
    out.writestr("assets/boat-glfw-init.jar",bridge.getvalue())
    import os,re
    client=os.environ.get('BOAT_CLIENT_ID','').strip()
    if client:
        if not re.fullmatch('[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}',client):raise ValueError('Invalid BOAT_CLIENT_ID')
        out.writestr('assets/client-id.txt',client)
    import pathlib
    with zipfile.ZipFile('fcl.apk') as fcl:
        for so in ['libmobileglues.so','libc++_shared.so','libspirv-cross-c-shared.so','libSDL3.so','libfcl.so','libandroidnsbypass.so']:
            name='lib/arm64-v8a/'+so
            native(out,name,fcl.read(name))
    for jdk in (8,17,21,25):
        n='java%d.zip'%jdk
        srczip='boat-java25.zip' if jdk==25 else n
        if slim and pathlib.Path('runtime-archives',n).is_file():
            srczip=pathlib.Path('runtime-archives',n)
        with zipfile.ZipFile(srczip) as java:
            paths=java.namelist()
            if len(set(paths))!=len(paths):raise ValueError('Duplicate Java entry')
            rows=''.join(path+'\t'+hashlib.sha256(java.read(path)).hexdigest()+'\n' for path in paths)
            out.writestr('assets/java%d.sha256'%jdk,rows)
        archives[n]=srczip
        if not slim:out.write(srczip,'assets/'+n,compress_type=0)
    assert set(renderers)==graphics
    with zipfile.ZipFile('graphics.zip','w',8,compresslevel=5) as g:
        for name,data in sorted(renderers.items()):
            g.writestr(zipfile.ZipInfo(name,(2026,1,1,0,0,0)),data,compress_type=8)
    archives['graphics.zip']='graphics.zip'
    if slim:
        import json
        published=json.loads(pathlib.Path('boat/runtime-release.json').read_bytes())['files']
        for name,src in archives.items():
            if hashlib.sha256(pathlib.Path(src).read_bytes()).hexdigest()!=published[name]['sha256']:
                raise ValueError('Runtime does not match release: '+name+'; run boat/setup.ps1 with BOAT_SLIM=1')
    out.writestr('assets/graphics.sha256',''.join(n+'\t'+hashlib.sha256(b).hexdigest()+'\n' for n,b in sorted(renderers.items())))
    for name,srczip in archives.items():
        out.writestr('assets/'+name+'.hash',hashlib.sha256(pathlib.Path(srczip).read_bytes()).hexdigest())
    import recipes
    recipes.make(out,archives,slim)
    if slim:out.writestr('assets/slim','1')
    for p in pathlib.Path('boat/extra').glob('*.json'):out.write(p,'assets/extra/'+p.name)
    for p in pathlib.Path('lists').glob('*.tsv'):out.write(p,'assets/'+p.name)
