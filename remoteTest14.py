from pathlib import Path
import sys
s=Path('boat/test.py').read_text().split(' for test in sorted')[0]
exec(s+"""
 cp=tmp+os.pathsep+'json.jar'+os.pathsep+'xz14.jar'
 subprocess.run(['javac','-encoding','UTF-8','-cp',cp,'-d',tmp,src/'RemoteFiles.java','RemoteTest14.java'],check=True)
 subprocess.run(['java','-cp',cp,'org.mcpel.launcher.h2so4.RemoteTest14',*sys.argv[1:]],check=True)
""")
