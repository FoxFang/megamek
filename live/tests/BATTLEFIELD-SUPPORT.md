# Battlefield Support implementation

The headless runtime is MegaMek 0.51.02.1. TTC uses `live/LiveGateway.java`
for Solo Practice and hosted play. The adjacent MegaMek source checkout is
used to inspect the native runtime. The managed game records Asset damage
and pending structural changes in the native victory context for recovery.
The catalog filters purchases by the supported movement modes, attacks and
specials. The gateway checks both force cost and team limits.

| Rule reference | Implementation and checks | Status |
| --- | --- | --- |
| pp. 140–141, 157 | Native catalog, linked conventional models, and a Solo Practice support purchase plan. Server quotes Regular and Veteran profiles in force context, calculates integrated BV or separate BSP, and permits duplicate copies. | Native quote and linked Maxim sprite verified. Solo Practice activation is verified for supported tracked Assets. Hosted force budgets use the same server quote. |
| pp. 146–147 | Managed game damage adapter routes registered assets to a whole-unit turn ledger. End Phase uses native 2D6 and destruction handling. `BattlefieldSupportDamageTest` exercises B02–B04 and direct native damage dispatch. | Purchased Assets register through the same adapter. Fire and armor resistance are applied before recording qualifying damage. The turn ledger now checkpoints damage, attribution, and resolved status. |
| pp. 141–146 | The isolated mixed-force scenario deploys a synthetic tracked Asset with a BattleMech and uses native movement submission. It exposes a single MP allowance and a declared reverse budget. A scoped turn-mask adapter lets the registered Asset take its already-counted native turn. | Flat-board deployment, committed movement, and direct fire against a conventional BattleMech verified. The fixture covers a five-MP allowance, a three-MP reverse preview, two separately rolled damage groups, and duplicate receipt handling. A ground fixture checks light woods cost and heavy woods rejection for the tracked Asset. Road and elevation policies have narrower test coverage. Hosted fixtures cover indirect fire, Arrow, and on-board artillery. |
| pp. 148–151 | ECM uses team allowances. Probe contacts and TAG designations use player-specific visibility. | The urban suite checks a blocked Popup door. Hosted tests exercise TAG, alternate attacks, and AMS. |
| pp. 124, 153, 156, 190–191 | Board-qualified smoke footprints, costs, activation and decay, and per-hex obscuration and target cover policies. `BattlefieldSupportSmokeDeploymentTest` covers the controlled policy cases. | Live smoke launches use native smoke terrain. Overlapping fire sources and native LOS behavior still need broader verification. |
| pp. 141, 150, 213, 223–225 | Shared distance rule takes a mission's full opposing zone or an explicit turn-one entry edge. South-edge selection uses the assembled board's printed coordinate transform. | D1–D4 and D6–D7 policy tests passed. The mission placement and entry workflow still needs to supply the effective zone and playable footprint. |
| pp. 152–157 | Strike declaration reservations check native FIRING or DEPLOY_MINEFIELDS phase, ownership, duplicate purchases, defense timing, and the three-launch limit. | B09 declaration policy passed. The isolated Thumper fixture verifies an independent declaration, a predesignated next-round impact, and replay safety. Hosted attack declarations and interception are covered by the two-seat smoke test. Save/rejoin and spectator verification remain pending. |
| Urban pp. 131, 143–145 | Separate ground and roof levels, Garage surcharge, ordinary infantry entry, and interior Destroy Check protection. | U01–U03 and U11 policy cases passed. Native packet tests cover forced entry, roof crossings, jumping, overloads and falls. The hosted fixture exercises VTOL altitude. |
| Urban pp. 142, 145 and Long Tom footprint ruling | The primary and directly aft trailer share a board-qualified footprint. Endpoint validation checks both cells with one level and caller-supplied stacking. | U21–U23 geometry passed. The hosted on-board fixture checks Long Tom placement and the trailer footprint. |
| Urban pp. 181, 190–191 | Scatter resolves arc and direction before testing the impact center. An off-board smoke strike is spent without an effect, including on replay. | U16–U19 policy cases passed. Hosted tests cover declaration and next-round impact. |
| Work order B01, B05–B16 | Requires disabled-mode regression, native fixtures, replay and save/rejoin tests, and opponent/spectator wire checks. | Hosted tests below cover selected two-seat cases. Full spectator and reconnect coverage is outstanding. |

