"""From workspace root: python boat/test.py. Requires JDK and org.json in json.jar."""
import os, subprocess, tempfile, json,re,xml.etree.ElementTree as ET
from pathlib import Path as P
src=P('boat/src/main/java/org/mcpel/launcher/h2so4')
tests=P('boat/src/test/java/org/mcpel/launcher/h2so4')
def translations(folder):
 return {s.attrib['name']:s.text.strip('"') for s in ET.parse('boat/res/'+folder+'/strings.xml').getroot() if s.tag=='string'}
zh=translations('values-zh')
en=translations('values')
refs=set(re.findall(r'Language.get\("([^"]+)"\)', '\n'.join(p.read_text(encoding='utf8') for p in src.glob('*.java'))))
assert refs<=zh.keys() and zh.keys()==en.keys(),refs-zh.keys()
print('PASS bilingual resources',len(en),flush=True)
with tempfile.TemporaryDirectory() as tmp:
 d=P(tmp)
 # Resolve localized text on desktop without the Android framework.
 lang=d/'Language.java'
 lang.write_text('package org.mcpel.launcher.h2so4; final class Language { static String get(String s){switch(s){\n'+
  ''.join('case "' + k + '": return '+json.dumps(v.replace('\\n','\n'),ensure_ascii=False)+';\n' for k,v in zh.items())+
  'default:throw new AssertionError(s);}}}',encoding='utf8')
 names='Sources AppVersion GameLanguage LaunchExtras Players ReportText VerifiedFiles GameStore VersionSpec Resolution HeapPolicy InstanceRuntime AuthFlow Profiles Loaders ModPack ForgeTasks JarImport ActivePack LocalContent PackMetadata MusicAssets'.split()
 subprocess.run(['javac','-encoding','UTF-8','-cp','json.jar','-d',tmp,str(lang)]+[str(src/(n+'.java')) for n in names]+list(map(str,tests.glob('*.java'))),check=True)
 for test in sorted(tests.glob('*.java')):
  if test.stem=='CatalogTests':continue
  subprocess.run(['java','-cp',tmp+os.pathsep+'json.jar','org.mcpel.launcher.h2so4.'+test.stem],check=True)

