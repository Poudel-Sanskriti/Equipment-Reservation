import subprocess
INK='#1E2A36'; MUTE='#5B6B7A'; LINE='#6F7E8C'; NAVY='#1F4E79'; GREEN='#2E7D5B'
def st(n,l,fill='#FFFFFF',col=NAVY,pen=1.4):
    return f'{n} [shape=box, style="rounded,filled", fillcolor="{fill}", color="{col}", penwidth={pen}, fontname="Helvetica", fontsize=12, fontcolor="{INK}", label="{l}", margin="0.25,0.1"];'
def note(n,l): return f'{n} [shape=note, style=filled, fillcolor="#FFF8E1", color="#C9B26B", fontname="Helvetica", fontsize=9, fontcolor="{INK}", label="{l}"];'
INIT=f'init [shape=circle, style=filled, fillcolor="{INK}", width=0.18, label=""];'
FIN=f'fin [shape=doublecircle, style=filled, fillcolor="{INK}", width=0.14, label=""];'
def render(name, title, body, extra=''):
    src=f'''digraph G {{ graph [rankdir=LR, bgcolor="white", fontname="Helvetica", nodesep=0.5, ranksep=0.9, pad=0.3, label=<<B>{title}</B>>, labelloc=t, fontsize=16 {extra}];
edge [color="{LINE}", fontname="Helvetica", fontsize=9, fontcolor="{MUTE}", arrowsize=0.8];
{body} }}'''
    open(name+'.dot','w').write(src)
    for fmt in ('svg','pdf','png'):
        a=['dot',f'-T{fmt}',name+'.dot','-o',f'{name}.{fmt}']
        if fmt=='png': a.insert(1,'-Gdpi=170')
        subprocess.run(a,check=True)

render('statechart-reservation','Reservation statechart (ReservationStatus)',f'''{INIT} {FIN}
{st("Active","Active","#E8F1EA",GREEN,2)} {st("CheckedOut","Checked out")} {st("Completed","Completed")} {st("Cancelled","Cancelled")} {st("Expired","Expired")}
init -> Active [label="reserve(id, start, end)\\n[borrower, start ≥ now, end > start, ≤ 7 days,\\nitem operational, not under maintenance or checked out,\\nfewer than 3 active for borrower, no overlap]"];
Active -> Cancelled [label="cancel(id) [owner]"];
Active -> Expired [label="expireOverdue()\\n[now ≥ min(end, start + pickup window)]\\nat startup, every 60 s, and before reserve,\\ncancel, My Reservations and checkout"];
Active -> CheckedOut [label="checkOut(id) [admin, start ≤ now < pickup deadline,\\nitem operational, no open maintenance]"];
CheckedOut -> Completed [label="returnItem(id, condition) [admin]\\n/ Damaged → item non-operational"];
Cancelled -> fin; Expired -> fin; Completed -> fin;
{note("n1","ACTIVE and CHECKED_OUT block the item's\\navailability; final states never do (FR-11)")}
{note("n2","Overdue when now > end:\\nlisted for the admin, stays checked out")}
n1 -> Active [style=dotted, arrowhead=none]; n2 -> CheckedOut [style=dotted, arrowhead=none];
{{rank=same; Cancelled; Expired; CheckedOut}}''')

render('statechart-equipment','Equipment statechart (OperationalStatus, checkout and maintenance)',f'''{INIT}
{st("Op","Operational","#E8F1EA",GREEN,2)} {st("Out","Checked out")} {st("NonOp","Non-operational","#FBE9E7","#B23A3A")} {st("MOp","Maintenance\\n(operational item)")} {st("MNon","Maintenance\\n(non-operational item)")}
init -> Op [label="add equipment [Operational]"];
init -> NonOp [label="add equipment [Non-operational]"];
Op -> Out [label="checkOut [active reservation,\\nwithin pickup window]"];
Out -> Op [label="returnItem [Good or Fair]"];
Out -> NonOp [label="returnItem [Damaged]"];
Op -> NonOp [label="edit status [Non-operational]"];
NonOp -> Op [label="returnToService [Good or Fair]"];
Op -> MOp [label="openMaintenance\\n[reason, affected reservations confirmed]"];
MOp -> Op [label="closeMaintenance"];
NonOp -> MNon [label="openMaintenance\\n[reason, affected reservations confirmed]"];
MOp -> MNon [label="edit status [Non-operational]"];
MNon -> NonOp [label="closeMaintenance"];
{note("n3","Cannot be reserved or checked out:\\nnon-operational, checked out,\\nor under maintenance (FR-09)")}
{note("n4","Status cannot be edited while checked out:\\nrecord the return first (Damaged makes\\nthe item Non-operational, FR-29)")}
{note("n5","Edit cannot set Operational:\\nonly Return to Service can (FR-23).\\nClosing maintenance keeps the status.")}
n3 -> NonOp [style=dotted, arrowhead=none]; n4 -> Out [style=dotted, arrowhead=none]; n5 -> MNon [style=dotted, arrowhead=none];''')