On Windows, from the repository root with `MEGAMEK_RUNTIME` set to the local runtime path:

```powershell
$build = Join-Path ([IO.Path]::GetTempPath()) "ttc-bfs-workorder-build"
javac --release 21 -proc:none -Xlint:removal -Werror -cp "$env:MEGAMEK_RUNTIME/lib/*" -d $build live/LiveGateway.java live/tests/BattlefieldSupportDamageTest.java live/tests/BattlefieldSupportSmokeDeploymentTest.java live/tests/BattlefieldSupportGroundRulesTest.java live/tests/BattlefieldSupportUrbanRulesTest.java
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Push-Location $env:MEGAMEK_RUNTIME
try {
    java '-Djava.awt.headless=true' -cp "$build;$env:MEGAMEK_RUNTIME/lib/*" BattlefieldSupportDamageTest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    java '-Djava.awt.headless=true' -cp "$build;$env:MEGAMEK_RUNTIME/lib/*" BattlefieldSupportSmokeDeploymentTest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    java '-Djava.awt.headless=true' -cp "$build;$env:MEGAMEK_RUNTIME/lib/*" BattlefieldSupportGroundRulesTest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    java '-Djava.awt.headless=true' -cp "$build;$env:MEGAMEK_RUNTIME/lib/*" BattlefieldSupportUrbanRulesTest
} finally {
    Pop-Location
}
```

Run the mixed-force deployment and movement smoke test with `MEGAMEK_RUNTIME` set and Java available on the path.

```powershell
python live/tests/bfs_movement_smoke.py
$env:TTC_BFS_TEST_SCENARIO = "bfs-ground"
python live/tests/bfs_movement_smoke.py
```

The test launches an isolated local game on an available port. It uses the `bfs-movement` fixture with a synthetic tracked profile and no purchases or unsupported Specials. Grouped fire is limited to direct shots at opposing BattleMechs in the fixture. It uses the native LOS and hit location routines. The isolated fixture uses open terrain. Run the hosted tests for purchased cards and the urban suite for building interactions.

### Smoke overlap

An artillery hit on a timed light column starts a fresh heavy cycle. This is the provisional interpretation from the addendum. Hitting existing heavy smoke does not change its expiry. The scheduler owns artillery columns only. A burning hex must keep contributing fire smoke independently once the policies are connected to native LOS and terrain. Local smoke does not change the match's global visibility condition.

### Catalog import batch 01

The live Compose service mounts `live/battlefield-support/mekfiles` alongside the native MegaMek unit catalog. Batch 01 added Light Emplacement, MG Nest Emplacement, Inner Sphere Battle Armor, and Jump Conv. Infantry. Heavy Emplacement and Elemental Battle Armor matched existing native cards and keep their original records. The Elemental retains its native Total Warfare link. The four new entries have stable IDs. The Inner Sphere Battle Armor card reuses the stock IS Standard Battle Armor [MG] (Sqd4) sprite. Jump Conv. Infantry reuses the stock Jump Platoon (Rifle) sprite. These references select artwork and do not change the transcribed card stats.

The transcription's no-code emplacement movement maps to `NONE`, and `J` on the infantry cards maps to `INF_JUMP`. For this batch's three emplacement cards, the manifest confirms that an unmultiplied damage value represents one group. The printed Immobile asterisk maps to the native Immobile Special with numeric TMM zero. No other missing card fields were inferred. The ZIP and photographs are outside the repository.

### Catalog import batches 01–10

