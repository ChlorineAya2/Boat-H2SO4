import pathlib,zipfile,tarfile,subprocess,io,tempfile,hashlib
P=pathlib.Path
def check(name,digest):
 assert hashlib.sha256(P(name).read_bytes()).hexdigest()==digest
check('pj.apk','cc8479e1600e3a094d2184bbb88b19809ce41a0f8f7882aefd4527c9d032fc56')
check('fcl.apk','92f09b7fdc61c18c58d2133b076a66c86e0bb09d50ad6c14d4a0ae9df36e57b5')
pj=zipfile.ZipFile('pj.apk');fcl=zipfile.ZipFile('fcl.apk')
unpack=next(P('.').glob('jdk8*/bin/unpack200.exe')).resolve()
for jdk,name in [(8,'jre'),(17,'jre-new'),(21,'jre-21'),(25,'jre25')]:
 src,base=(fcl,'assets/app_runtime/java/') if jdk==25 else (pj,'assets/components/')
 data={}
 for arch in ['universal','bin-arm64']:
    with tarfile.open(fileobj=io.BytesIO(src.read(base+name+'/'+arch+'.tar.xz')),mode='r:xz') as tf:
        for info in tf:
            if not info.isfile():continue
            n=info.name.removeprefix('./')
            assert '..' not in n and not n.startswith('/')
            b=tf.extractfile(info).read()
            if n.endswith('.pack'):
                with tempfile.TemporaryDirectory(dir='.') as td:
                    tmp=P(td);(tmp/'in.pack').write_bytes(b)
                    subprocess.run([unpack,tmp/'in.pack',tmp/'out.jar'],check=True)
                    b=(tmp/'out.jar').read_bytes()
                n=n[:-5]
            data['jre/'+n]=b
 lib='jre/lib/'+('aarch64/' if jdk==8 else '')
 data.setdefault(lib+'libawt_xawt.so',pj.read('lib/arm64-v8a/libawt_xawt.so'))
 for n in pj.namelist():
    if n.endswith('.jar') and (n.startswith('assets/components/lwjgl3/') or n.startswith('assets/components/caciocavallo'+('' if jdk==8 else '17')+'/')):
        data[n.split('/')[-1]]=pj.read(n)
 if jdk==25:
    from glfw import bridge
    data['modern/00-bridge.jar']=bridge(pj)
    data['modern/libopenal.so']=fcl.read('lib/arm64-v8a/libopenal.so')
    data['modern/libspirv-cross.so']=fcl.read('lib/arm64-v8a/libspirv-cross-c-shared.so')
    data['sdl/libpojavexec.so']=fcl.read('lib/arm64-v8a/libpojavexec.so')
    for mod in ['shared','tta']:
        data.pop('cacio-'+mod+'-1.18-SNAPSHOT.jar')
        fname='cacio-'+mod+'-1.19.1-SNAPSHOT.jar'
        data[fname]=fcl.read('assets/app_runtime/caciocavallo17/'+fname)
    for n in fcl.namelist():
        if n.startswith('assets/app_runtime/lwjgl/3.4.1/') and n.endswith(('.jar','.so')):data['modern/'+n.split('/')[-1]]=fcl.read(n)
 for n in fcl.namelist():
    if n.startswith('assets/app_runtime/jna/') and n.endswith('libjnidispatch.so'):data['jna/'+n.split('/')[3]+'/libjnidispatch.so']=fcl.read(n)
 with zipfile.ZipFile('boat-java25.zip' if jdk==25 else 'java%d.zip'%jdk,'w',8,compresslevel=2) as out:
    for n,b in data.items():out.writestr(n,b)
 print(jdk,len(data),flush=True)
