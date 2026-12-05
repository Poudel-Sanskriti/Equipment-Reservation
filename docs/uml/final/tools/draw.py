import json, html, re, subprocess, sys
C=json.load(open('model.json'))  # written by reverse.py
INK='#1E2A36'; MUTE='#5B6B7A'; LINE='#6F7E8C'
PKCOL={'model':'#1F4E79','model.admin':'#1F4E79','model.persistence':'#2E7D5B','view':'#7A3E9D','controller':'#9A5B13','util':'#5B6B7A','(root)':'#333333'}
HEAD={'interface':'#E7EEF7','abstract':'#E7EEF7','enum':'#F2EFE8','record':'#EEF6F0','class':'#F4F6F8'}
def esc(s): return html.escape(s)
def node(name, full=True):
    c=C[name]; kind=c['kind']
    st={'interface':'«interface»','abstract':'«abstract»','enum':'«enumeration»','record':'«record»'}.get(kind,'')
    if kind=='class' and name.endswith('Exception'): st='«exception»'
    disp=name+c.get('tparams','')
    nm=f'<I>{esc(disp)}</I>' if kind in('interface','abstract') else f'<B>{esc(disp)}</B>'
    F=lambda t,sz=9: f'<FONT FACE="Helvetica" POINT-SIZE="{sz}" COLOR="{INK}">{t}</FONT>'
    rows=[f'<TD BGCOLOR="{HEAD[kind] if kind in HEAD else "#F4F6F8"}" CELLPADDING="4">'+F((f'<FONT POINT-SIZE="8" COLOR="{MUTE}">{st}</FONT><BR/>' if st else '')+nm,10)+'</TD>']
    if full:
        body=[]
        if c['consts']: body.append('<BR ALIGN="LEFT"/>'.join(esc(k) for k in c['consts'])+'<BR ALIGN="LEFT"/>')
        if c['attrs']:
            body.append(''.join((f'<U>{esc(a[0])}</U>' if a[1] else esc(a[0]))+'<BR ALIGN="LEFT"/>' for a in c['attrs']))
        ops=''.join(((f'<U>{esc(o[0])}</U>' if o[1] else (f'<I>{esc(o[0])}</I>' if o[2] else esc(o[0]))))+'<BR ALIGN="LEFT"/>' for o in c['ops'])
        if c['consts'] or c['attrs']: rows.append('<TD ALIGN="LEFT" BALIGN="LEFT" CELLPADDING="3">'+F(''.join(body),8)+'</TD>')
        if c['ops'] and kind!='enum': rows.append('<TD ALIGN="LEFT" BALIGN="LEFT" CELLPADDING="3">'+F(ops,8)+'</TD>')
    rows=[(r.replace('<TD','<TD SIDES="B"',1) if i<len(rows)-1 else r) for i,r in enumerate(rows)]
    return f'<<TABLE BORDER="1" CELLBORDER="1" CELLSPACING="0" COLOR="{LINE}" BGCOLOR="white">'+''.join(f'<TR>{r}</TR>' for r in rows)+'</TABLE>>'
def nid(n): return 'n_'+re.sub(r'\W','_',n)
def edges(names, external=True):
    out=[];ext=set()
    names=set(names)
    for n in names:
        c=C[n]
        for e in c['ext']:
            b=e.split('<')[0]
            if b in names: out.append(f'{nid(n)} -> {nid(b)} [arrowhead=empty, color="{INK}"];')
            elif external and b in ('JFrame','JDialog','ActionEvent','Exception'): ext.add(b); out.append(f'{nid(n)} -> ext_{b} [arrowhead=empty, color="{INK}"];')
        for i in c['imp']:
            b=i.split('<')[0]
            if b in names: out.append(f'{nid(n)} -> {nid(b)} [arrowhead=empty, style=dashed, color="{INK}"];')
        seen=set()
        for a in c['attrs']:
            t=a[2]; t2=re.sub(r'.*\.','',t.replace('$','.')); 
            many=bool(re.search(r'List<|ListModel<|Map<|\[\]|Set<|Collection<',t))
            simple=re.sub(r'\b[a-z]\w*\.','',t.replace('$','.'))  # drop package prefixes (equipmentReservation.model.)
            inner=re.findall(r'[A-Z]\w*(?:\.[A-Z]\w*)*',simple)
            for cand in inner:
                if cand in names and cand!=n and cand not in seen and C[cand]['kind']!='enum':
                    seen.add(cand); role=a[0].split(':')[0][2:]
                    out.append(f'{nid(n)} -> {nid(cand)} [arrowhead=vee, taillabel="", headlabel="{"*" if many else "1"}", label=" {role}", fontsize=8, fontcolor="{MUTE}", color="{LINE}"];')
        if '.' in n and n.split('.')[0] in names:
            out.append(f'{nid(n)} -> {nid(n.split(".")[0])} [arrowhead=odot, style=dotted, color="{LINE}", label=" nested", fontsize=8, fontcolor="{MUTE}"];')
    return out, ext
def render(fname, names, full=True, title='', extra=''):
    pk={}
    for n in names: pk.setdefault(C[n]['pkg'],[]).append(n)
    body=''
    for p,ns in sorted(pk.items()):
        col=PKCOL.get(p,'#333')
        label='equipmentReservation' if p=='(root)' else 'equipmentReservation.'+p
        body+=f'subgraph "cluster_{p}" {{ label=<<B>{label}</B>>; fontname="Helvetica"; fontsize=14; fontcolor="{col}"; style="rounded"; color="{col}"; penwidth=1.6; margin=14;\n'
        for n in sorted(ns): body+=f'{nid(n)} [label={node(n, full)}];\n'
        body+='}\n'
    es,ext=edges(names)
    for e in ext: body+=f'ext_{e} [shape=box, style="rounded,dashed", color="{LINE}", fontname="Helvetica", fontsize=10, fontcolor="{MUTE}", label="{e}\\n(Java library)"];\n'
    body+='\n'.join(es)
    src=f'digraph G {{ graph [rankdir=BT, bgcolor="white", fontname="Helvetica", nodesep=0.3, ranksep=0.6, pad=0.3, label=<<B>{title}</B>>, labelloc=t, fontsize=18 {extra}]; node [shape=plaintext]; edge [arrowsize=0.8];\n{body}\n}}'
    open(fname+'.dot','w').write(src)
    for fmt in ('svg','pdf','png'):
        args=['dot',f'-T{fmt}',fname+'.dot','-o',f'{fname}.{fmt}']
        if fmt=='png': args.insert(1,'-Gdpi=110')
        subprocess.run(args,check=True)
ALL=list(C)
mvc=['Model','ModelListener','ModelEvent','AbstractModel','View','JFrameView','Controller','AbstractController','Main','AppNavigator',
     'Session','ReservationSystem','EquipmentService','SettingsService',
     'LoginView','CatalogView','MyReservationsView','ReserveDialog','LoginController','CatalogController','MyReservationsController','ReserveController']
model=[n for n in ALL if C[n]['pkg'] in ('model','model.admin','model.persistence')]
vc=[n for n in ALL if C[n]['pkg'] in ('view','controller','(root)')]+['Model','ModelListener','ModelEvent','AbstractModel']
render('class-diagram-full', ALL, True, 'Equipment Reservation System: complete class diagram (reverse-engineered from the code)')
render('class-diagram-mvc', mvc, True, 'MVC architecture: framework interfaces, abstract classes and their implementations')
render('class-diagram-model', model, True, 'Model package: domain, services, exceptions and persistence')
render('class-diagram-view-controller', list(dict.fromkeys(vc)), True, 'View and controller packages')
print('ok')
