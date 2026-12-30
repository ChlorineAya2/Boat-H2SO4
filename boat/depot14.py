import zipfile,hashlib,json,shutil,pathlib
P=pathlib.Path
d=P('Boat-H2SO4-Runtimes')
d.mkdir(exist_ok=True)
release=d/'dist';release.mkdir(exist_ok=True)
rows={}
with zipfile.ZipFile('Boat_H2SO4.apk') as apk:
 for name in ('java8','java17','java21','java25','graphics'):
  filename=name+'.zip'
  source=P(('boat-' if name=='java25' else '')+filename)
  sha=hashlib.sha256(source.read_bytes()).hexdigest()
  assert apk.read('assets/'+filename+'.hash').decode()==sha
  dest=release/filename
  if not dest.is_file() or hashlib.sha256(dest.read_bytes()).hexdigest()!=sha:shutil.copyfile(source,dest)
  rows[filename]={'sha256':sha,'bytes':source.stat().st_size}
  (d/(name+'.sha256')).write_bytes(apk.read('assets/'+name+'.sha256'))
(d/'release.json').write_text(json.dumps({'tag':'beta-1.14','abi':'arm64-v8a','files':rows},indent=2))
(d/'.gitignore').write_text('/dist/\n*.p12\n')
if P('licenses').is_dir():shutil.copytree('licenses',d/'licenses',dirs_exist_ok=True)
if P('LICENSE').is_file():shutil.copyfile('LICENSE',d/'LICENSE')
shutil.copyfile('boat/POJAV-LICENSE.txt',d/'POJAV-LICENSE.txt')
shutil.copyfile('boat/RUNTIMES.md',d/'README.md')
shutil.copyfile('components.json',d/'components.json')
(d/'verify.py').write_text('''from pathlib import Path
import hashlib,json,zipfile
for name,desc in json.loads(Path("release.json").read_text())["files"].items():
 p=Path("dist",name)
 assert p.stat().st_size==desc["bytes"] and hashlib.sha256(p.read_bytes()).hexdigest()==desc["sha256"]
 rows=dict(s.split("\\t") for s in Path(name[:-4]+".sha256").read_text().splitlines())
 with zipfile.ZipFile(p) as z:
  assert len(z.namelist())==len(rows) and all(hashlib.sha256(z.read(f)).hexdigest()==sha for f,sha in rows.items())
 print("PASS",name,len(rows))
''')
print('Verified',list(rows))
