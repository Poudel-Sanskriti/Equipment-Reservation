"""Reverse-engineer UML class diagrams from compiled classes (javap -p)."""
import subprocess, re, glob, html, os, json, sys
import sys
ROOT=sys.argv[1] if len(sys.argv) > 1 else 'build/classes/java/main'
PKG='equipmentReservation'
files=sorted(f for f in glob.glob(f'{ROOT}/**/*.class', recursive=True) if '$' not in os.path.basename(f) or os.path.basename(f).split('$')[1][0].isupper())
files=[f for f in files if not re.search(r'\$\d', f)]
def simple(t):
    t=t.replace('/','.').replace('java.lang.','')
    t=re.sub(r'(?:[a-z][a-zA-Z0-9_]*\.)+([A-Z])', r'\1', t)
    return t.replace('$','.')
classes={}
for f in files:
    out=subprocess.run(['javap','-p','-cp',ROOT,f],capture_output=True,text=True).stdout
    lines=[l for l in out.splitlines() if l and not l.startswith('Compiled') and 'Picked up' not in l]
    head=lines[0]
    m=re.match(r'(.*?)\b(class|interface|enum|record)\s+([\w.$]+)(.*)\{',head)
    mods,kind,fq,rest=m.groups()
    tparams=''
    if rest.strip().startswith('<'):
        mt=re.match(r'^(<.*?>)(?=\s|$)', rest.strip()); tparams=simple(mt.group(1)); rest=rest.strip()[len(mt.group(1)):]
    fq=fq.replace('$','.') if False else fq
    name=fq.split('.')[-1].replace('$','.')
    pkg='.'.join(fq.split('.')[:-1]).replace(PKG+'.','').replace(PKG,'(root)')
    if 'abstract' in mods and kind=='class': kind='abstract'
    ext=re.search(r'extends ([\w.$<>, ]+?)(?: implements|$)',rest.strip())
    imp=re.search(r'implements ([\w.$<>, ]+)$',rest.strip())
    exts=[simple(x.strip()) for x in ext.group(1).split(',')] if ext else []
    imps=[simple(x.strip()) for x in imp.group(1).split(',')] if imp else []
    if kind=='interface': imps,exts=exts,[]  # interface extends interface
    if any(e.startswith('Enum<') for e in exts): kind='enum'; exts=[]
    if 'Record' in exts: kind='record'; exts=[]
    attrs=[];ops=[];consts=[]
    generated=set()  # record toString/hashCode/equals made by the compiler (an invokedynamic to the record's own method), not written in the code
    if kind=='record':
        code=subprocess.run(['javap','-c','-p','-cp',ROOT,f],capture_output=True,text=True).stdout
        for part in re.split(r'\n  (?=\S)', code):
            mm=re.search(r'\b(toString|hashCode|equals)\(', part.split('\n')[0])
            if mm and re.search(r'InvokeDynamic #\d+:'+mm.group(1)+r':', part): generated.add(mm.group(1))
    for l in lines[1:]:
        l=l.strip().rstrip(';')
        if l in ('}','static {}') or not l: continue
        vis={'public':'+','protected':'#','private':'-'}.get(l.split()[0],'~')
        static=' static ' in ' '+l+' '
        if '(' in l:
            mm=re.match(r'(?:(?:public|protected|private|static|final|abstract|synchronized|default|native)\s+)*(?:<[^>]+>\s+)?(.*?)\b([\w$]+)\((.*?)\)(?:\s+throws\s+(.*))?$',l)
            if not mm: continue
            ret,mname,params,throws=mm.groups()
            if mname.startswith('lambda$') or mname.startswith('access$') or '$' in mname.split('.')[-1] and not mname.endswith(name.split('.')[-1]): continue
            if kind=='enum' and (mname.split('.')[-1] in ('values','valueOf') or mname.split('.')[-1]==name.split('.')[-1]): continue
            if kind=='record' and mname in ('toString','hashCode','equals') and mname in generated: continue
            ps=[simple(p.strip()) for p in params.split(',')] if params.strip() else []
            ret=simple(ret.strip())
            mn=mname.split('.')[-1].replace('$','.')
            is_ctor = mn==name.split('.')[-1] or mname.endswith(name.split('.')[-1])
            if is_ctor: mn=name.split('.')[-1]; ret=''
            sig=f"{vis} {mn}({', '.join(ps)})"+(f": {ret}" if ret else '')
            if throws: sig+=' throws '+', '.join(simple(x.strip()) for x in throws.split(','))
            ops.append((sig, static, 'abstract' in l.split('(')[0].split(), is_ctor))
        else:
            if kind=='enum' and re.match(r'public static final \S+ [A-Z_]+$',l) and simple(l.split()[-2]).split('.')[-1]==name.split('.')[-1]:
                consts.append(l.split()[-1]); continue
            if '$VALUES' in l or '$' in l.split()[-1]: continue
            fm=re.match(r'(?:(?:public|protected|private|static|final|transient|volatile)\s+)*(.+?)\s+([\w$]+)$',l)
            if not fm: continue
            t,n=fm.groups(); attrs.append((f"{vis} {n}: {simple(t)}", static, t))
    classes[name]=dict(tparams=tparams,kind=kind,pkg=pkg,ext=exts,imp=imps,attrs=attrs,ops=ops,consts=consts)
json.dump(classes,open('model.json','w'),indent=1)
print(len(classes)); print(sorted(set(c['pkg'] for c in classes.values())))