The cumulative archive provided 96 checked transcriptions. Ten matched existing cards after comparing their native gameplay fields. The other 86 are loaded from the same Compose data mount as Batch 01. Existing cards keep their IDs, model links and sprites.

The import retains full titles and variants, printed skills, and separate Regular/Veteran prices. Lettered movement and numeric damage are converted to the native schema. A bare damage number becomes one group. No-attack cards use no numeric range and zero hit groups. The two Long Toms retain their named artillery range through the native Artillery Special and have no Veteran upgrade. Printed dashes are treated as absent values in native fields that have no dash representation. No unconfirmed Total Warfare links were assigned.

MFB remains campaign metadata. TTC handles Popup visibility, stowing and emergence.
Asset probes use four hexes. Native active probes use their MegaMek range.
If a unit blocks a detected Popup, it stays stowed in its reserved hex.

### Urban rules

Both Mobile Long Tom variants use a two-hex footprint with the caisson immediately aft of final facing. Secondary cells participate in stationary occupancy. They do not generate combat hits. Copperhead's inherited miss is a single five-damage area effect in the designated hex, with no scatter. The success profile remains specific to the artillery type. Civilian rooftop battle armor takes 10 per fallen level without a second interior hit. A vehicle inside a civilian garage uses the Light threshold, as does an occupant beneath a civilian bridge. Beneath the span only one level applies. A protection bonus caps the increased target at 11 without reducing a base target already above 11.

### Isolated Thumper match

Run the same smoke command with `TTC_BFS_TEST_SCENARIO=bfs-artillery`. The fixture gives the local player one Thumper, with hex 0502 predesignated. The Strike HUD selects a hex during Ranged Attack and submits independently of the unit-fire declaration. Resolution uses the actual impact hex, a three-group center and one-group adjacent profile, and the native damage path. The test verifies a predesignated next-round auto-hit and rejects wrong-phase and duplicate expenditures. It does not verify concealment with two active players, advanced terrain and cover, or persisted arrivals. Hosted purchase and arrival tests are described below.


### Strike purchase planning

The Solo Practice force builder offers 22 Strike cards. Native quotes use the printed BSP costs and
20 BV per BSP. Each selected copy is priced separately. An optional separate BSP cap keeps
Strike prices out of force BV. Bluff requires hidden aerospace and is limited to one per plan.
The smoke and Copperhead prices derive from their standard artillery purchases. Native smoke
tests check all prices, duplicate Thumpers, budget modes, and Bluff eligibility.

Solo Practice can launch with supported direct-fire ground cards, one Light or Heavy
Air Strike or Bombing card, one Light or Heavy Air Cover card, and multiple artillery
purchases. Standard and smoke cards require separate playable predesignations
before deployment. A strike can target any playable hex, with an automatic hit on a
predesignation and an ordinary scatter roll elsewhere. Air Strikes accept
visible opposing units outside buildings, bridges and water. Air resolution uses the purchased
card's target number and group count. Both declarations are independent of unit fire.
Set `TTC_BFS_TEST_UNITS` to a native mekfiles directory that includes the imported cards to
exercise the purchased Vedette and both Strike declarations in the smoke test. Purchasing
Air Cover enables one scripted opposing Light Air Strike when an eligible friendly unit is
available. The smoke test covers declaration before fire, duplicate decision handling, and
interception ordering. Set `TTC_BFS_TEST_BOMBING=1` to exercise purchased Light Bombing, or `structure` to verify an empty building impact with controlled rolls.
Bombing uses the full margin of failure for scatter and applies zero effects off-board.
Building and bridge hexes are selectable. Structural checks use the actual impact hex
and the proposed intact-deck elevation rule governs bridge blast eligibility. Native map road or pavement on a bridge hex identifies a paved crossing. For partial water cover, each Strike group that rolls a covered leg is lost. MegaMek maps all four leg locations for quads. Battle Armor on civilian roofs, vehicles in civilian garages, and units below civilian bridges use Light military building damage values. Roof collapse applies fall damage. The urban regression suite exercises a native Mek roof fall, damage beneath a civilian bridge, and a save-format round trip of the pending collapse followed by one application at phase close. A four-segment bridge retains its original span through the same save format and propagates collapse on the third segment loss.

