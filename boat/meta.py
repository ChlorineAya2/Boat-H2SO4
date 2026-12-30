import json, pathlib, hashlib, subprocess, concurrent.futures
P=pathlib.Path
versions='1.7.10 1.12.2 1.13.2 1.16.5 1.18.2 1.19.4 1.20.1 1.21.1 1.21.11 26.1 26.2 26.3 26.4'.split()
def file(p,url,sha):
    p=P(p);p.parent.mkdir(parents=True,exist_ok=True)
    def ok():return p.exists() and hashlib.sha1(p.read_bytes()).hexdigest()==sha
    if not ok():
        for suffix in ['', '?download=1']:
            subprocess.run(['curl.exe','-fsSL','--max-time','110','--retry','2',url+suffix,'-o',str(p)])
            if ok():break
    if not ok():raise ValueError(str(p))
    return p
def read(id):
    obj=next(o for o in manifest if o['id']==id)
    v=json.loads(file('meta/'+id+'.json',obj['url'],obj['sha1']).read_bytes())
    idx=v['assetIndex']
    file('meta/asset-'+idx['id']+'.json',idx['url'],idx['sha1'])
    print(id,v['javaVersion'],idx['id'],[l['name'] for l in v['libraries'] if l['name'].startswith(('org.lwjgl:lwjgl:','org.lwjgl.lwjgl:lwjgl:')) and 'native' not in l['name']],v['downloads']['client']['size'],flush=True)
if __name__=='__main__':
    manifest=json.load(open('manifest.json'))['versions']
    with concurrent.futures.ThreadPoolExecutor(7) as ex:list(ex.map(read,versions))
