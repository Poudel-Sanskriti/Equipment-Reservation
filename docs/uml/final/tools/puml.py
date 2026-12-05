"""Write PlantUML (.puml) versions of the class diagrams and statecharts.

Uses the same model.json (from reverse.py) and the same relationship rules as draw.py,
and reads the statechart states and transitions from the .dot files written by states.py.
Files go to plantuml/. Render on a machine with PlantUML installed:  plantuml -tsvg plantuml/*.puml
"""
import json, os, re

C = json.load(open('model.json'))  # written by reverse.py
NAMES = set(C)
os.makedirs('plantuml', exist_ok=True)


def alias(n):
    return re.sub(r'\W', '_', n)


def header(title, direction='top to bottom direction'):
    return ['@startuml', 'set separator none', 'hide empty members', 'skinparam classAttributeIconSize 0',
            'skinparam shadowing false', 'skinparam defaultFontName Helvetica', direction, f'title {title}', '']


def classifier(n, full=True):
    c = C[n]; kind = c['kind']
    disp = n + c.get('tparams', '')
    stereo = ''
    if kind == 'record': stereo = ' <<record>>'
    elif kind == 'class' and n.endswith('Exception'): stereo = ' <<exception>>'
    keyword = {'interface': 'interface', 'abstract': 'abstract class', 'enum': 'enum'}.get(kind, 'class')
    lines = [f'  {keyword} "{disp}" as {alias(n)}{stereo} {{']
    if full:
        lines += [f'    {k}' for k in c['consts']]
        for a in c['attrs']:
            lines.append('    ' + ('{static} ' if a[1] else '') + a[0])
        if kind != 'enum':
            for o in c['ops']:
                mod = '{static} ' if o[1] else ('{abstract} ' if o[2] else '')
                lines.append('    ' + mod + o[0])
    lines.append('  }')
    return lines


def relations(names):
    """Same rules as draw.py: generalization, realization, associations from field types, nesting."""
    out, ext = [], set()
    for n in sorted(names):
        c = C[n]
        for e in c['ext']:
            b = e.split('<')[0]
            if b in names: out.append(f'{alias(n)} --|> {alias(b)}')
            elif b in ('JFrame', 'JDialog', 'ActionEvent', 'Exception'):
                ext.add(b); out.append(f'{alias(n)} --|> {b}')
        for i in c['imp']:
            b = i.split('<')[0]
            if b in names: out.append(f'{alias(n)} ..|> {alias(b)}')
        seen = set()
        for a in c['attrs']:
            t = a[2]
            many = bool(re.search(r'List<|ListModel<|Map<|\[\]|Set<|Collection<', t))
            simple = re.sub(r'\b[a-z]\w*\.', '', t.replace('$', '.'))  # drop package prefixes
            for cand in re.findall(r'[A-Z]\w*(?:\.[A-Z]\w*)*', simple):
                if cand in names and cand != n and cand not in seen and C[cand]['kind'] != 'enum':
                    seen.add(cand)
                    role = a[0].split(':')[0][2:]
                    out.append(f'{alias(n)} --> "{"*" if many else "1"}" {alias(cand)} : {role}')
        if '.' in n and n.split('.')[0] in names:
            out.append(f'{alias(n.split(".")[0])} +-- {alias(n)}')
    return out, ext


def class_diagram(fname, names, title):
    names = set(names)
    pk = {}
    for n in names: pk.setdefault(C[n]['pkg'], []).append(n)
    out = header(title)
    for p, ns in sorted(pk.items()):
        label = 'equipmentReservation' if p == '(root)' else 'equipmentReservation.' + p
        out.append(f'package "{label}" {{')
        for n in sorted(ns): out += classifier(n)
        out += ['}', '']
    rels, ext = relations(names)
    for e in sorted(ext): out.append(f'class {e} <<Java library>>')
    out += rels + ['', '@enduml', '']
    open('plantuml/' + fname + '.puml', 'w').write('\n'.join(out))


def statechart(name):
    """Convert a statechart .dot (from states.py) into PlantUML state syntax."""
    dot = open(name + '.dot').read()
    title = re.search(r'label=<<B>(.*?)</B>>', dot).group(1)
    states = re.findall(r'(\w+) \[shape=box, [^\]]*?label="((?:[^"\\]|\\.)*)"', dot)
    notes = re.findall(r'(\w+) \[shape=note, [^\]]*?label="((?:[^"\\]|\\.)*)"', dot)
    note_for = dict(re.findall(r'(\w+) -> (\w+) \[style=dotted', dot))
    out = ['@startuml', 'skinparam shadowing false', 'skinparam defaultFontName Helvetica',
           'left to right direction', f'title {title}', '']
    for sid, label in states:
        out.append(f'state "{label}" as {sid}')
    out.append('')
    for src, dst, rest in re.findall(r'(\w+) -> (\w+)( \[label="(?:[^"\\]|\\.)*"\])?', dot):
        if src in note_for: continue
        s = '[*]' if src == 'init' else src
        d = '[*]' if dst == 'fin' else dst
        lab = re.search(r'label="((?:[^"\\]|\\.)*)"', rest)
        out.append(f'{s} --> {d}' + (f' : {lab.group(1)}' if lab else ''))
    for nid, label in notes:
        if nid in note_for:
            out.append(f'note right of {note_for[nid]}\n  ' + label.replace('\\n', '\n  ') + '\nend note')
    out += ['', '@enduml', '']
    open('plantuml/' + name + '.puml', 'w').write('\n'.join(out))


ALL = list(C)
MVC = ['Model', 'ModelListener', 'ModelEvent', 'AbstractModel', 'View', 'JFrameView', 'Controller', 'AbstractController',
       'Main', 'AppNavigator', 'Session', 'ReservationSystem', 'EquipmentService', 'SettingsService',
       'LoginView', 'CatalogView', 'MyReservationsView', 'ReserveDialog',
       'LoginController', 'CatalogController', 'MyReservationsController', 'ReserveController']
MODEL = [n for n in ALL if C[n]['pkg'] in ('model', 'model.admin', 'model.persistence')]
VC = [n for n in ALL if C[n]['pkg'] in ('view', 'controller', '(root)')] + ['Model', 'ModelListener', 'ModelEvent', 'AbstractModel']

class_diagram('class-diagram-full', ALL, 'Equipment Reservation System: complete class diagram (reverse-engineered from the code)')
class_diagram('class-diagram-mvc', MVC, 'MVC architecture: framework interfaces, abstract classes and their implementations')
class_diagram('class-diagram-model', MODEL, 'Model package: domain, services, exceptions and persistence')
class_diagram('class-diagram-view-controller', VC, 'View and controller packages')
for s in ('statechart-reservation', 'statechart-equipment', 'statechart-maintenance', 'statechart-screens'):
    statechart(s)
print('ok')