The urban suite also runs MegaMek's push resolver with a guaranteed hit. A Castle Brian hex and a surviving wall block follow-through. A failed piloting check after the wall collision adds one fall level. The civilian case verifies that the attacker follows into the vacated hex. The fixture explicitly sets the basement to None. Map themes can mark special terrain with `ttc-wall`, `ttc-turret`, `ttc-civilian`, `ttc-garage`, and `ttc-castle-brian`.

### Hosted vehicle and Strike coverage

Hosted setup supports direct-fire tracked, wheeled, hover and VTOL cards with ordinary
fire and supported No Turret, TC, Snow, Sand, and PRB Specials. Hosted support also covers alternate attacks, handling for the stock card Specials, and underground emplacement orders.
The VTOL path validates clearance at every step and charges one MP per vertical level.
Hosted rosters can buy repeat air strikes, bombing, strafing, air cover, and minefields,
plus multiple standard, smoke or Copperhead artillery purchases. Each player can declare up to three offensive Strikes per turn across these
types. When a defender has cover, attackers lock declarations first. The defender can
assign multiple bought cover cards or pass. All assigned cover rolls before any
offensive rolls, and a canceled attack still spends its card. The minefield position and
purchased Strike inventory are private to the owner. A revealed mine encounter is reported
when an eligible unit crosses it. The current mine implementation handles submitted move
paths and position updates. PRB detection is private, and artillery can clear minefields in
its impact hex. A detonation interrupts movement at a legal stop, eligible missile salvos can clear fields, and emplacement can invalidate a field. Hosted artillery launch coordinates are private through arrival, with the stated
exception for predesignated launches. An eligible conventional unit or support Asset can spot one artillery hex per round. The implemented pairing uses
the same owner and spotter on the launch and arrival rounds. The arrival
target number drops by two, or by one if the spotter fired in either round.
TAG-capable Assets use native target designation before ranged fire. TTC provides a declare-or-pass window when the native Pre-Firing phase is skipped. Supported infantry cards can deploy, and jump infantry uses the native jump route. Basic emplacements deploy outside the seven-hex exclusion and do not take movement turns. The
rules distinguish map-wide off-board Copperhead from the 7–17 hex forward arc
of on-board Asset artillery. On-board artillery resolves during the firing
phase it is declared.

Set `TTC_BFS_TEST_HOSTED=1` together with `TTC_BFS_TEST_UNITS` to run the two-seat hosted
exercise for the BSP budget, four vehicle types, private mine placement and live strafing.

Set `TTC_BFS_TEST_AEROSPACE=hit` or `miss` with the hosted test flags to exercise
a deterministic interception result and verify that bombing and strafing resolve independently.

Set `TTC_BFS_TEST_HOSTED_ARTILLERY=multi` to test two purchases on a 32 by 17
board, including disjoint designations, duplicate order IDs, private setup,
the shared limit with strafing and both next-round impacts. Combine with
`TTC_BFS_TEST_RESTART_ARTILLERY=1` to restore both pending orders.
The solo smoke test checks that two standard purchases cannot fit on one sheet.

Set `TTC_BFS_TEST_HOSTED_ARTILLERY=smoke` or `damage` with the hosted flags to test private
predesignation, the shared launch cap, and a next-round impact. Set `TTC_BFS_TEST_MULTI_MINE=1`
to verify private stacked placement limits. Set `TTC_BFS_TEST_RESTART_ARTILLERY=1` to exercise
a restart during the turn a purchased strike is due to land. The native restart
test recovered private artillery and mine locations and resolved the pending strike
in its original arrival round. Smoke decay and spectator visibility still need live tests.

