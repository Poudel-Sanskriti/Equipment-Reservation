"""Write the PlantUML class diagrams (class-diagram-*.puml) from model.json (written by reverse.py).

Relationships: extends = generalization, implements = realization, a field whose type is another
project class = navigable association named after the field (`*` for lists, maps, arrays and list
models), with one arrow per pair of classes listing every such field, a nested class = containment. Package prefixes are removed before matching type names.
The statecharts (statechart-*.puml) are written by hand and are not generated here.
"""
import json, re

C = json.load(open('model.json'))  # written by reverse.py
NAMES = set(C)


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
        links = {}  # one arrow per pair of classes, listing every field that holds the other class
        for a in c['attrs']:
            t = a[2]
            many = bool(re.search(r'List<|ListModel<|JList<|Map<|\[\]|Set<|Collection<', t))
            simple = re.sub(r'\b[a-z]\w*\.', '', t.replace('$', '.'))  # drop package prefixes
            for cand in dict.fromkeys(re.findall(r'[A-Z]\w*(?:\.[A-Z]\w*)*', simple)):
                if cand in names and cand != n and C[cand]['kind'] != 'enum':
                    roles, was_many = links.get(cand, ([], False))
                    links[cand] = (roles + [a[0].split(':')[0][2:]], was_many or many)
        for cand, (roles, many) in links.items():
            out.append(f'{alias(n)} --> "{"*" if many else "1"}" {alias(cand)} : {", ".join(roles)}')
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
    open(fname + '.puml', 'w').write('\n'.join(out))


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
print('ok')