render('statechart-maintenance','MaintenanceRecord statechart',f'''{INIT} {FIN}
{st("Open","Open","#FFF3E0","#9A5B13",2)} {st("Closed","Closed")}
init -> Open [label="openMaintenance(item, reason, confirmed)\\n[admin, reason given, item not checked out\\nand not already under maintenance,\\naffected reservations confirmed]\\n/ record item, reason, start time"];
Open -> Closed [label="closeMaintenance(id) [admin]\\n/ record return-to-service time"];
Closed -> fin;
{note("n6","While open: the item cannot be reserved\\nor checked out (FR-32); its reservations stay\\nand still cancel and expire normally (FR-34)")}
{note("n7","Closing does not cancel reservations\\nand does not change the item's\\noperational status (FR-33)")}
n6 -> Open [style=dotted, arrowhead=none]; n7 -> Closed [style=dotted, arrowhead=none];''')

render('statechart-screens','User interface statechart (windows and pop-up dialogs)',f'''{INIT} {FIN}
{st("Login","Sign In")} {st("Cat","Equipment Catalog\\n(borrower)","#E8EEF5")} {st("Adm","Equipment Catalog\\n(administrator)","#FFF3E0","#9A5B13")}
{st("Res","Reserve Equipment\\n(dialog)")} {st("Mine","My Reservations\\n[Active | History]")} {st("Conf","Cancel Reservation\\n(pop-up)")}
{st("Eq","Equipment Management")} {st("EqForm","Add / Edit Equipment\\n(pop-up form)")} {st("Rts","Return to Service\\n(pop-up, Good or Fair)")}
{st("Circ","Checkout & Return\\n[Checkout | Return | Overdue]")} {st("Dmg","Damaged Return\\n(pop-up)")}
{st("Mnt","Maintenance")} {st("MntConf","Confirm Maintenance\\n(pop-up, affected reservations)")}
{st("Set","Pickup Settings\\n(pop-up)")}
init -> Login [label="app starts\\n/ expire overdue"];
Login -> Login [label="invalid credentials\\n/ show error"];
Login -> Cat [label="signIn [borrower]"];
Login -> Adm [label="signIn [admin]"];
Login -> fin [label="Exit"];
Cat -> Res [label="Reserve Selected… / double-click\\n[operational, available]"];
Res -> Res [label="invalid input or overlap\\n/ show error"];
Res -> Cat [label="confirm ok / show confirmation\\nor Cancel"];
Cat -> Mine [label="My Reservations"];
Mine -> Conf [label="Cancel Selected Reservation\\n[active row selected]"];
Conf -> Mine [label="Yes / cancel(id)\\nor No"];
Mine -> Cat [label="Back to Catalog"];
Adm -> Eq [label="Equipment…"]; Eq -> Adm [label="Close"];
Eq -> EqForm [label="Add, or Edit [row selected]"];
EqForm -> EqForm [label="OK, rejected\\n/ error pop-up"];
EqForm -> Eq [label="OK, saved\\nor Cancel"];
Eq -> Rts [label="Return to Service\\n[non-operational row selected]"];
Rts -> Eq [label="OK / returnToService\\n(error pop-up if rejected)\\nor Cancel"];
Adm -> Circ [label="Checkout & Return…"]; Circ -> Adm [label="Close"];
Circ -> Circ [label="Find, Check Out Selected,\\nRecord Return [Good or Fair], Refresh\\n/ result message or error pop-up"];
Circ -> Dmg [label="Record Return [Damaged]"];
Dmg -> Circ [label="OK / returnItem\\nor Cancel"];
Adm -> Mnt [label="Maintenance…"]; Mnt -> Adm [label="Close"];
Mnt -> MntConf [label="Open Maintenance\\n[item selected, reason given]"];
MntConf -> Mnt [label="OK / openMaintenance\\n(error pop-up if rejected)\\nor Cancel"];
Mnt -> Mnt [label="Close Selected\\n/ closeMaintenance"];
Adm -> Set [label="Settings…"];
Set -> Set [label="OK, not a whole number\\nfrom 1 to 1440 / error pop-up"];
Set -> Adm [label="OK [1–1440] or Cancel"];
Cat -> Login [label="Sign out"]; Mine -> Login [label="Sign out"]; Adm -> Login [label="Sign out"];''', ', ranksep=1.1')
print('ok')