Set `TTC_BFS_TEST_HOSTED_ARTILLERY=spot` for a controlled attack from an
unregistered hex with paired spotting. Use `conventional` to exercise the same spotting workflow with a BattleMech and check its firing preview. Set `TTC_BFS_TEST_TAG=1` and
`TTC_BFS_TEST_JUMP_ASSET=1` for the corresponding hosted Asset smoke cases. Use `TTC_BFS_TEST_EMPLACEMENT=1` to check basic immobile emplacement deployment and turn order.

Copperhead checks successful friendly TAG on the scheduled arrival round, including
a launch and arrival in the same round. Off-board purchases still arrive one round later. It uses the
declared hex as its homing area and automatically selects the lowest-ID
eligible designated unit there if several qualify. The current implementation
uses the inherited flat 4+ homing roll. The aim can be any full, legal map hex. A failed roll applies one five-point
area-effect group at radius zero. A round with no valid TAG is expended
without damage. Copperhead bypasses ordinary artillery predesignation but
shares its launch and arrival schedule.

Set `TTC_BFS_TEST_HOSTED=1` and `TTC_BFS_TEST_MOUNTED_TAG=1` to verify that a
Raven's native off-board TAG guides a hosted Copperhead on arrival. The smoke
case also checks that the opponent cannot see the declaration options and that
the gateway rejects friendly targets and duplicate submissions.

Set `TTC_BFS_TEST_HOSTED=1` and `TTC_TEST_TRANSPORT=1` to exercise pickup
and drop-off through the live movement API. The unit catalog must include the
Heavy Tracked APC, Foot Platoon (Rifle), and Wolverine WVR-6R.

Set `TTC_BFS_TEST_HOSTED=1` and `TTC_TEST_COMMS=1` to exercise four-player
Comms routing, session isolation, incremental history, and native MegaMek
chat and commands.


### Transport and Battlefield Support follow-up

The hosted smoke test accepts `TTC_TEST_TRANSPORT=vtol`, `adjacent`, `asset`,
and `embarked` to cover a Karnov with jump infantry, a large support vehicle
using adjacent hexes, and an Asset APC with its infantry. The matching unit
files must be present in the test catalog.

Use `TTC_BFS_TEST_DISPLACEMENT=1` to simulate a fall into a vehicle hex
at movement close. The hosted fixture verifies that only the owner sees
the adjacent choices, rejects an opponent, an invalid hex and a duplicate
submission, and checks the new vehicle position during native firing.
The urban suite covers departure before phase close, an occupied escape
hex and destruction when all adjacent terrain is prohibited.

Use `TTC_BFS_TEST_MINE_INTERRUPT=1` for a deterministic crossing that stops the
carrier in the mine hex and `TTC_BFS_TEST_MINE_CLEAR=1` for a missile declaration
against a known field using a Catapult CPLT-C1. Use `TTC_BFS_TEST_POPUP=1` for
private deployment and End Phase reveal and `TTC_BFS_TEST_ASSET_AMS=1` to also
exercise AMS against native missile fire. A probe that detects a Popup in a
full hex reports the contact. The emplacement remains underground until the
door is clear.

`TTC_BFS_TEST_ONBOARD=1` checks Long Tom placement, the caisson footprint, the
forward arc and minimum range, and same-phase impact.
`TTC_BFS_TEST_INDIRECT=1` and `TTC_BFS_TEST_ARROW=1` exercise the alternative
Asset attacks with friendly TAG. The Arrow smoke uses a synthetic launcher
on the Vedette test unit.

Native boards can distinguish TTC garage, civilian, Castle Brian, and turret
hexes with `ttc-garage`, `ttc-civilian`, `ttc-castle-brian`, and `ttc-turret`
theme tokens. Standard board themes continue to use native structure types.

The urban tests use native movement packets for forward and reverse forced
entry and immediate collapse. They also check civilian roof falls, bridge deck
drops, one Light level below a civilian span, and Light damage above a vehicle
in a civilian garage. The managed forced-entry step applies at the end of
a route. Through-building movement still uses MegaMek for intermediate steps.
