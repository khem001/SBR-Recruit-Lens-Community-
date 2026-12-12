#!/usr/bin/env python3
"""Fetch only published provider artwork at build time; no network on device."""
import hashlib, pathlib, subprocess, sys, tempfile, urllib.request, urllib.parse
import xml.etree.ElementTree as ET
out=pathlib.Path(sys.argv[1])/'brands'
out.mkdir(parents=True,exist_ok=True)
base='https://knowledge.workspace.google.com/static/images/icons/product/'
sources={
 'drive':base+'drive.svg',
 'sheets':base+'sheets.svg',
 'forms':base+'forms.svg',
 'qwen':'https://qianwen-res.oss-cn-beijing.aliyuncs.com/logo_qwen.jpg',
 'glm_ocr':'https://raw.githubusercontent.com/zai-org/GLM-OCR/refs/heads/main/resources/logo.svg',
}
records=[]
for name,url in sources.items():
    try:
        request=urllib.request.Request(url,headers={'User-Agent':'SBR-Workspace-AssetBuild/1.1'})
        with urllib.request.urlopen(request,timeout=12) as response:
            if urllib.parse.urlsplit(response.geturl()).scheme!='https': raise ValueError('non-HTTPS redirect')
            data=response.read(1024*1024+1)
        if len(data)>1024*1024: raise ValueError('too large')
        with tempfile.TemporaryDirectory() as tmp:
            src=pathlib.Path(tmp)/('image.svg' if url.endswith('.svg') else 'image.jpg')
            src.write_bytes(data)
            if src.suffix=='.svg':
                # Disallow external references, scripts, and foreign objects.
                if b'<!DOCTYPE' in data.upper() or b'<!ENTITY' in data.upper(): raise ValueError('unsafe XML')
                root=ET.fromstring(data)
                if root.tag.split('}')[-1]!='svg': raise ValueError('not SVG')
                for node in root.iter():
                    if node.tag.split('}')[-1] in ('script','foreignObject','image','style'): raise ValueError('unsupported SVG')
                    for k,v in node.attrib.items():
                        if k.split('}')[-1]=='href' and not v.startswith('#'): raise ValueError('external reference')
                        if 'url(' in v and 'url(#' not in v: raise ValueError('external URL')
                subprocess.run(['rsvg-convert','-w','256','-h','256','-a','-o',str(out/(name+'.png')),str(src)],check=True,timeout=10)
            else:
                if not data.startswith(b'\xff\xd8\xff'): raise ValueError('not JPEG')
                (out/(name+'.jpg')).write_bytes(data)
        records.append(name+'\t'+url+'\t'+hashlib.sha256(data).hexdigest())
    except Exception as exc:
        for ext in ('.png','.jpg'):
            (out/(name+ext)).unlink(missing_ok=True)
        print('Artwork unavailable:',name,type(exc).__name__,file=sys.stderr)
(out/'sources.tsv').write_text('\n'.join(records)+'\n',encoding='utf-8')
