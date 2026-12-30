import zipfile,io
def bridge(pj):
    data=io.BytesIO()
    with zipfile.ZipFile(data,'w',8) as out:
        out.write('bootclasses/org/mcpel/launcher/h2so4/boot/Start.class','org/mcpel/launcher/h2so4/boot/Start.class')
    return data.getvalue()
if __name__=='__main__':
    open('00-bridge.jar','wb').write(bridge(zipfile.ZipFile('pj.apk')))
