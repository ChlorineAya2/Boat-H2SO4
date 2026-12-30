from meta import *
import sys,tarfile
allfiles={}
P('lists').mkdir(exist_ok=True)
for id in versions:
 v=json.loads(P('meta/'+id+'.json').read_bytes())
 items={}
 def add(path,a):
    items[path]=a['sha1'],a['url']
 for l in v['libraries']:
    if l['name'].startswith(('org.lwjgl','net.java.jinput:jinput-platform','net.java.jutils:jutils')) or ':linux-' in l['name'] or ':natives-' in l['name']:continue
    if 'rules' in l:
        allow=False
        for rule in l['rules']:
            if rule.get('os',{}).get('name','linux')=='linux':allow=rule['action']=='allow'
        if not allow:continue
    a=l['downloads'].get('artifact')
    if a:add('libraries/'+a['path'],a)
 add('versions/'+id+'/'+id+'.jar',v['downloads']['client'])
 idx=v['assetIndex']
 add('assets/indexes/'+idx['id']+'.json',idx)
 log=v['logging']['client']['file']
 add('assets/log_configs/'+log['id'],log)
 for k,o in json.loads(P('meta/asset-'+idx['id']+'.json').read_bytes())['objects'].items():
    if (k.startswith(('minecraft/textures/','minecraft/font/','icons/','minecraft/icons/','minecraft/sounds/random/','minecraft/sounds/ui/','minecraft/sounds/step/','minecraft/sounds/dig/'))
        or k in ('minecraft/sounds.json','pack.mcmeta')
        or '/lang/zh_' in k.lower()):
        h=o['hash'];loc=h[:2]+'/'+h
        add('assets/objects/'+loc,dict(sha1=h,url='https://resources.download.minecraft.net/'+loc))
 for path,info in items.items():
    if path in allfiles:assert allfiles[path]==info,path
    allfiles[path]=info
 P('lists/'+id+'.tsv').write_text('\n'.join(['\t'.join((k,*a)) for k,a in items.items()])+'\n',encoding='ascii',newline='\n')
 print(id,len(items))
if '--fetch' in sys.argv:
 def get(path):
    h,url=allfiles[path]
    try:file(P('MC Test')/path,url,h)
    except Exception:print('FAIL',path,flush=True)
 with concurrent.futures.ThreadPoolExecutor(12) as ex:list(ex.map(get,allfiles))
 with tarfile.open('preload.tar','w',format=tarfile.GNU_FORMAT) as t:
    for path,(h,url) in allfiles.items():
        f=P('MC Test')/path
        if f.exists() and hashlib.sha1(f.read_bytes()).hexdigest()==h:t.add(f,arcname=path)
        else:print('Missing',path)
 print(len(allfiles))
