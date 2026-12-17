import json,math,os,pathlib,socket,subprocess,tempfile,time,uuid
from urllib.error import HTTPError
from urllib.request import Request,urlopen,build_opener,HTTPCookieProcessor
from http.cookiejar import CookieJar
root=pathlib.Path.cwd()
runtime=pathlib.Path(os.environ["MEGAMEK_RUNTIME"]).resolve()
def api(port,path,data=None,client=None):
 req=Request(f"http://127.0.0.1:{port}/api/{path}", None if data is None else json.dumps(data).encode(),{"Content-Type":"application/json"})
 try:
  with (client.open if client else urlopen)(req,timeout=30 if path=="setup/start" else 4) as response: return response.status,json.load(response)
 except HTTPError as error: return error.code,json.load(error)
def wait(fn,p,seconds=25):
 until=time.monotonic()+seconds
 while time.monotonic()<until:
  if p.poll() is not None: raise RuntimeError(f"Native process exited {p.returncode}")
  try:
   result=fn()
   if result: return result
  except OSError: pass
  time.sleep(.25)
 raise AssertionError("Timed out waiting for state")
def verify_gunnery(port, process, catalog, opponent, restart):
 host_cookies=CookieJar()
 host=build_opener(HTTPCookieProcessor(host_cookies))
 guest=build_opener(HTTPCookieProcessor(CookieJar()))
 def call(client, path, body=None): return api(port,path,body,client)
 case=os.getenv("TTC_TEST_GUNNERY")
 models={
   "native": "Helepolis HEP-2H",
   "tag-only": "Raven RVN-3L",
   "feedback": "Balgaire F",
   "abandon": "Heavy Tracked APC",
   "cancel-abandon": "Balgaire F",
   "aim": "Balgaire F",
   "airmaneuver": "Sabre SB-26",
   "c3i": "Preta C-PRT-O Invictus",
   "capacitor": "Colossus CLS-5S",
   "cargo": "Phoenix Hawk PXH-1",
   "charge": "Phoenix Hawk PXH-1",
   "clear-mine": "Foot Platoon (Rifle)",
   "cover": "Foot Platoon (Rifle)",
   "crew": "Balgaire F",
   "dfa": "Phoenix Hawk PXH-1",
   "directional": "Balgaire F",
   "dock": "Aegis Heavy Cruiser (2372)",
   "eject": "Balgaire F",
   "fighter-back": "Phoenix Hawk LAM PHX-HK2",
   "flight": "Sabre SB-26",
   "ghost": "Raven RVN-3L",
   "hidden": "Balgaire F",
   "iatm": "Balgaire F",
   "lam": "Phoenix Hawk LAM PHX-HK2",
   "lam-damaged": "Phoenix Hawk LAM PHX-HK2",
   "lam-back": "Phoenix Hawk LAM PHX-HK2",
   "lam-double": "Phoenix Hawk LAM PHX-HK2",
   "lam-flight": "Phoenix Hawk LAM PHX-HK2",
   "lam-start": "Phoenix Hawk LAM PHX-HK2",
   "land": "Sabre SB-26",
   "launch": "Leopard CV (2581)",
   "light": "Balgaire F",
   "malfunction": "Heavy Tracked APC",
   "master": "Atlas AS7-CM",
   "nova": "Cephalus A",
   "physical": "Phoenix Hawk PXH-1",
   "traits": "Phoenix Hawk PXH-1",
   "twist": "Phoenix Hawk PXH-1",
   "paint": "Balgaire F",
   "brace": "Phoenix Hawk PXH-1",
   "chaff": "Phoenix Hawk PXH-1",
   "lift": "Phoenix Hawk PXH-1",
   "bootlegger": "J. Edgar Light Hover Tank",
   "proto-close": "Basilisk",
   "physical-light": "Phoenix Hawk PXH-1",
   "called-blow": "Hatchetman HCT-3F",
   "planet": "Balgaire F",
   "pointblank": "Balgaire F",
   "proto": "Basilisk",
   "quad-back": "Boreas Prime",
   "quadvee": "Boreas Prime",
   "rac": "Centurion CN9-D5",
   "join": "Sabre SB-26",
   "recover": "Leopard CV (2581)",
   "reserve": "Balgaire F",
   "rubble": "Hesiod Utility Vehicle B (Bulldozer)",
   "scan": "Raven RVN-3L",
   "sensors": "Balgaire F",
   "space": "Aegis Heavy Cruiser (2372)",
   "split": "Balgaire F",
   "sprint": "Balgaire F",
   "stand": "Balgaire F",
   "swarm": "Elemental Battle Armor (Fire) [Flamer](Sqd5)",
   "swim": "Aquagladius AQS-3",
   "takeoff": "Sabre SB-26",
   "tow": "J-27 Ordnance Transport",
   "train": "Gienah-Durapaq Elite Land Train (Tractor) Series 3",
   "turret": "Heavy Tracked APC",
   "undock": "Aegis Heavy Cruiser (2372)",
   "unjam": "Centurion CN9-D5",
   "victory": "Balgaire F",
   "vtol": "Aeron Strike VTOL",
   "withdraw": "Balgaire F"
 }
 assert case in models,case
 name=models[case]
 model=next(u for u in catalog if u["name"]==name and not u["supportAsset"])
 if case=="master":
  slave=next(u for u in catalog if u["name"]=="Atlas AS7-C")
  primary=dict(id=model["id"],piloting=5,gunnery=2)
  child=dict(id=slave["id"],piloting=5,gunnery=2,master=0)
  def quote(rows): return call(host,"setup/support-quote",dict(units=rows))
  cost,standalone=quote([primary,dict(child,master=None)])
  status,linked=quote([primary,child])
  assert cost==status==200 and linked["bv"]>standalone["bv"],(cost,status,linked,standalone)
  assert quote([primary]+[child]*4)[0]==400
  assert quote([dict(primary,master=1),dict(primary,master=0)])[0]==400
  print("C3 master/slave separate and linked",standalone["bv"],linked["bv"])
  return
 if case in ("c3i","nova"):
  row=dict(id=model["id"],piloting=5,gunnery=2,network=1)
  status,details=call(host,"setup/bv",row)
  assert status==200 and details["networkType"]==("C3i" if case=="c3i" else "Nova CEWS"),details
  status,linked=call(host,"setup/support-quote",dict(units=[row,row]))
  assert status==200,linked
  status,solo=call(host,"setup/support-quote",dict(units=[dict(row,network=0)]*2))
  assert status==200 and linked["bv"]>=solo["bv"],(solo,linked)
  if case=="c3i": assert linked["bv"]>solo["bv"],(solo,linked)
  print("Separate / linked BV",solo["bv"],linked["bv"],flush=True)
  assert call(host,"setup/support-quote",dict(units=[row]*(7 if case=="c3i" else 4)))[0]==400
 options={
  "join":["CAPITAL_FIGHTERS"],
  "native":["ON_MAP_PREDESIGNATE"], "scan":["SCAN_MISSION"], "ghost":["GHOST_TARGETS","ECCM"],
  "rubble":["BULLDOZER"], "directional":["QUIRKS"], "hidden":["HIDDEN"], "pointblank":["HIDDEN"],
  "sprint":["SPRINT","CAREFUL_STAND"], "stand":["SPRINT","CAREFUL_STAND"],
  "bootlegger":["VEHICLE_MANEUVERS"],
  "traits":["PILOT_SPAS","QUIRKS","EDGE","IMPLANTS"],
  "physical":["TRIP","GRAPPLE","JUMP_JET"]
 }
 if case in ("crew","cover","abandon","cancel-abandon"):
  options[case]=["ABANDON","HULL_DOWN","EVADE","DIG_IN","TAKE_COVER"]
 space=case in ("space","undock","dock","recover","join")
 settings=dict(name="Host",map="Space / 32x34 Open space" if space else api(port,"maps")[1]["defaultMap"],
               doubleBlind=case=="sensors",tacticalSensors=case=="sensors",totalWarfare=case in ("crew","native","cancel-abandon"),
               calledShots=case=="split",optionalRules=options.get(case,[]))
 if case=="victory": settings["victoryRules"]=dict(rounds=1,required=2,kills=2,commanders=True,destroyed=90,ratio=300)
 if case in ("planet","light","physical-light"):
  settings["environment"]=dict(gravity=0.75,temperature=14,light="DUSK",weather="LIGHT_RAIN",
                               wind="LIGHT_GALE",direction="NORTH",atmosphere="STANDARD",fog="FOG_LIGHT")
 status,room=call(host,"matches/create",settings)
 assert status==201,room
 try:
  assert call(guest,"matches/join",dict(name="Guest",code=room["code"]))[0]==201
  if case=="reserve":
   seat=room["players"][0]["id"]
   assert call(guest,"matches/team",dict(seat=seat,team=1,zone=8))[0]==403
   assert call(host,"matches/team",dict(seat=seat,team=1,zone=77))[0]==400
   code,result=call(host,"matches/team",dict(seat=seat,team=1,zone=8))
   assert code==200 and result["players"][0]["zone"]==8,result
  if case in ("space","undock","dock","recover","join"):
   assert call(guest,"matches/ready",dict(units=[dict(id=opponent["id"],piloting=5,gunnery=2)]))[0]==400
   opponent=next(t for t in catalog if t["name"]=="Sabre SB-26")
  for client,model in ((host,model),(guest,opponent)):
   if client is host and case in ("dock","recover","join"):
    craft=next(t for t in catalog if t["name"]==("Sabre SB-26" if case in ("recover","join") else "Leopard CV (2581)"))
    status,reply=call(client,"matches/ready",dict(units=[dict(id=m["id"],piloting=0,gunnery=2,velocity=2 if case=="dock" else 1) for m in (model,craft)]))
    assert status==200,reply
    continue
   if client is host and case in ("launch","undock"):
    fighter=next(t for t in catalog if t["name"]==("Sabre SB-26" if case=="launch" else "Leopard CV (2581)"))
    status,reply=call(client,"matches/ready",dict(units=[dict(id=m["id"],piloting=5,gunnery=2) for m in (model,fighter)]))
    assert status==200,reply
    continue
   if client is host and case=="train":
    trailer=next(u for u in catalog if u["name"]=="Gienah-Durapaq Elite Land Train (Trailer) Series 3T")
    status,reply=call(client,"matches/ready",dict(units=[dict(id=m["id"],piloting=5,gunnery=2) for m in (model,trailer,trailer)]))
    assert status==200,reply
    continue
   if client is host and case=="tow":
    trailer=next(u for u in catalog if u["name"]=="J-27 Ordnance Transport (Trailer)")
    status,reply=call(client,"matches/ready",dict(units=[dict(id=m["id"],piloting=5,gunnery=2) for m in (model,trailer)]))
    assert status==200,reply
    continue
   if client is host and case in ("c3i","nova"):
    status,reply=call(client,"matches/ready",dict(units=[row,row]))
    assert status==200,reply
    continue
   row=dict(id=model["id"],piloting=5,gunnery=2)
   if client is host:
    if case=="paint":
     from urllib.parse import urlencode
     library=call(host,"catalog/paint")[1]
     assert library["colors"]["RED"] and library["patterns"]
     paint=dict(key=library["patterns"][0],angle=45,scale=14)
     for invalid in (dict(paint,key="../foo.png"),dict(paint,scale=0),dict(paint,angle=900)):
      assert call(host,"setup/bv",dict(row,paint=invalid))[0]==400
     row["paint"]=paint
     reference=f"http://127.0.0.1:{port}/catalog-sprite/"+str(model["id"])
     painted=host.open(reference+"?"+urlencode(dict(paint=paint["key"],angle=45,scale=14))).read()
     assert painted!=host.open(reference).read()
     assert painted!=host.open(reference+"?paint=RED&angle=0&scale=10").read()
    if case=="directional":
     family=[unit for unit in catalog if unit["name"].startswith(("Balgaire ","Balgare "))]
     assert len(family)==11,[unit["name"] for unit in family]
     for variant in family:
      code,defaults=call(host,"setup/traits",dict(id=variant["id"]))
      assert code==200 and any(t["key"]=="unit:ext_twist" and t["initial"]=="true" for t in defaults),variant["name"]
     code,available=call(host,"setup/traits",row)
     assert code==200,available
     mount=next(t["key"] for t in available if t["key"].endswith(":direct_torso_mount"))
     row["traits"]={mount:"true"}
    if case=="traits":
     code,catalogue=call(host,"setup/traits",row)
     assert code==200,str(catalogue)[:200]
     by_key={t["key"]:t for t in catalogue}
     print(len(by_key),"SPA and quirk choices",flush=True)
     weapon=by_key["spa:weapon_specialist"]["choices"][0]
     mount=next(k for k in by_key if k.startswith("mount:") and k.endswith(":accurate"))
     traits={"spa:dodge_maneuver":"true","spa:melee_master":"true","spa:weapon_specialist":weapon,"unit:easy_pilot":"true","unit:command_mech":"false",mount:"true"}
     for key,value in (("spa:edge","true"),("spa:weapon_specialist","invented"),("unit:easy_pilot","yes"),("mount:999:accurate","true")):
      assert call(host,"setup/bv",dict(row,traits={key:value}))[0]==400,key
     assert "implant:vdni" in by_key and "edge:edge" in by_key
     assert call(host,"setup/bv",dict(row,traits={"edge:edge":"-1"}))[0]==400
     traits.update({"edge:edge":"3","edge:edge_when_headhit":"false","implant:artificial_pain_shunt":"true"})
     row["traits"]=traits
     cost,quoted=call(host,"setup/bv",row)
     assert cost==200 and quoted["bv"]>0,quoted
    if case=="physical":
     assert call(host,"matches/ready",dict(units=[dict(row,traits={"spa:dodge_maneuver":"true"})]))[0]==400
     assert call(host,"matches/ready",dict(units=[dict(row,traits={"unit:easy_pilot":"true"})]))[0]==400
    if case=="crew": row["ejection"]=dict(automatic=False,ammo=True,engine=False,torso=True,head=True)
    if case in ("takeoff","fighter-back","land"): row["altitude"]=int(case=="land")
    if case in ("hidden","pointblank"): row["hidden"]=True
    if case in ("lam-flight","fighter-back"): row["startMode"]=2
    if case in ("lam-start","lam-back","quad-back"): row["startMode"]=1
   if case=="space" or client is host and case=="flight": row["velocity"]=2
   units=[row]
   if case=="split" and client is guest: units.append(row)
   if case=="reserve" and client is host: units.append(dict(row,deployRound=2))
   status,reply=call(client,"matches/ready",dict(units=units))
   assert status==200,reply
  assert call(host,"matches/start",{})[0]==202
  expected={}
  deployed=set()
  def advance():
   for client in (host,guest):
    current=call(client,"state")[1]
    if case=="victory" and current.get("victory"): return True
    snap=current.get("snapshot")
    if not snap: continue
    phase=snap["phase"]
    gid=current["gameId"]
    if case=="traits" and phase=="MOVEMENT":
     unit=next(u for u in snap["units"] if u["id"]==1)
     if client is guest:
      assert not unit["crew"]
      expected["privacy"]=True
     else:
      live=unit["crew"][0]["traits"]
      assert not any("Command 'Mek" in t for t in live) and any("Easy to Pilot" in t for t in live),live
      assert len([t for t in live if t.startswith("SPA /")])==3 and any("Accurate" in t for t in live),live
      assert "Edge / 3 remaining" in live and any(t.startswith("Implant /") for t in live),live
      expected["traits"]=True
    if client is host and expected.get("special") and phase!="MOVEMENT":
     receipt=current["actions"][expected["special"]]
     assert receipt["status"]=="completed",receipt
     return True
    if client is host and expected.get("close") and phase!="PHYSICAL":
     report=current.get("physicalReport","")
     if report:
      print(report[:400])
      assert name in report,report
      if case=="physical-light": assert "illuminated" in report and "Kick" in report,report
      if case=="traits": assert report.lower().count("punch (left")>=2,report
      if case=="called-blow": assert "Hatchet attack" in report,report
      if case=="proto-close": assert "ProtoMek" in report,report
      return True
    if client is host and case=="tag-only":
     if phase=="OFFBOARD" and snap["canPass"]:
      tag=current["assetTag"][0]
      target=next(u for u in snap["units"] if not u["friendly"])
      assert str(target["id"]) in tag["targets"],tag
      order=dict(gameId=gid,round=snap["round"],unit=tag["unit"],target=target["id"])
      assert call(host,"strikes/tag",order)[0]==202
      assert call(host,"strikes/tag",order)[0]==409
      expected["tag"]=True
      continue
     if phase=="FIRING":
      assert expected.get("tag") and "TAG at Wolverine" in current["phaseReports"]["OFFBOARD_REPORT"]["text"],(expected,current["phaseReports"].get("OFFBOARD_REPORT"))
      return True
    if client is host and case in ("native","feedback"):
     if expected.get("phase")!=phase:
      print(phase,flush=True)
      expected["phase"]=phase
     if case=="feedback" and snap.get("decision"):
      prompt=snap["decision"]
      choices=[[1,0],[],[1],[0],[]][expected.get("answered",0)]
      print(prompt["title"],flush=True)
      request=dict(gameId=gid,token=prompt["token"],choices=choices)
      assert call(host,"decision",dict(request,choices=[99]))[0]==400
      assert call(host,"decision",dict(request,token="obsolete"))[0]==409
      if os.getenv("TTC_NATIVE_UI_DEBUG"):
       seat=next(c.value for c in host_cookies if c.name=="ttc_seat")
       subprocess.run(["node","live/tests/native_ui.mjs",os.environ["TTC_NATIVE_UI_DEBUG"],str(port),"feedback"],
                      env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=55)
       assert call(host,"decision",request)[0]==409
       return True
      status,reply=call(host,"decision",request)
      assert status==202,reply
      assert call(host,"decision",request)[0]==409
      expected["answered"]=expected.get("answered",0)+1
      if expected["answered"]==5: return True
      continue
     if case=="native" and snap.get("mapOrders"):
      orders=snap["mapOrders"]
      item=orders["choices"][0]
      row=dict(id=item["id"],x=2 if phase=="DEPLOY_MINEFIELDS" else 4,y=1,density=15)
      if phase=="TARGETING":
       row["ammo"]=item["ammo"][0]["id"]
      request=dict(gameId=gid,round=snap["round"],phase=phase,unit=orders["unit"],placements=[row])
      bad=call(host,"phase-pass",dict(request,placements=[row,row]))
      assert bad[0]==400
      if os.getenv("TTC_NATIVE_UI_DEBUG"):
       seat=next(c.value for c in host_cookies if c.name=="ttc_seat")
       subprocess.run(["node","live/tests/native_ui.mjs",os.environ["TTC_NATIVE_UI_DEBUG"],str(port),phase,str(row["x"]),str(row["y"])],
                      env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=50)
      else:
       code,reply=call(host,"phase-pass",request)
       assert code==202,reply
      expected[phase]=True
      assert call(host,"phase-pass",request)[0]==409
      continue
     if case=="native" and phase=="MOVEMENT" and expected.get("TARGETING"):
      assert expected.get("SET_ARTILLERY_AUTO_HIT_HEXES") and expected.get("DEPLOY_MINEFIELDS"),expected
      return True
    if case=="cancel-abandon" and snap["round"]>2:
     if client is guest: continue
     actor=next(t for t in snap["units"] if t["friendly"])
     assert expected.get("restarted") and actor["crew"][0]["condition"]=="Conscious",(expected,actor["crew"])
     return True
    if case=="abandon" and client is host and expected.get("abandon"):
     if current.get("victory") or any(c["condition"]=="Exited" for t in snap["units"] for c in t["crew"]): return True
     if any(c["condition"]=="Abandonment pending" for t in snap["units"] for c in t["crew"]): expected["pending"]=True
     if snap["round"]>2:
      assert expected.get("pending") and not any("Heavy Tracked APC" in t["name"] and t["friendly"] for t in snap["units"]),str(snap["units"])[:400]
      return True
    assert snap["round"]<=(3 if case=="train" else 2),(case,phase)
    if case=="scan" and expected.get("scan") and phase=="END_REPORT": return True
    if case in ("dock","recover","join") and client is host and expected.get(2) and phase!="MOVEMENT":
     assert not any(t["id"]==2 for t in snap["units"]),str(snap["units"])[:220]
     for n in (1,2):
      assert current["actions"][expected[n]]["status"]=="completed",(n,current["actions"][expected[n]],phase)
     return True
    if case=="space" and expected.get("space") and phase=="FIRING":
     assert len(snap["units"])==2
     return True
    if case in ("launch","undock") and client is host and expected.get("launch"):
     if any(t["friendly"] and ("Sabre" if case=="launch" else "Leopard") in t["name"] for t in snap["units"]): return True
     if phase!="MOVEMENT": raise AssertionError((phase,[t["name"] for t in snap["units"]]))
    if case in ("c3i","nova") and client is host:
     own=[t for t in snap["units"] if t["friendly"]]
     current=snap["round"]
     if len(own)==2 and phase=="INITIATIVE_REPORT" and expected.get("switch")!=current:
      own.sort(key=lambda t:t["id"])
      panel=own[0]["advancedStatus"]["network"]
      assert panel["editable"] and panel["number"]==current and len(panel["members"])==3-current,panel
      req=dict(gameId=gid,unit=own[0]["id"],round=current,phase=phase,network=3-current)
      assert call(client,"equipment",dict(req,round=current-1))[0]==409
      assert call(guest,"equipment",dict(req,gameId=call(guest,"state")[1]["gameId"]))[0]==403
      if os.getenv("TTC_NETWORK_UI_DEBUG"):
       seat=next(c.value for c in host_cookies if c.name=="ttc_seat")
       subprocess.run(["node","live/tests/initiative_ui.mjs",os.environ["TTC_NETWORK_UI_DEBUG"],str(port),str(req["unit"]),str(req["network"])],
                      env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=55)
      else:
       code,reply=call(client,"equipment",req)
       assert code==200 and reply["status"]["network"]["number"]==3-current,reply
      expected["switch"]=current
     if phase=="MOVEMENT" and expected.get("switch")==current:
      assert sorted(t["advancedStatus"]["network"]["number"] for t in own)==[1,3-current],str(own)[:300]
      assert call(client,"equipment",dict(gameId=gid,unit=own[0]["id"],round=current,phase=phase,network=1))[0]==409
      if current==2: return True
      if os.getenv("TTC_NETWORK_RESTART") and not expected.get("restarted"): return "restart"
    if case=="pointblank" and snap.get("pointBlank"):
     assert client is host
     reaction=snap["pointBlank"]
     assert reaction["weapons"],reaction
     request=dict(gameId=gid,token=reaction["token"],weapons=[reaction["weapons"][0]["id"]])
     assert call(host,"reaction",dict(request,weapons=[-1]))[0]==409
     assert call(host,"reaction",request)[0]==202
     assert call(host,"reaction",request)[0]==409
     expected["reaction"]=True
     continue
    if case=="pointblank" and expected.get("reaction") and phase!="MOVEMENT": return True
    if client is host and expected.get("converted") and phase!="MOVEMENT":
     form=next(u["conversion"] for u in snap["units"] if u["friendly"])
     if case=="lam-double" and expected["converted"]==1:
      assert form["current"]=="AirMek",form
      expected["converted"]=None
     else:
      assert form["current"]=={"quadvee":"Vehicle","quad-back":"Quad","lam-back":"Mek","lam-double":"Fighter"}.get(case,"AirMek"),form
      return True
    if client is host and expected.get("impact") and phase in ("PHYSICAL_REPORT","END_REPORT","INITIATIVE_REPORT"):
     return True
    if client is host and case=="iatm" and expected and phase in ("FIRING_REPORT","PHYSICAL","END_REPORT","INITIATIVE_REPORT"):
     shooter=next(u for u in snap["units"] if u["friendly"])
     actual=sorted((b["name"],b["remaining"]) for loc in shooter["locations"] for slot in loc["criticals"] for b in slot["ammo"] if "iATM" in b["name"])
     assert actual==sorted(expected.values()),(actual,expected)
     return True
    if phase.endswith("_REPORT"):
     call(client,"ready",dict(gameId=gid,report=phase,round=snap["round"]))
    elif snap["canPass"]:
     if case=="scan" and phase=="VICTORY_SETUP":
      request=dict(gameId=gid,phase=phase,round=snap["round"])
      if client is host:
       assert call(client,"phase-pass",dict(request,objectives=[dict(x=-1,y=4,radius=2,points=1)]))[0]==409
       request.update(objectives=[dict(x=4,y=4,radius=1,points=1)])
      assert call(client,"phase-pass",request)[0]==202
     elif case=="scan" and client is host and phase=="PREEND_DECLARATIONS":
      assert snap["objectives"]==[dict(x=4,y=4,radius=1,points=1)],snap["objectives"]
      pre=snap["preOrders"]
      assert pre and pre["scanners"],pre
      scanner=str(pre["scanners"][0]["id"])
      request=dict(gameId=gid,phase=phase,round=snap["round"],unit=pre["unit"])
      assert call(client,"phase-pass",dict(request,scans={scanner:dict(x=-1,y=-1)}))[0]==409
      target=next(t["id"] for t in snap["units"] if not t["friendly"])
      code,reply=call(client,"phase-pass",dict(request,scans={scanner:dict(x=4,y=4)}))
      assert code==202,reply
      expected["scan"]=True
     elif case in ("abandon","cancel-abandon") and client is host and phase=="PREEND_DECLARATIONS" and not expected.get("abandon"):
      pre=snap["preOrders"]
      assert pre,phase
      key=next(o["key"] for o in pre["declarations"] if o["key"].startswith("abandon/"))
      request=dict(gameId=gid,phase=phase,round=snap["round"],unit=pre["unit"],declarations={key:"yes"})
      assert call(client,"phase-pass",dict(request,declarations={key:"yes","abandon/-1":"yes"}))[0]==409
      assert call(client,"phase-pass",request)[0]==202
      expected["abandon"]=True
     elif case=="ghost" and client is host and snap.get("preOrders"):
      pre=snap["preOrders"]
      equipment=str(pre["gear"][0]["id"])
      target=next(t["id"] for t in pre["targets"] if t["name"].startswith("Jam "))
      request=dict(gameId=gid,phase=phase,round=snap["round"],unit=pre["unit"],ghosts={equipment:target})
      assert call(client,"phase-pass",dict(request,ghosts={equipment:-99}))[0]==409
      assert call(client,"phase-pass",request)[0]==202
      expected["ghost"]=True
     elif case=="hidden" and client is host and snap.get("preOrders"):
      pre=snap["preOrders"]
      assert pre["hidden"],pre
      request=dict(gameId=gid,phase=phase,round=snap["round"],unit=pre["unit"],reveal=True)
      assert call(client,"phase-pass",dict(request,unit=-99))[0]==409
      assert call(client,"phase-pass",dict(request,ghosts={"0":-99}))[0]==409
      assert call(client,"phase-pass",request)[0]==202
      expected["reveal"]=True
     else: call(client,"phase-pass",dict(gameId=gid,phase=phase,round=snap["round"]))
    elif phase=="DEPLOYMENT":
     for u in snap["deployments"]:
      if not u["zone"]: continue
      if client is host and case=="paint":
       sprite=f"http://127.0.0.1:{port}"+u["sprite"]
       assert host.open(sprite).read()==painted
       try:
        guest.open(sprite)
        assert False,"Undeployed enemy sprite exposed"
       except HTTPError as denied: assert denied.code==404
      if client is host and case=="reserve":
       assert all(c["x"]<2 for c in u["zone"]),u["zone"]
       if "first" not in expected: expected["first"]=u["id"]
       elif expected["first"]!=u["id"]:
        assert snap["round"]>=2,snap["round"]
        return True
      cell=min(u["zone"],key=lambda c:abs(c["x"]-(5 if client is guest and len(deployed)>0 and u["id"] not in deployed else 4))+abs(c["y"]-3))
      if case in ("flight","lam-flight","takeoff","land") and client is guest:
       cell=min(u["zone"],key=lambda c:abs(c["x"]-7)+abs(c["y"]-1))
      if case in ("launch","undock") and client is host:
       if ("Sabre" if case=="launch" else "Leopard") in u["name"]: continue
       assert u["embarkedChoices"],u["name"]
       code,reply=call(client,"deploy",dict(gameId=gid,id=str(uuid.uuid4()),unit=u["id"],facing=0,passengers=[u["embarkedChoices"][0]["unit"]],**cell))
       assert code in (202,409),reply
       continue
      if case=="dock" and client is host:
       pos=(4,33) if u["id"]==1 else (2,32)
       cell=next(c for c in u["zone"] if (c["x"],c["y"])==pos)
       code,reply=call(client,"deploy",dict(gameId=gid,id=str(uuid.uuid4()),unit=u["id"],facing=0 if u["id"]==1 else 1,**cell))
       assert code in (202,409),reply
       continue
      if case=="train" and client is host:
       cell=next(c for c in u["zone"] if c["x"]==4 and c["y"]==3+u["id"])
      if case=="tow" and client is host:
       cell=min(u["zone"],key=lambda c:abs(c["x"]-4)+abs(c["y"]-(6 if "Trailer" in u["name"] else 5)))
      if case=="sprint": cell=min(u["zone"],key=lambda c:abs(c["x"]-(7 if client is guest else 4))-abs(c["y"]-3))
      if case=="withdraw" and client is host: cell=max(u["zone"],key=lambda c:abs(c["y"]-3))
      if client is guest: deployed.add(u["id"])
      call(client,"deploy",dict(gameId=gid,id=str(uuid.uuid4()),unit=u["id"],facing=3 if cell["y"]<3 else 0,**cell))
    else:
     for u in snap["units"]:
      order=dict(gameId=gid,id=str(uuid.uuid4()),unit=u["id"])
      if phase=="MOVEMENT" and u["movable"]:
       if client is guest and case=="swarm":
        if expected.get("walk"): continue
        move=dict(order,x=4,y=5,mode="WALK",route=[dict(x=4,y=n) for n in (2,3,4,5)])
        code,reply=call(client,"moves",move)
        assert code==202,reply
        expected["walk"]=True
        continue
       if client is guest and case=="pointblank":
        if expected.get("moving"): continue
        move=dict(order,x=4,y=4,mode="WALK",route=[dict(x=4,y=n) for n in (2,3,4)])
        code,reply=call(client,"moves",move)
        assert code==202,(reply,u["x"],u["y"])
        expected["moving"]=True
        continue
       if case in ("dock","recover","join") and client is host:
        if u["id"] in expected: continue
        if u["id"]!=1 and (not expected.get(1) or not any(t["id"]==1 and t["moved"] for t in snap["units"])): continue
        route=["FORWARDS"] if case in ("recover","join") else ["FORWARDS","FORWARDS"]+([] if u["id"]==1 else ["TURN_LEFT"])
        move=dict(order,flight=route)
        code,preview=call(client,"move-preview",move)
        assert code==200 and preview["canCommit"],(u["name"],preview)
        if u["id"]!=1:
         assert preview["flight"]["bays"],[(t["id"],t["name"],t["x"],t["y"],t["moved"]) for t in snap["units"]]
         choice=preview["flight"]["bays"][0]["code"]
         assert choice==("DOCK/1" if case=="dock" else "JOIN/1" if case=="join" else "RECOVER/1"),choice
         route.append(choice)
         code,preview=call(client,"move-preview",move)
         assert code==200 and preview["canCommit"],preview
        code,reply=call(client,"moves",move)
        if code==409 and "finish the current move" in reply.get("error",""): continue
        assert code==202,reply
        expected[u["id"]]=move["id"]
        continue
       if case=="space" or case in ("undock","recover","dock","join") and client is guest:
        flight=u["movement"]["flight"]
        if expected.get(("space",u["id"])): continue
        assert flight["space"] and "LAND" not in flight["choices"] and "UP" not in flight["choices"],flight
        move=dict(order,flight=["FORWARDS"]*flight["velocity"])
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],(reply,flight)
        assert call(client,"moves",move)[0]==202
        expected["space"]=expected["space",u["id"]]=True
        continue
       if client is host and case in ("launch","undock"):
        if expected.get("launch"): continue
        flight=u["movement"]["flight"]
        route=["FORWARDS"]*(16 if case=="launch" else flight["velocity"])
        code,preview=call(client,"move-preview",dict(order,flight=route))
        assert code==200 and preview["flight"]["bays"],(preview.get("flight",preview),flight)
        flight=preview["flight"]
        launch=flight["bays"][0]["code"]
        assert launch.startswith("LAUNCH/" if case=="launch" else "UNDOCK/"),launch
        move=dict(order,flight=route+[launch])
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],(reply,move)
        code,reply=call(client,"moves",move)
        assert code==202,reply
        expected["launch"]=True
        continue
       if client is host and case in ("takeoff","land","airmaneuver"):
        flight=u["movement"]["flight"]
        assert flight,u
        move=dict(order,flight=[{"takeoff":"TAKEOFF","land":"LAND","airmaneuver":"MAN/5/0"}[case]])
        code,reply=call(client,"move-preview",move)
        assert code==200,(reply,flight)
        if case=="airmaneuver":
         assert not reply["flight"]["maneuvers"],reply
         assert call(client,"move-preview",dict(move,flight=move["flight"]*2))[0]==400
         return True
        assert reply["canCommit"],reply
        code,reply=call(client,"moves",move)
        assert code==202,reply
        return True
       if client is host and case in ("flight","lam-flight","proto","vtol"):
        if case in ("proto","vtol"):
         assert u["movement"]["walk"]>0,u["movement"]
         move=dict(order,x=u["x"],y=u["y"],mode="WALK",facing=1)
         if case=="vtol": move.update(elevation=1)
        else:
         flight=u["movement"]["flight"]
         assert flight and flight["altitude"]==3 and flight["velocity"]>0,flight
         assert call(host,"moves",dict(order,standStill=True))[0]==400
         move=dict(order,flight=["FORWARDS"])
         code,reply=call(host,"move-preview",move)
         assert code==200 and not reply["canCommit"],(reply,flight)
         assert call(host,"moves",move)[0]==400
         move["flight"]=["FORWARDS"]*u["y"]
         code,reply=call(host,"move-preview",move)
         assert code==200 and "RETURN" in reply["flight"]["choices"],(reply,flight)
         move["flight"].append("RETURN")
        code,reply=call(host,"move-preview",move)
        assert code==200 and reply["canCommit"],(reply,move)
        code,reply=call(host,"moves",move)
        assert code==202,reply
        return True
       if client is host and case=="train":
        if u["id"]!=1 or expected.get("handled")==snap["round"]: continue
        move=dict(order,x=u["x"],y=u["y"],mode="WALK")
        code,preview=call(client,"move-preview",move)
        assert code==200,preview
        choices=preview["handling"]
        if snap["round"]==3:
         assert {c["target"] for c in choices if c["action"]=="DISCONNECT"}=={2,3},choices
         choice=next(c for c in choices if c["action"]=="DISCONNECT" and c["target"]==3)
        else:
         choice=next((c for c in choices if c["action"]=="TOW" and c["carrier"]==snap["round"] and c["target"]==snap["round"]+1),None)
         assert choice,(snap["round"],choices)
        code,reply=call(client,"moves",dict(move,handling=choice))
        assert code==202,reply
        expected["handled"]=snap["round"]
        if snap["round"]==3: return True
        continue
       if client is host and case in ("tow","cargo","rubble","swim","clear-mine"):
        if case=="tow" and "Trailer" in u["name"]: continue
        if expected.get("handled")==snap["round"]: continue
        move=dict(order,x=u["x"],y=u["y"],mode="WALK")
        if case=="swim":
         assert u["movement"]["swim"]>0,u["movement"]
         move.update(y=4,mode="SWIM",route=[dict(x=4,y=4)])
        elif case=="rubble": move.update(maneuver="CLEAR_RUBBLE")
        else:
         code,preview=call(client,"move-preview",move)
         assert code==200 and preview["handling"],(u["name"],u["x"],u["y"],preview)
         want={"tow":"TOW","clear-mine":"CLEAR_MINEFIELD"}.get(case,"PICKUP_CARGO")
         if snap["round"]==2: want={"tow":"DISCONNECT","cargo":"DROP_CARGO"}[case]
         choice=next((item for item in preview["handling"] if item["action"]==want),None)
         assert choice,(want,preview["handling"])
         assert call(client,"move-preview",dict(move,handling=dict(choice,target=999)))[0]==400
         move.update(handling=choice)
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],(move,reply)
        code,reply=call(client,"moves",move)
        assert code==202,reply
        if case in ("cargo","tow") and snap["round"]==1:
         expected["handled"]=1
         continue
        return True
       if client is host and case in ("bootlegger","brace","chaff","lift"):
        move=dict(order,x=u["x"],y=u["y"],mode="WALK")
        if case=="bootlegger":
         assert call(host,"move-preview",dict(move,maneuver="BOOTLEGGER"))[0]==400
         move.update(y=u["y"]-3,route=[dict(x=u["x"],y=u["y"]-i) for i in range(1,4)])
        code,preview=call(host,"move-preview",move)
        assert code==200,preview
        if case=="brace":
         arms=[h for h in preview["handling"] if h["action"]=="BRACE"]
         assert len(arms)==2,(u["x"],u["y"],preview)
         assert call(host,"move-preview",dict(move,handling=dict(arms[0],location=99)))[0]==400
         move.update(handling=arms[0])
        else:
         action={"bootlegger":"BOOTLEGGER","chaff":"CHAFF","lift":"ELEVATOR_DESCEND"}[case]
         assert action in preview["maneuvers"],preview
         move.update(maneuver=action)
        code,preview=call(host,"move-preview",move)
        assert code==200 and preview["canCommit"],preview
        if case=="bootlegger": assert preview["facing"]==3,preview
        code,reply=call(host,"moves",move)
        assert code==202,reply
        expected["special"]=order["id"]
        continue
       if client is host and case=="light":
        if expected.get("light"): continue
        move=dict(order,x=u["x"],y=u["y"],mode="WALK",maneuver="SEARCHLIGHT")
        code,reply=call(host,"move-preview",move)
        assert code==200 and reply["canCommit"],reply
        code,reply=call(host,"moves",move)
        assert code==202,reply
        expected["light"]=True
        continue
       if client is host and case=="hidden":
        assert expected.get("reveal"),(phase,snap["round"])
        return True
       if client is host and case=="planet":
        assert "0.75 G" in snap["conditions"] and "14 C" in snap["conditions"],snap["conditions"]
        print(snap["conditions"])
        return True
       if client is host and case=="ghost" and not expected.get("mode"):
        items=u["advancedStatus"]["equipment"]
        choice=next(((i["id"],m["id"]) for i in items for m in i["choices"] if "ghost" in m["name"].lower()),None)
        assert choice,items
        code,reply=call(host,"equipment",dict(gameId=gid,unit=u["id"],equipment=choice[0],mode=choice[1]))
        assert code==200,reply
        expected["mode"]=True
       if client is host and case=="sensors":
        if os.getenv("TTC_NETWORK_RESTART") and not expected.get("restarted"):
         expected["known"]={t["id"] for t in snap["units"]}
         return "restart"
        panel=u["advancedStatus"]["sensors"]
        choice=next(c["id"] for c in panel["choices"] if c["available"] and c["id"]!=panel["next"])
        request=dict(gameId=gid,unit=u["id"],sensor=choice)
        rejected=call(guest,"equipment",dict(request,gameId=call(guest,"state")[1]["gameId"]))
        assert rejected[0]==403,rejected
        assert call(host,"equipment",dict(request,sensor=999))[0]==409
        code,reply=call(host,"equipment",request)
        assert code==200 and reply["status"]["sensors"]["next"]==choice,reply
        return True
       if client is host and case in ("sprint","stand"):
        m=u["movement"]
        move=dict(order,x=u["x"],y=u["y"],mode="WALK")
        if case=="stand":
         assert m["carefulStand"],m
         move["posture"]="CAREFUL_STAND"
        else:
         assert m["sprint"]>m["run"] and m["climb"] is not None,m
         step=1 if u["y"]==0 else -1
         route=[dict(x=u["x"],y=u["y"]+step*n) for n in range(1,m["run"]+1)]
         move.update(route[-1],route=route,mode="RUN",facing=(u["facing"]+1)%6,climb=not m["climb"])
         assert call(client,"move-preview",move)[0]==400,move
         move["mode"]="SPRINT"
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],(move,m,reply)
        if case=="sprint": assert reply["movementType"]=="MOVE_SPRINT",reply
        code,reply=call(client,"moves",move)
        assert code==202,reply
        return True
       if client is host and case=="lam-damaged":
        assert not u["conversion"]["forms"],u["conversion"]
        move=dict(order,x=u["x"],y=u["y"],mode="AUTO",convertTo=1)
        assert call(client,"move-preview",move)[0]==400
        assert call(client,"moves",move)[0]==400
        return True
       if client is host and case in ("lam","quadvee","lam-start","lam-back","lam-double","quad-back","fighter-back"):
        form=u["conversion"]
        if case=="lam-start":
         assert form["current"]=="AirMek",form
         return True
        if expected.get("converted"): continue
        if case=="lam-double" and snap["round"]==1:
         assert not any(x["id"]==2 for x in form["forms"]),form
         assert call(client,"move-preview",dict(order,x=u["x"],y=u["y"],mode="AUTO",convertTo=2))[0]==400
        destination={"quad-back":0,"lam-back":0,"lam-double":snap["round"]}.get(case,1)
        assert any(x["id"]==destination for x in form["forms"]),form
        move=dict(order,x=u["x"],y=u["y"],mode="AUTO",convertTo=destination)
        assert call(client,"move-preview",dict(move,convertTo=99))[0]==400
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],(form,reply)
        code,reply=call(client,"moves",move)
        assert code==202,reply
        expected["converted"]=snap["round"]
        continue
       if client is host and case=="paint":
        assert host.open(f"http://127.0.0.1:{port}"+u["sprite"]).read()==painted
        if os.getenv("TTC_NETWORK_RESTART") and not expected.get("restarted"): return "restart"
        return True
       if client is host and case=="twist":
        move=dict(order,x=u["x"],y=u["y"],mode="WALK",facing=(u["facing"]+1)%6)
        code,preview=call(client,"move-preview",move)
        assert code==200 and preview["torsoOffsets"]==[-1,0,1],preview
        assert call(client,"moves",dict(move,torsoOffset=2))[0]==400
        move["torsoOffset"]=-1
        assert call(client,"move-preview",move)[1]["used"]==preview["used"]
        stationary=dict(order,x=u["x"],y=u["y"],standStill=True,torsoOffset=-1)
        code,preview=call(client,"move-preview",dict(order,x=u["x"],y=u["y"],mode="AUTO",torsoOffset=-1))
        assert code==200 and preview["used"]==0 and preview["facing"]==u["facing"],preview
        if os.getenv("TTC_NATIVE_UI_DEBUG"):
         if expected.get("legs"): continue
         seat=next(c.value for c in host_cookies if c.name=="ttc_seat")
         subprocess.run(["node","live/tests/native_ui.mjs",os.environ["TTC_NATIVE_UI_DEBUG"],str(port),"TWIST_MOVE",str(u["id"])],
                        env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=55)
        else:
         code,reply=call(client,"moves",stationary)
         assert code==202,reply
        expected["legs"]=(u["x"],u["y"],u["facing"])
        expected["twist"]=(u["facing"]-1)%6
        continue
       if client is host and case in ("charge","dfa","physical","proto-close","physical-light","called-blow","traits"):
        enemy=next(t for t in snap["units"] if not t["friendly"])
        step=1 if enemy["y"]>u["y"] else -1
        route=[dict(x=u["x"],y=y) for y in range(u["y"]+step,enemy["y"]+step,step)]
        if case in ("physical","physical-light","called-blow","traits"): route.pop()
        move=dict(order,**route[-1],mode="JUMP" if case=="dfa" else "WALK",route=route)
        if case=="physical-light": move["maneuver"]="SEARCHLIGHT"
        if case in ("charge","dfa"):
         assert call(host,"move-preview",dict(move,impactTarget=u["id"]))[0]==400
         move["impactTarget"]=enemy["id"]
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],(move,reply)
        if case in ("charge","dfa"): assert reply["impactRoll"],reply
        code,reply=call(client,"moves",move)
        assert code==202,reply
        if case in ("charge","dfa"): expected["impact"]=True
        continue
       if client is host and case=="cancel-abandon":
        action="SHUTDOWN" if snap["round"]==1 else "STARTUP"
        if action=="STARTUP":
         assert expected["abandon"] and u["crew"][0]["condition"]=="Abandonment pending",u["crew"]
        move=dict(order,x=u["x"],y=u["y"],mode="WALK",maneuver=action)
        code,reply=call(client,"moves",move)
        assert code==202,reply
        expected["restarted"]=action=="STARTUP"
        continue
       if client is host and case in ("crew","withdraw","eject","cover"):
        move=dict(order,x=u["x"],y=u["y"],mode="WALK")
        code,reply=call(client,"move-preview",move)
        assert code==200,reply
        actions=reply["maneuvers"]
        action={"crew":"SHUTDOWN" if snap["round"]==1 else "STARTUP","withdraw":"FLEE","eject":"EJECT","cover":"HIT_THE_DECK"}[case]
        assert action in actions,(action,actions,u["movement"])
        assert call(client,"move-preview",dict(move,maneuver="CONVERT_MODE"))[0]==400
        if case=="crew" and snap["round"]==1:
         assert u["crew"][0]["ejection"]==dict(automatic=False,ammo=True,engine=False,torso=True,head=True),u["crew"]
         assert "EJECT" in actions and u["crew"][0]["condition"]=="Conscious",actions
         assert call(client,"move-preview",dict(move,maneuver="EJECT"))[0]==200
        move["maneuver"]=action
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],reply
        code,reply=call(client,"moves",move)
        assert code in (202,409),reply
        if code==202 and action!="SHUTDOWN": return True
        continue
       if client is host and case=="unjam":
        assert u["movement"]["unjam"] and u["crew"],u["movement"]
        move=dict(order,x=u["x"],y=u["y"],mode="WALK",unjam=True)
        assert call(client,"move-preview",dict(move,mode="JUMP"))[0]==400
        code,reply=call(client,"move-preview",move)
        assert code==200 and reply["canCommit"],reply
        code,reply=call(client,"moves",move)
        assert code==202,reply
        return True
       call(client,"moves",dict(order,x=u["x"],y=u["y"],standStill=True))
      elif phase=="FIRING" and u["fireable"]:
       order["weapons"]=[]
       if client is host and case=="twist":
        assert (u["x"],u["y"],u["facing"])==expected["legs"]
        plan=call(client,"state")[1].get("plannedTwists",{})
        assert plan.get(str(u["id"]))==expected["twist"],(plan,u["facing"])
        if os.getenv("TTC_NATIVE_UI_DEBUG"):
         seat=next(c.value for c in host_cookies if c.name=="ttc_seat")
         subprocess.run(["node","live/tests/native_ui.mjs",os.environ["TTC_NATIVE_UI_DEBUG"],str(port),"TWIST_FIRE",str(u["id"]),str(expected["twist"])],
                        env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=55)
        code,reply=call(client,"fire",dict(order,mek=dict(facing=expected["twist"])))
        assert code==202,reply
        return True
       if client is host and case=="ghost":
        if expected.get("ghost"): return True
        assert snap["round"]<2,u["advancedStatus"]
       elif client is host and case not in ("crew","physical","proto-close","physical-light","called-blow","traits","charge","dfa","reserve","victory","c3i","nova","abandon","cancel-abandon","lam-double","scan","tow","train","cargo"):
        if case=="swarm":
         target=next(t["id"] for t in snap["units"] if not t["friendly"])
         code,reply=call(host,"vehicle-fire-preview",dict(gameId=gid,unit=u["id"],target=target))
         assert code==200,reply
         options=reply["weapons"]
         swarm=next((w for w in options if "swarm" in w["name"].lower() and w["available"]),None)
         assert swarm and any("leg" in w["name"].lower() and w["available"] for w in options),[(w["name"],w["available"]) for w in options]
         code,reply=call(host,"fire",dict(order,target=target,weapons=[swarm["id"]]))
         assert code==202,reply
         return True
        if case=="light":
         target=next(t["id"] for t in snap["units"] if not t["friendly"])
         request=dict(gameId=gid,unit=u["id"],target=target)
         code,baseline=call(host,"vehicle-fire-preview",request)
         assert code==200 and baseline["light"],str(baseline)[:150]
         code,reply=call(host,"vehicle-fire-preview",dict(request,illuminate=True))
         assert code==200,reply
         assert call(host,"vehicle-fire-preview",request)[1]==baseline
         code,reply=call(host,"fire",dict(order,target=target,illuminate=True))
         assert code==202,reply
         return True
        if case=="directional":
         assert set(u["mekFire"]["facings"])=={0,1,5},u["mekFire"]
         mount=u["mekFire"]["mounts"][0]
         target=next(t["id"] for t in snap["units"] if not t["friendly"])
         request=dict(gameId=gid,unit=u["id"],target=target)
         baseline=call(host,"vehicle-fire-preview",request)[1]["weapons"]
         assert call(host,"vehicle-fire-preview",dict(request,mek=dict(mounts={mount["id"]:1})))[0]==400
         stance=dict(mounts={mount["id"]:3})
         code,reply=call(host,"vehicle-fire-preview",dict(request,mek=stance))
         assert code==200 and reply["weapons"]!=baseline,reply
         assert call(host,"vehicle-fire-preview",request)[1]["weapons"]==baseline
         code,reply=call(host,"fire",dict(order,mek=stance))
         assert code==202,reply
         return True
        if case=="aim":
         target=next(t["id"] for t in snap["units"] if not t["friendly"])
         request=dict(gameId=gid,unit=u["id"],target=target)
         code,reply=call(host,"vehicle-fire-preview",request)
         gun=next((w for w in reply["weapons"] if w["available"] and w["precision"]),None)
         assert gun,reply
         aim=next(p["aim"] for p in gun["precision"] if p["aim"] is not None)
         pick=dict(weapon=gun["id"],target=target,aim=aim)
         assert call(host,"vehicle-fire-preview",dict(request,plan=[dict(pick,aim=500)]))[0]==400
         code,reply=call(host,"vehicle-fire-preview",dict(request,plan=[pick]))
         assert code==200,reply
         code,reply=call(host,"fire",dict(request,id=order["id"],weapons=[gun["id"]],plan=[pick]))
         assert code==202,reply
         return True
        if case=="split":
         enemies=[t["id"] for t in snap["units"] if not t["friendly"]]
         assert len(enemies)==2,enemies
         request=dict(gameId=gid,unit=u["id"],target=enemies[0])
         code,reply=call(host,"vehicle-fire-preview",request)
         assert code==200,reply
         reply_before=reply["weapons"]
         guns=[w for w in reply["weapons"] if w["available"] and any(p["call"]==1 for p in w["precision"])]
         assert len(guns)>=2,reply
         plan=[dict(weapon=w["id"],target=t) for w,t in zip(guns,enemies)]
         plan[0]["call"]=1
         assert call(host,"vehicle-fire-preview",dict(request,plan=[plan[0],plan[0]]))[0]==400
         assert call(host,"vehicle-fire-preview",dict(request,plan=[dict(plan[0],target=u["id"])]))[0]==400
         code,reply=call(host,"vehicle-fire-preview",dict(request,plan=plan))
         assert code==200,reply
         picks=reply["weapons"][:2]
         assert [w["target"] for w in picks]==enemies and all(w["available"] for w in picks),picks
         assert "called shot" in picks[0]["modifiers"].lower() and "secondary target" in picks[1]["modifiers"].lower(),picks
         assert call(host,"vehicle-fire-preview",request)[1]["weapons"]==reply_before
         code,reply=call(host,"fire",dict(request,id=order["id"],weapons=[w["id"] for w in picks],plan=plan))
         assert code==202,reply
         return True
        if case in ("turret","malfunction"):
         assert u["recovery"],u["name"]
         recovery=next(item["id"] for item in u["recovery"] if (item["id"]==-1)==(case=="turret"))
         assert call(client,"fire",dict(order,recovery=recovery,target=1))[0]==400
         code,reply=call(client,"fire",dict(order,recovery=recovery))
         assert code==202,reply
         return True
        if case in ("rac","capacitor"):
         settings=u["gunnery"]
         if case=="rac":
          item=next((w for w in settings if len((w.get("modes") or {}).get("choices",[]))==6),None)
          assert item,settings
          mount=item["id"]
          mode=item["modes"]["choices"][-1]["id"]
         else:
          item=next((w["capacitor"] for w in settings if w.get("capacitor")),None)
          assert item and item["enabled"],settings
          mount=item["id"]
          mode=1
         for value,status in ((999,400),(mode,200)):
          code,reply=call(client,"weapon-modes",dict(gameId=gid,unit=u["id"],modes={mount:value}))
          assert code==status,(code,reply)
         updated=next(t for t in call(client,"state")[1]["snapshot"]["units"] if t["id"]==u["id"])["gunnery"]
         if case=="rac":
          assert any(w["id"]==mount and w["modes"]["selected"]==mode for w in updated),updated
         else:
          assert any(w.get("capacitor") and w["capacitor"]["id"]==mount and w["capacitor"]["pending"]==mode for w in updated),updated
         return True
        if expected: continue
        settings=[w for w in u["gunnery"] if "Improved ATM" in w["name"]]
        assert {w["location"] for w in settings}=={"LT","RT"},settings
        assert all(any(b["id"]==w["linked"] for b in w["ammoChoices"]) for w in settings),settings
        target=next(t["id"] for t in snap["units"] if not t["friendly"])
        code,options=call(client,f'weapons?unit={u["id"]}&target={target}')
        launchers=[w for w in options if "Improved ATM" in w["name"]]
        assert len(launchers)==2,options
        bins=launchers[0]["ammoChoices"]
        he=next((b for b in bins if "High-Explosive" in b["name"]),None)
        assert he and any("Extended-Range" in b["name"] for b in bins),bins
        weapon=launchers[0]["id"]
        order.update(target=target,weapons=[weapon],ammo={weapon:he["id"]})
        expected.update({b["id"]:(b["name"],b["remaining"]-int(b==he)) for b in bins})
       code,reply=call(client,"fire",order)
       assert code==202,(code,reply)
      elif phase=="PHYSICAL" and u["physical"]:
       if client is host and case in ("physical","physical-light","proto-close","called-blow","traits"):
        target=next(t["id"] for t in snap["units"] if not t["friendly"])
        code,choices=call(client,f'physical?unit={u["id"]}&target={target}')
        assert code==200,choices
        assert call(host,"physical",dict(order,target=target,attack="DEMOLITION"))[0]==400
        assert call(host,"physical",dict(order,target=target,attack="TOXIN"))[0]==400
        if case!="physical":
         legal=[w["id"] for w in choices if w["available"]]
         if case=="traits":
          assert expected["traits"] and expected["privacy"]
          assert u["physicalControls"]["dodge"] and u["physicalControls"]["meleeMaster"]
          attack="LEFT_PUNCH"
         elif case=="physical-light":
          assert "LIGHT" in legal,legal
          attack=next(w for w in legal if w.endswith("_KICK"))
         elif case=="called-blow":
          attack=next((w for w in legal if w.startswith("CLUB-") and w.count("-")==2),None)
         else:
          assert "PROTO" in legal and "LEFT_KICK" not in legal,choices
          attack="PROTO"
         assert attack,choices
         request=dict(order,target=target,attack=attack,illuminate=case=="physical-light")
         if case=="physical-light" and os.getenv("TTC_NATIVE_UI_DEBUG"):
          seat=next(c.value for c in host_cookies if c.name=="ttc_seat")
          subprocess.run(["node","live/tests/native_ui.mjs",os.environ["TTC_NATIVE_UI_DEBUG"],str(port),"PHYSICAL",str(u["id"]),str(target)],
                         env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=55)
         else:
          code,reply=call(host,"physical",request)
          assert code==202,reply
          assert call(host,"physical",request)[0]==200
         assert call(host,"physical",dict(request,id=str(uuid.uuid4())))[0]==409
         expected["close"]=True
         continue
        assert any(w["id"]=="LEFT_KICK" for w in choices),choices
        action=next((w["id"] for w in choices if w["available"] and w["id"].startswith(("JET-","TRIP","GRAPPLE"))),None)
        assert action,choices
        code,reply=call(client,"physical",dict(order,target=target,attack=action))
        assert code==202,reply
        return True
       call(client,"physical",order)
  if wait(advance,process,90)=="restart":
   process=restart(room["code"])
   def restored():
    s=call(host,"state")[1]
    return s if s.get("room",{}).get("recovered") and s.get("snapshot") else None
   recovered=wait(restored,process,75)
   assert recovered["snapshot"]["phase"]=="MOVEMENT",recovered["snapshot"]["phase"]
   if case=="paint":
    actor=next(t for t in recovered["snapshot"]["units"] if t["friendly"])
    assert host.open(f"http://127.0.0.1:{port}"+actor["sprite"]).read()==painted
   elif case=="sensors":
    assert {t["id"] for t in recovered["snapshot"]["units"]}==expected["known"]
    assert all(not t["crew"] for t in recovered["snapshot"]["units"] if not t["friendly"])
   else:
    assert sorted(t["advancedStatus"]["network"]["number"] for t in recovered["snapshot"]["units"] if t["friendly"])==[1,2]
   expected["restarted"]=True
   wait(advance,process,90)
   print("Hosted match recovery passed")
  print(name,case,"check passed")
 finally:
  call(host,"matches/leave",{})

def verify_infantry_transport(port, process, catalog, opponent):
 host=build_opener(HTTPCookieProcessor(CookieJar()))
 guest=build_opener(HTTPCookieProcessor(CookieJar()))
 def call(client, path, body=None): return api(port,path,body,client)
 kind=os.getenv("TTC_TEST_TRANSPORT")
 embarked=kind=="embarked"
 if embarked: kind="asset"
 carrier_name={"vtol":"Karnov UR Transport","adjacent":"HMRV (Hazardous Materials Recovery Vehicle) 'Oppie' O-66",
               "asset":"Savior Repair Vehicle"}.get(kind,"Heavy Tracked APC")
 infantry_name="Jump Platoon (Rifle)" if kind=="vtol" else "Foot Platoon (Rifle)"
 carrier=next(unit for unit in catalog if unit["name"]==carrier_name and unit["supportAsset"]==(kind=="asset"))
 infantry=next(unit for unit in catalog if unit["name"]==infantry_name and unit["supportAsset"]==(kind=="asset"))
 status,room=call(host,"matches/create",dict(name="Host",map=api(port,"maps")[1]["defaultMap"],doubleBlind=False))
 assert status==201,room
 try:
  assert call(guest,"matches/join",dict(name="Guest",code=room["code"]))[0]==201
  for client,units in ((host,[carrier,infantry]),(guest,[opponent])):
   status,reply=call(client,"matches/ready",dict(units=[dict(id=unit["id"],supportGrade="REGULAR") if unit["supportAsset"]
        else dict(id=unit["id"],piloting=5,gunnery=4) for unit in units]))
   assert status==200,reply
  assert call(host,"matches/start",{})[0]==202
  deployed={}
  submitted=set()
  passenger_id=None
  dismount=None
  asset_orders=set()
  def advance():
   nonlocal passenger_id,dismount
   for client in (host,guest):
    current=call(client,"state")[1]
    snapshot=current.get("snapshot")
    if not snapshot: continue
    phase=snapshot["phase"]
    round=snapshot["round"]
    gid=current["gameId"]
    if phase.endswith("_REPORT"):
     call(client,"ready",dict(gameId=gid,report=phase,round=round))
    elif snapshot["canPass"]:
     call(client,"phase-pass",dict(gameId=gid,phase=phase,round=round))
    elif phase=="DEPLOYMENT":
     for unit in snapshot["deployments"]:
      if not unit["zone"]: continue
      cell=deployed.setdefault(client,unit["zone"][0])
      if client is host and unit["name"]==infantry["name"] and kind not in ("asset","vtol"):
       cell=dict(x=cell["x"]+(kind=="adjacent"),y=cell["y"]+1)
      assert cell in unit["zone"],(unit,cell)
      order=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],facing=3 if client is host else 0,**cell)
      if embarked and client is host and unit["name"]==carrier_name:
       seats=unit["embarkedChoices"]
       assert len(seats)==1 and seats[0]["name"]==infantry_name,seats
       order["passengers"]=[seats[0]["unit"]]
      code,body=call(client,"deploy",order)
      assert code in (202,409),(code,body)
      break
    elif phase=="MOVEMENT":
     units=snapshot["units"]
     apc=next((unit for unit in units if unit["name"]==carrier["name"]),None)
     if client is guest:
      defender=next(unit for unit in units if unit["name"]==opponent["name"])
      assert defender.get("transport") is None,defender
     if client is host and embarked and round==1:
      assert apc and len(apc["assetTransport"]["aboard"])==1,units
      assert not any(unit["name"]==infantry_name for unit in units),units
      asset_orders.add(round)
     if client is host and kind=="asset" and round in (1,2) and round not in asset_orders:
      assert apc and apc.get("assetTransport"),units
      options=apc["assetTransport"]["load" if round==1 else "unload"]
      assert len(options)==1,apc
      passenger_id=options[0]["id"]
      action="LOAD" if round==1 else "UNLOAD"
      order=dict(gameId=gid,round=round,unit=apc["id"],passenger=passenger_id,action=action)
      code,reply=call(host,"asset-transport",order)
      assert code==202,(code,reply)
      assert call(host,"asset-transport",order)[0]==200
      asset_orders.add(round)
     if client is host and round>=2 and apc and kind!="asset":
      if (2,apc["id"]) in submitted and not apc["transport"]["aboard"]:
       passenger=next(unit for unit in units if unit["id"]==passenger_id)
       assert dict(x=passenger["x"],y=passenger["y"])==dismount,units
       assert dict(x=apc["x"],y=apc["y"])==deployed[host],units
       assert next(unit for unit in call(guest,"state")[1]["snapshot"]["units"] if unit["id"]==apc["id"]).get("transport") is None
       return True
     for unit in units:
      if not unit["movable"] or (round,unit["id"]) in submitted: continue
      order=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],x=unit["x"],y=unit["y"],standStill=True)
      if client is host and unit==apc and kind!="asset":
       transport=unit["transport"]
       action="LOAD" if round==1 else "UNLOAD"
       options=transport[action.lower()]
       assert len(options)==1,(round,transport,submitted,deployed,[(u["name"],u["x"],u["y"],u["movable"]) for u in units])
       passenger_id=options[0]["id"]
       route=[]
       if action=="LOAD":
        step=dict(x=unit["x"],y=unit["y"]+1) if kind=="adjacent" else options[0]["hex"]
        order.update(step)
        if (step["x"],step["y"])!=(unit["x"],unit["y"]): route=[step]
       elif action=="UNLOAD":
        assert transport["aboard"]==options and all(other["id"]!=passenger_id for other in units),units
        if kind=="vtol":
         assert unit["y"]==deployed[host]["y"],unit
         order["elevation"]=1
        else:
         assert unit["y"]==deployed[host]["y"]+1,unit
         order.update(deployed[host])
         route=[deployed[host]]
       order.update(standStill=False,mode="REVERSE" if kind=="adjacent" and action=="UNLOAD" else "WALK",
                    route=route,transport=dict(action=action,passenger=passenger_id))
       code,body=call(host,"move-preview",dict(order,transport=dict(action=action,passenger=unit["id"])))
       assert code==400,(code,body)
       code,body=call(host,"move-preview",order)
       assert code==200 and body["canCommit"],(code,body,order)
       if action=="UNLOAD":
        sites=body["unloadSites"]
        if kind=="adjacent":
         assert len(sites)>1 and all(site["direction"] is not None for site in sites),sites
         order["transport"]["direction"]=sites[-1]["direction"]
         dismount=sites[-1]["hex"]
        else:
         assert sites==[dict(direction=None,hex=deployed[host])],sites
         dismount=sites[0]["hex"]
      code,body=call(client,"moves",order)
      assert code in (202,409),(code,body)
      if code==202: submitted.add((round,unit["id"]))
    elif phase in ("FIRING","PHYSICAL"):
     if kind=="asset" and client is host and phase=="FIRING" and round==2:
      unit=next(unit for unit in snapshot["units"] if unit["id"]==passenger_id)
      assert not unit["fireable"] and (unit["x"],unit["y"])==(deployed[host]["x"],deployed[host]["y"]),unit
      return True
     for unit in snapshot["units"]:
      if phase=="FIRING" and unit["fireable"]:
       call(client,"fire",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[]))
      elif phase=="PHYSICAL" and unit["physical"]:
       call(client,"physical",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"]))
  wait(advance,process,65)
  print(f"{carrier_name} picked up {infantry_name} and unloaded it on the following turn ({kind}).")
 finally:
  call(host,"matches/leave",{})

def verify_match_comms(port, process, mech):
 clients=[build_opener(HTTPCookieProcessor(CookieJar())) for _ in range(5)]
 host, ally, enemy, third_team, outsider=clients
 def call(client,path,body=None): return api(port,path,body,client)
 def view(client,query=""): return call(client,"state"+query)[1]["comms"]
 map_id=api(port,"maps")[1]["defaultMap"]
 code,room=call(host,"matches/create",dict(name="Host",map=map_id,playerCount=4))
 assert code==201,room
 assert call(outsider,"comms",dict(session="missing",channel="ALL",text="Rejected"))[0]==401
 try:
  for client,name,team in ((ally,"Ally",1),(enemy,"Enemy",2),(third_team,"Third",3)):
   code,joined=call(client,"matches/join",dict(name=name,code=room["code"]))
   assert code==201,joined
   assert call(host,"matches/team",dict(seat=view(client)["self"],team=team))[0]==200
  sender=view(host)
  def send(channel,text,recipient=None):
   time.sleep(.42)
   return call(host,"comms",dict(session=sender["session"],channel=channel,text=text,recipient=recipient))
  assert call(outsider,"comms",dict(session=sender["session"],channel="ALL",text="Rejected"))[0]==401
  assert call(ally,"comms",dict(session=sender["session"],channel="ALL",text="Rejected"))[0]==409
  assert send("ENEMY","wrong team",1)[0]==400
  assert send("INDIVIDUAL","invalid",999)[0]==400
  assert send("SERVER","unavailable")[0]==409
  for channel,text,recipient,expected in (
      ("TEAM","team",None,{0,1}),
      ("ENEMY","enemy",2,{0,2}),
      ("INDIVIDUAL","direct",view(third_team)["self"],{0,3}),
      ("ALL","<b>literal text</b>",None,{0,1,2,3})):
   code,reply=send(channel,text,recipient)
   assert code==202,(code,reply)
   actual={idx for idx,client in enumerate(clients[:4])
           if any(message["text"]==text for message in view(client)["messages"])}
   assert actual==expected,(channel,actual)
  sent=view(host)
  cursor=sent["messages"][-1]["sequence"]
  assert not view(host,f'?comms={sent["session"]}:{cursor}')["messages"]
  assert len(view(host)["messages"])==4
  for client in clients[:4]:
   assert call(client,"matches/ready",dict(units=[dict(id=mech["id"],piloting=5,gunnery=4)]))[0]==200
  assert call(host,"matches/start",{})[0]==202
  wait(lambda:call(host,"state")[1].get("room",{}).get("started"),process,35)
  assert send("SERVER","native Comms smoke message")[0]==202
  def received_native():
   messages=view(ally)["messages"]
   return any(message["channel"]=="SERVER" and "native Comms smoke message" in message["text"] for message in messages)
  wait(received_native,process)
  assert send("SERVER","/help")[0]==202
  wait(lambda:any(message["channel"]=="SERVER" and "Commands" in message["text"] for message in view(host)["messages"]),process)
  assert "comms" not in call(outsider,"state")[1]
  print("Comms routing, session isolation, history cursors, and native MegaMek chat and commands passed.")
 finally:
  call(host,"matches/leave",{})

# TTC_TEST_GUNNERY=iatm|rac|capacitor exercises a hosted firing turn on an empty board.
gunnery_case=os.getenv("TTC_TEST_GUNNERY")
with tempfile.TemporaryDirectory(prefix="ttc-bfs-http-") as directory:
 for scenario in (("setup",) if gunnery_case or os.getenv("TTC_BFS_TEST_HOSTED")=="1" else (os.getenv("TTC_BFS_TEST_SCENARIO", "bfs-movement"), "setup")):
  with socket.socket() as sock:
   sock.bind(("127.0.0.1",0))
   port=sock.getsockname()[1]
  src=pathlib.Path(directory)/"LiveGateway.java"
  source=(root/"live/LiveGateway.java").read_text(encoding="utf-8").replace("new InetSocketAddress(8080)",f'new InetSocketAddress("127.0.0.1", {port})' )
  structure_case=os.getenv("TTC_BFS_TEST_BOMBING") == "structure"
  if structure_case:
   source=source.replace("int roll = Compute.d6(2);\n            int groups = card == SupportStrikeCard.HEAVY_BOMBING",
                         "int roll = 12;\n            int groups = card == SupportStrikeCard.HEAVY_BOMBING")
   source=source.replace("int total = structureRoll() + supportBuildingCheckBonus(damage);",
                         "int total = 12 + supportBuildingCheckBonus(damage);")
  if os.getenv("TTC_BFS_TEST_UNITS"):
   source=source.replace('String scenario = System.getenv("MEGAMEK_SCENARIO");',
                         'Configuration.setUnitsDir(new File(System.getenv("TTC_BFS_TEST_UNITS"))); String scenario = System.getenv("MEGAMEK_SCENARIO");')
  if gunnery_case=="lam-damaged":
   source=source.replace("unit.setDeployed(false);\n                    game.addEntity(unit);", """unit.setDeployed(false);
                    if (unit instanceof LandAirMek lam) {
                        var shoulder = lam.getCritical(Mek.LOC_RIGHT_ARM, 0);
                        if (shoulder.getIndex() != Mek.ACTUATOR_SHOULDER) throw new AssertionError("Missing shoulder");
                        shoulder.setDestroyed(true);
                    }
                    game.addEntity(unit);""")
  if gunnery_case=="train":
   source=source.replace("player.setStartWidth(2);", "player.setStartWidth(3);")
  if gunnery_case=="light":
   source=source.replace("unit.setDeployed(false);\n                    game.addEntity(unit);", """unit.setDeployed(false);
                    game.addEntity(unit);
                    if (unit instanceof QuadMek) {unit.setSearchlightOverride(true); unit.setExternalSearchlight(true); unit.setSearchlightState(false);}""")
  if gunnery_case in ("stand","cancel-abandon"):
   source=source.replace("unit.setDeployed(false);\n                    game.addEntity(unit);", """unit.setDeployed(false);
                    if (unit instanceof QuadMek) unit.setProne(true);
                    game.addEntity(unit);""")
  if gunnery_case in ("charge","dfa","aim"):
   source=source.replace("unit.setDeployed(false);\n                    game.addEntity(unit);", """unit.setDeployed(false);
                    if (unit.getShortName().contains("Wolverine")) unit.performManualShutdown();
                    game.addEntity(unit);""")
  if gunnery_case in ("unjam","turret","malfunction"):
   source=source.replace("unit.setDeployed(false);\n                    game.addEntity(unit);", """unit.setDeployed(false);
                    for (var gun : unit.getWeaponList()) {
                        if (gun.getType().getAmmoType() == AmmoType.AmmoTypeEnum.AC_ROTARY) gun.setJammedImmediately(true);
                    }
                    if (unit instanceof Tank tank) {
                        tank.jamTurret(tank.getLocTurret());
                        tank.addJammedWeapon(tank.getWeaponList().getFirst());
                    }
                    game.addEntity(unit);""")
  if gunnery_case:
   if gunnery_case not in ("space","undock","dock","recover","join"): source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(9, 7);")
   if gunnery_case=="lift":
    source=source.replace("var board = Board.createEmptyBoard(9, 7);","var board = Board.createEmptyBoard(9, 7); board.getHex(4,5).addTerrain(new megamek.common.units.Terrain(Terrains.INDUSTRIAL_ELEVATOR,-2,true,10));")
   if gunnery_case=="chaff":
    source=source.replace("game.addEntity(unit);","if (unit.getShortName().contains(\"Phoenix Hawk\")) unit.addEquipment(MiscType.createISChaffPod(), Mek.LOC_LEFT_TORSO); game.addEntity(unit);")
   if gunnery_case=="brace":
    source=source.replace("var board = Board.createEmptyBoard(9, 7);","var board = Board.createEmptyBoard(9, 7); board.getHex(4,4).setLevel(1);")
   if gunnery_case=="physical-light":
    source=source.replace("game.addEntity(unit);", "game.addEntity(unit); unit.setSearchlightOverride(true); unit.setExternalSearchlight(true); unit.setSearchlightState(false);")
   if gunnery_case=="tag-only":
    # Exercise the same client path as an external server, without a TTC support manager.
    source=source.replace("client.supportManager = manager;", "client.supportManager = null;")
    # Give the Raven a server-issued offboard turn even though this fixture has no incoming guided round.
    source=source.replace("&& hostedCopperheadArriving(game.getRoundCount())) {","&& true) {")
   if gunnery_case=="native":
    source=source.replace("game.addPlayer(seat.id, player);", "if (seat.id == 0) player.setMinefieldCount(0, 1); game.addPlayer(seat.id, player);")
   if gunnery_case=="feedback":
    # Deliver stock request packets to a live client. Capture replies instead of sending unsolicited traffic.
    source=source.replace("    private void receiveDecision(", """
    boolean injected;
    public void sendAMSAssignCFRResponse(int[] ids) { if (!java.util.Arrays.equals(ids,new int[]{1,0})) throw new AssertionError(); }
    public void sendAPDSAssignCFRResponse(Integer id) { if (id!=null) throw new AssertionError(); }
    public void sendTAGTargetCFRResponse(int id) { if (id!=1) throw new AssertionError(); }
    public void sendTelemissileTargetCFRResponse(int id) { if (id!=0) throw new AssertionError(); }
    public void sendDominoCFRResponse(MovePath path) { if (path!=null) throw new AssertionError(); }
    private void receiveDecision(""").replace("        releaseWaitingMove();", """
        if (!injected && phase.isMovement() && getLocalPlayerNumber()==0 && getGame().getEntity(1)!=null) {
            injected=true;
            var shots=List.of(new WeaponAttackAction(2,1,0),new WeaponAttackAction(2,1,1));
            var ids=List.of(1,2);
            handlePacket(new Packet(PacketCommand.CLIENT_FEEDBACK_REQUEST,PacketCommand.CFR_AMS_ASSIGN,1,0,shots));
            handlePacket(new Packet(PacketCommand.CLIENT_FEEDBACK_REQUEST,PacketCommand.CFR_APDS_ASSIGN,1,ids,shots));
            handlePacket(new Packet(PacketCommand.CLIENT_FEEDBACK_REQUEST,PacketCommand.CFR_TAG_TARGET,ids,List.of(0,0)));
            handlePacket(new Packet(PacketCommand.CLIENT_FEEDBACK_REQUEST,PacketCommand.CFR_TELEGUIDED_TARGET,ids,ids));
            handlePacket(new Packet(PacketCommand.CLIENT_FEEDBACK_REQUEST,PacketCommand.CFR_DOMINO_EFFECT,1,2));
        }
        releaseWaitingMove();""",1)
   if gunnery_case in ("takeoff","land","launch","native"):
    source=source.replace("var board = Board.createEmptyBoard(9, 7);","var board = Board.createEmptyBoard(15, 32);")
   if gunnery_case in ("swim","rubble"):
    tile="new megamek.common.units.Terrain(Terrains.WATER,3)" if gunnery_case=="swim" else "new megamek.common.units.Terrain(Terrains.RUBBLE,1)"
    source=source.replace("var board = Board.createEmptyBoard(9, 7);", "var board = Board.createEmptyBoard(9, 7); for(int y=4;y<=6;y++) board.getHex(4,y).addTerrain("+tile+");")
   if gunnery_case=="clear-mine":
    point="if (!resume && getGame().getPhase().isInitiativeReport()) {"
    source=source.replace(point,point+"""
                            var field = megamek.common.equipment.Minefield.createMinefield(new Coords(4,5),0,0,10);
                            getGame().addMinefield(field);
                            getGame().getPlayer(0).addMinefield(field);
                            send(0, new Packet(PacketCommand.SENDING_MINEFIELDS, getGame().getPlayer(0).getMinefields()));""")
   if gunnery_case=="cargo":
    source=source.replace("game.setPhase(GamePhase.LOUNGE);", """game.setPhase(GamePhase.LOUNGE);
            var crate = new megamek.common.equipment.Briefcase();
            crate.setName("Test cargo");
            crate.setTonnage(0.5);
            crate.setId(99);
            game.getGroundObjects().put(new Coords(4,5), new ArrayList<>(List.of(crate)));""")
   if gunnery_case in ("hidden","pointblank"):
    source=source.replace("var board = Board.createEmptyBoard(9, 7);", "var board = Board.createEmptyBoard(9, 7); board.getHex(4,5).addTerrain(new megamek.common.units.Terrain(Terrains.WOODS,1));")
  transport_case=bool(os.getenv("TTC_TEST_TRANSPORT"))
  if transport_case:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
  hosted_case=bool(gunnery_case) or os.getenv("TTC_BFS_TEST_HOSTED")=="1"
  aerospace_case=os.getenv("TTC_BFS_TEST_AEROSPACE") in ("hit","miss")
  mounted_tag=os.getenv("TTC_BFS_TEST_MOUNTED_TAG")=="1"
  copperhead="arrival" if mounted_tag else os.getenv("TTC_BFS_TEST_COPPERHEAD")
  multi=os.getenv("TTC_BFS_TEST_HOSTED_ARTILLERY")=="multi"
  if multi:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(32, 17);")
  artillery_case=multi or bool(copperhead) or os.getenv("TTC_BFS_TEST_HOSTED_ARTILLERY") in ("damage","smoke","spot","conventional")
  if copperhead:
   source=source.replace('int roll = Compute.d6(2);\n            addReport(artilleryReport(card.title + " Strike impacts "',
                         'int roll = 12;\n            addReport(artilleryReport(card.title + " Strike impacts "')
  conventional_spot=os.getenv("TTC_BFS_TEST_HOSTED_ARTILLERY")=="conventional"
  spot_case=os.getenv("TTC_BFS_TEST_HOSTED_ARTILLERY") in ("spot","conventional")
  if conventional_spot or mounted_tag:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
  if spot_case:
   source=source.replace("int roll = auto ? 8 : Compute.d6(2);", "int roll = auto ? 8 : 6;")
  smoke_case=os.getenv("TTC_BFS_TEST_HOSTED_ARTILLERY")=="smoke"
  multi_mines=os.getenv("TTC_BFS_TEST_MULTI_MINE")=="1"
  mine_interrupt=os.getenv("TTC_BFS_TEST_MINE_INTERRUPT")=="1"
  mine_clear=os.getenv("TTC_BFS_TEST_MINE_CLEAR")=="1"
  displacement_case=os.getenv("TTC_BFS_TEST_DISPLACEMENT")=="1"
  if displacement_case:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
   marker="                if (awaitVehicleDisplacement()) return;"
   source=source.replace(marker, """
                if (game.getVictoryContext().put("fixture.fall", true) == null) {
                    var tank = game.getEntitiesVector().stream().filter(unit -> unit.getShortName().contains("Vedette")).findFirst().orElseThrow();
                    var fallen = (Mek) game.getEntitiesVector().stream().filter(Mek.class::isInstance).findFirst().orElseThrow();
                    fallen.setPosition(tank.getPosition());
                    fallen.setProne(true);
                    var hit = new HitData(Mek.LOC_RIGHT_ARM);
                    hit.makeFallDamage(true);
                    damageEntity(fallen, hit, 1);
                    entityUpdate(fallen.getId());
                }
""" + marker)
  onboard=os.getenv("TTC_BFS_TEST_ONBOARD")=="1"
  asset_ams=os.getenv("TTC_BFS_TEST_ASSET_AMS")=="1"
  popup=asset_ams or os.getenv("TTC_BFS_TEST_POPUP")=="1"
  if onboard or popup:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
  if mine_clear:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
   source=source.replace("int roll = Compute.d6(2);\n                addReport(supportReport(unit, unit.getShortName() + \" fires \" + choice.name()",
                         "int roll = 12;\n                addReport(supportReport(unit, unit.getShortName() + \" fires \" + choice.name()")
   source=source.replace("if (Compute.d6(2) >= 5) cleared = true;", "if (true) cleared = true;")
  if mine_interrupt:
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
   source=source.replace("new MineRoll(entry.getKey(), inventory.slot(), Compute.d6(2),",
                         "new MineRoll(entry.getKey(), inventory.slot(), 12,")

  indirect_case=os.getenv("TTC_BFS_TEST_INDIRECT")=="1"
  arrow_case=os.getenv("TTC_BFS_TEST_ARROW")=="1"
  tag_case=(bool(copperhead) and not mounted_tag) or os.getenv("TTC_BFS_TEST_TAG")=="1" or indirect_case or arrow_case
  if arrow_case:
   marker="asset.setVeteranCrew(unit.supportGrade() == SupportGrade.VETERAN);"
   source=source.replace(marker,marker+"""
                if (asset.getShortName().startsWith("Vedette")) {
                    var specials = new ArrayList<>(asset.getSpecials());
                    specials.add(BFSSpecial.of("Arrow", 2));
                    asset.setSpecials(specials);
                }
""")
  jump_case=os.getenv("TTC_BFS_TEST_JUMP_ASSET")=="1"
  emplacement_case=os.getenv("TTC_BFS_TEST_EMPLACEMENT")=="1"
  if tag_case:
   source=source.replace("int roll = Compute.d6(2);\n            int needed = result.getValue();",
                         "int roll = 12;\n            int needed = result.getValue();")
   source=source.replace("var board = boardCatalog.get().takeLayout(layout);", "var board = Board.createEmptyBoard(24, 13);")
  restart_case=os.getenv("TTC_BFS_TEST_RESTART_ARTILLERY")=="1"
  if aerospace_case:
   dice=12 if os.getenv("TTC_BFS_TEST_AEROSPACE")=="hit" else 2
   source=source.replace("int roll = Compute.d6(2);\n                addReport(artilleryReport(defense.card().title",
                         f"int roll = {dice};\n                addReport(artilleryReport(defense.card().title")
  if hosted_case:
   path=json.dumps(str(pathlib.Path(directory)/"ttc-room.json"))
   source=source.replace('Path.of(megamek.MMConstants.SAVEGAME_DIR, "ttc-room.json")','Path.of('+path+')')
  src.write_text(source,encoding="utf-8")
  with (pathlib.Path(directory)/f"{scenario}.log").open("w",encoding="utf-8") as log:
   p=subprocess.Popen(["java","-Djava.awt.headless=true","--add-opens","java.base/java.util=ALL-UNNAMED","--add-opens","java.base/java.util.concurrent=ALL-UNNAMED","-cp",str(runtime/"lib/*"),str(src),str(root/"live/web"),"meks/3039u/Wolverine WVR-6R.mtf"],env={**os.environ,"MEGAMEK_SCENARIO":scenario},cwd=runtime,stdout=log,stderr=log,creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0))
   try:
    if scenario == "setup":
     try:
      wait(lambda:api(port,"state")[1].get("setup"),p,45)
     except AssertionError:
      print(api(port,"state"))
      print((pathlib.Path(directory)/f"{scenario}.log").read_text(encoding="utf-8")[-5000:])
      raise
     catalog=wait(lambda:api(port,"catalog")[1].get("units"),p,65)
     asset=next(u for u in catalog if u["supportAsset"] and u["supportVeteran"])
     code,details=api(port,"catalog/"+str(asset["id"]))
     assert code==200 and len(details["profiles"])==2,(code,details)
     mech=next(u for u in catalog if u["name"]=="Wolverine WVR-6R" and not u["supportAsset"])
     if os.getenv("TTC_TEST_COMMS")=="1":
      verify_match_comms(port,p,mech)
      continue
     if gunnery_case:
      def restart_host(code):
       global p
       assert list(runtime.glob("savegames/ttc-"+code+"*"))
       p.terminate()
       p.wait(timeout=10)
       p=subprocess.Popen(p.args,env={**os.environ,"MEGAMEK_SCENARIO":scenario},cwd=runtime,stdout=log,stderr=log,
                          creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0))
       return p
      verify_gunnery(port,p,catalog,mech,restart_host)
      continue
     if transport_case:
      try:
       verify_infantry_transport(port,p,catalog,mech)
      except AssertionError:
       print((pathlib.Path(directory)/f"{scenario}.log").read_text(encoding="utf-8")[-7000:])
       raise
      continue
     if hosted_case:
      room_cookies=CookieJar()
      host=build_opener(HTTPCookieProcessor(room_cookies))
      guest=build_opener(HTTPCookieProcessor(CookieJar()))
      def call(client, path, body=None):
       return api(port,path,body,client)
      selected=[]
      catalog_names=["Vedette Medium Tank", "J. Edgar Light Hover Tank (TAG)" if tag_case else "J. Edgar Light Hover Tank",
                     "Skulker Wheeled Scout Tank","Warrior H-7 Attack Helicopter"]
      if jump_case:
       catalog_names.append(next(u["name"] for u in catalog if u["supportPlayable"] and "Jump" in u["name"] and u["supportAsset"]))
      if emplacement_case:
       catalog_names.append("Light Emplacement")
      if onboard:
       catalog_names.append("Mobile Long Tom Artillery LT-MOB-25")
      if indirect_case:
       catalog_names.append("Condor Heavy Hover Tank (Upgrade)")
      if popup:
       catalog_names.append("Castle Brian Turret AP")
      for name in catalog_names:
       selected.append(next(u for u in catalog if u["name"]==name and u["supportPlayable"]))
      map_id=api(port,"maps")[1]["defaultMap"]
      status,room=call(host,"matches/create",dict(name="Host",map=map_id,bspLimit=280 if onboard else 210 if multi or indirect_case or arrow_case else 190 if aerospace_case or artillery_case or jump_case or emplacement_case or popup else 160,doubleBlind=not (aerospace_case or tag_case or conventional_spot or mounted_tag or asset_ams)))
      assert status==201,(status,room)
      try:
       assert call(guest,"matches/join",dict(name="Guest",code=room["code"]))[0]==201
       assets=[dict(id=u["id"],supportGrade="REGULAR") for u in selected]
       mek=dict(id=mech["id"],piloting=5,gunnery=4)
       assert call(host,"matches/ready",dict(units=assets*2,strikes=["STRAFING"]*(12 if multi else 4)))[0]==400
       extra=[mek] if conventional_spot else []
       if mine_clear:
        catapult=next(u for u in catalog if u["name"]=="Catapult CPLT-C1")
        extra.append(dict(id=catapult["id"],piloting=5,gunnery=0))
       if mounted_tag:
        raven=next(u for u in catalog if u["name"]=="Raven RVN-3L")
        extra.append(dict(id=raven["id"],piloting=5,gunnery=0))
       enemy_roster=[mek]
       if asset_ams:
        catapult=next(u for u in catalog if u["name"]=="Catapult CPLT-C1")
        enemy_roster=[dict(id=catapult["id"],piloting=5,gunnery=0)]
       for client,units in ((host,assets + extra),(guest,enemy_roster)):
        purchases=["STRAFING"]*4+["LIGHT_MINEFIELD"] if client is host else []
        if multi_mines and client is host:
         purchases+=["HEAVY_MINEFIELD"]
        if artillery_case and client is host:
         if multi: purchases+=["THUMPER"]
         purchases+=["COPPERHEAD_THUMPER" if copperhead else "SMOKE_THUMPER" if smoke_case else "THUMPER"]
        if aerospace_case:
         purchases+=["HEAVY_AIR_STRIKE","LIGHT_BOMBING"] if client is host else ["LIGHT_AIR_COVER"]
        status,result=call(client,"matches/ready",dict(units=units,strikes=purchases))
        assert status==200,(status,result)
       assert call(host,"matches/start",{})[0]==202
       survey={}
       artillery_target={}
       def deploy_hosted():
        for client in (host,guest):
         state=call(client,"state")[1]
         snap=state.get("snapshot",{})
         if not snap: continue
         if snap["phase"]=="MOVEMENT" and client is host:
          assets=[u for u in snap["units"] if u["friendly"] and u.get("support")]
          return state if len(assets)+len(state.get("popups",[]))==len(selected) else None
         if "REPORT" in snap["phase"]:
          call(client,"ready",dict(gameId=state["gameId"],report=snap["phase"],round=snap["round"]))
         if client is host and state.get("artillery",{}).get("setupRequired"):
          assert "artillery" not in call(guest,"state")[1]
          legal=state["artillery"]["legalHexes"]
          designated=[cell for cell in legal if cell["x"]==snap["width"]-1][:5]
          if multi:
           slot=state["artillery"]["slot"]
           assert len(state["artilleryCards"])==2 and "artilleryCards" not in call(guest,"state")[1]
           if slot:
            assert all(c["x"]<16 for c in legal)
            designated=[cell for cell in legal if cell["x"]==0][:5]
            assert call(host,"strikes/predesignate",dict(gameId=state["gameId"],slot=slot,hexes=[dict(x=31,y=i) for i in range(5)]))[0]==400
            artillery_target["second"]=designated[0]
          if not multi or not slot: artillery_target.update(designated[0])
          order=dict(gameId=state["gameId"],slot=state["artillery"]["slot"],hexes=designated)
          assert call(host,"strikes/predesignate",dict(order,hexes=[designated[0]]*5))[0]==400
          status,receipt=call(host,"strikes/predesignate",order)
          assert status==200 and receipt["designated"]==designated,(status,receipt)
          if multi and not slot: continue
         for unit in snap.get("deployments",[])[:1]:
          if not unit["zone"]: continue
          deployment=unit["zone"][0]
          if client is host and state.get("minefield",{}).get("setupRequired"):
           assert "Vedette" in unit["name"],unit["name"]
           deployment=next(cell for cell in unit["zone"] if cell["y"]>(1 if mine_interrupt else 0) and all(
               snap["terrain"][cell["x"]*snap["height"]+cell["y"]+dy]["terrain"]=="clear" for dy in (-1,0)))
           survey.update(x=deployment["x"],y=deployment["y"]-1)
           status,result=call(host,"strikes/minefield",dict(gameId=state["gameId"],slot=0,**survey))
           assert status in (200,202),(status,result)
           if multi_mines:
            assert result["setupRequired"] and result["remaining"]==6,(status,result)
            assert call(host,"strikes/minefield",dict(gameId=state["gameId"],slot=1,**survey))[0]==400
            heavy=next(dict(x=i//snap["height"],y=i%snap["height"]) for i,tile in enumerate(snap["terrain"])
                       if tile["terrain"]=="clear" and i//snap["height"]>=snap["width"]-2)
            assert call(host,"strikes/minefield",dict(gameId=state["gameId"],slot=1,**heavy))[0]==202
           else:
            assert result["remaining"]==2,(status,result)
          if "Castle Brian Turret AP" in unit["name"]:
           occupied = {(u["x"], u["y"]) for u in snap["units"] if u["x"] is not None}
           deployment = next(cell for cell in unit["zone"]
                             if (cell["x"], cell["y"]) not in occupied)
          if "Mobile Long Tom" in unit["name"]:
           deployment=next(cell for cell in unit["zone"] if cell["x"]==5 and cell["y"]==snap["height"]-2)
          order=dict(gameId=state["gameId"],id=str(uuid.uuid4()),unit=unit["id"],facing=0,**deployment)
          status,result=call(client,"deploy",order)
          assert status in (202,409),(status,result)
       try:
        state=wait(deploy_hosted,p,55)
       except AssertionError:
        for client in (host,guest):
         observed=call(client,"state")[1]
         snap=observed.get("snapshot",{})
         print(observed.get("error"), observed.get("room",{}).get("error"), observed.get("room",{}).get("starting"), snap.get("phase"), snap.get("round"), snap.get("turn"), [(u["name"],u["friendly"],u.get("support") is not None) for u in snap.get("units",[])], [(u["name"],len(u["zone"])) for u in snap.get("deployments",[])])
        print((pathlib.Path(directory)/f"{scenario}.log").read_text(encoding="utf-8")[-6000:])
        raise
       if popup:
        hidden=state["popups"][0]
        assert hidden["underground"] and all(unit["id"]!=hidden["unit"] for unit in state["snapshot"]["units"]),state
        opponent=call(guest,"state")[1]
        assert "popups" not in opponent and all(unit["id"]!=hidden["unit"] for unit in opponent["snapshot"]["units"]),opponent
        order=dict(gameId=state["gameId"],round=state["snapshot"]["round"],unit=hidden["unit"],reveal=True)
        assert call(guest,"popup",dict(order,gameId=opponent["gameId"]))[0]==409
        status,receipt=call(host,"popup",order)
        assert status==202,(status,receipt,hidden)
       if emplacement_case:
        gun=next(u for u in state["snapshot"]["units"] if u["name"]=="Light Emplacement")
        assert not gun["movable"] and not gun["canPlan"],gun
       heli=next(u for u in state["snapshot"]["units"] if "Warrior" in u["name"])
       assert heli["support"]["elevation"]>=1,heli
       preview=dict(gameId=state["gameId"],unit=heli["id"],x=heli["x"],y=heli["y"],mode="WALK",route=[])
       status,body=call(host,"move-preview",dict(preview,elevation=0))
       assert status in (400,409),(status,body)
       guest_state=call(guest,"state")[1]
       assert "strafing" in state and "strafing" not in guest_state
       assert state["minefield"]["knownHex"] and "minefield" not in guest_state
       if multi_mines:
        assert len(state["minefields"])==2 and all(field["knownHex"] for field in state["minefields"])
        assert "minefields" not in guest_state
       strafe_id=str(uuid.uuid4())
       flight={}
       hosted_attacks={}
       artillery_launch={}
       defense_done=False
       submitted_moves=set()
       mined=False
       mine_order={}
       clear_order={}
       onboard_order={}
       alternative_fire={}
       tag_receipt={}
       conventional_preview=set()
       jump_order={}
       displaced={}
       def fly_strafing():
        global mined, defense_done
        for client in (host,guest):
         current=call(client,"state")[1]
         snap=current.get("snapshot",{})
         if not snap: continue
         phase=snap["phase"]
         gid=current["gameId"]
         if displacement_case and current.get("displacement"):
          assert client is host and not displaced
          choice=current["displacement"]
          opponent=call(guest,"state")[1]
          assert "displacement" not in opponent
          order=dict(gameId=gid,round=snap["round"],unit=choice["unit"],origin=choice["origin"],
                     destination=choice["destinations"][0])
          assert call(guest,"displace-vehicle",dict(order,gameId=opponent["gameId"]))[0]==409
          assert call(host,"displace-vehicle",dict(order,destination=choice["origin"]))[0]==409
          assert call(host,"displace-vehicle",order)[0]==202
          assert call(host,"displace-vehicle",order)[0]==409
          displaced.update(order)
          continue
         if displacement_case and client is host and phase=="FIRING":
          assert displaced
          vehicle=next(unit for unit in snap["units"] if unit["id"]==displaced["unit"])
          assert dict(x=vehicle["x"],y=vehicle["y"])==displaced["destination"],vehicle
          return "displaced"
         if current.get("firingReport") and client is host: return current["firingReport"]
         if "REPORT" in phase:
          call(client,"ready",dict(gameId=gid,report=phase,round=snap["round"]))
         elif snap["canPass"]:
          if tag_case and client is host and current.get("assetTag") and not tag_receipt:
           options=current["assetTag"][0]
           if options["targets"]:
            target=int(next(iter(options["targets"])))
            order=dict(gameId=gid,round=snap["round"],unit=options["unit"],target=target)
            status,receipt=call(host,"strikes/tag",order)
            assert status==202 and receipt["hit"],(status,receipt)
            assert call(host,"strikes/tag",order)[0]==200
            assert call(host,"strikes/tag",dict(order,target=options["unit"]))[0] in (400,409)
            assert "assetTag" not in call(guest,"state")[1]
            tag_receipt.update(receipt)
          call(client,"phase-pass",dict(gameId=gid,phase=phase,round=snap["round"]))
         elif phase=="MOVEMENT":
          for unit in snap["units"]:
           if unit["movable"] and (gid,unit["id"]) not in submitted_moves:
            order=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],x=unit["x"],y=unit["y"],standStill=True)
            climb=client is host and unit["id"]==heli["id"] and not flight
            cross_mine=client is host and "Vedette" in unit["name"] and not mined
            if climb:
             height=unit["support"]["elevation"]+1
             order.update(mode="WALK",standStill=False,elevation=height,route=[])
             status,body=call(host,"move-preview",order)
             assert status==200 and body["used"]==1,(status,body)
            elif cross_mine:
             beyond=dict(x=survey["x"],y=survey["y"]-1)
             if mine_interrupt:
              order.update(**beyond,mode="WALK",standStill=False,route=[survey,beyond])
              mine_order.update(order)
             else:
              order.update(**survey,mode="WALK",standStill=False,route=[survey])
            elif jump_case and (unit.get("support") or {}).get("jump"):
             occupied={(other["x"],other["y"]) for other in snap["units"]}
             parity=unit["x"]%2
             previews=[]
             for dx,dy in ((0,-1),(0,1),(1,parity),(1,parity-1),(-1,parity),(-1,parity-1)):
              cell=dict(x=unit["x"]+dx,y=unit["y"]+dy)
              if not (0<=cell["x"]<snap["width"] and 0<=cell["y"]<snap["height"]) or (cell["x"],cell["y"]) in occupied: continue
              candidate=dict(order,**cell,mode="JUMP",standStill=False,route=[cell])
              status,body=call(client,"move-preview",candidate)
              previews.append((cell,status,body))
              if status==200 and body["canCommit"]:
               order=candidate
               jump_order.update(unit=unit["id"],**cell)
               break
             assert jump_order,(unit,previews)
            if arrow_case and client is host and "Vedette" in unit["name"]:
             enemy=next(other for other in snap["units"] if not other["friendly"])
             dx=enemy["x"]-order["x"]
             dy=enemy["y"]-order["y"]+((enemy["x"]%2)-(order["x"]%2))/2
             order["facing"]=math.floor(math.atan2(1.5*dx,-math.sqrt(3)*dy)/(math.pi/3)+.5)%6
            status,body=call(client,"moves",order)
            if status==409: continue
            assert status==202,(status,body)
            submitted_moves.add((gid,unit["id"]))
            if climb: flight["elevation"]=height
            if cross_mine: mined=True
         elif phase=="FIRING":
          if tag_case and client is host and not tag_receipt:
           options=current["assetTag"][0]
           unit=next((u for u in snap["units"] if u["fireable"]),None)
           if unit:
            blocked=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[])
            assert call(host,"fire",blocked)[0]==409
           target=int(next(iter(options["targets"])))
           order=dict(gameId=gid,round=snap["round"],unit=options["unit"],target=target)
           status,receipt=call(host,"strikes/tag",order)
           assert status==202 and receipt["hit"],(status,receipt)
           assert call(host,"strikes/tag",order)[0]==200
           assert "assetTag" not in call(guest,"state")[1]
           tag_receipt.update(receipt)
          if aerospace_case and client is host and not hosted_attacks:
           flow=current["hostedAerospace"]
           assert flow["lockRequired"] and flow["blocksFire"],flow
           if any(unit["fireable"] for unit in snap["units"]):
            unit=next(unit for unit in snap["units"] if unit["fireable"])
            assert call(host,"fire",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[]))[0]==409
           for option in flow["offense"]:
            target=option["inventory"]["targets"][0]
            order=dict(gameId=gid,id=str(uuid.uuid4()),round=snap["round"],target=target,card=option["card"])
            assert call(host,"strikes/air",order)[0]==202,order
            assert call(host,"strikes/air",order)[0]==200,order
            hosted_attacks[option["card"]]=order["id"]
          if artillery_case and client is host and not artillery_launch:
           if copperhead:
            enemy=next(unit for unit in snap["units"] if not unit["friendly"])
            artillery_target.update(x=enemy["x"],y=enemy["y"])
           if spot_case:
            scout=next(u for u in snap["units"] if u["friendly"]
                 and ("Wolverine" if conventional_spot else "Vedette") in u["name"])
            artillery_target.update(x=scout["x"],y=scout["y"]+(-1 if conventional_spot else 1))
            status,receipt=call(host,"strikes/spot",dict(gameId=gid,round=snap["round"],
                 unit=scout["id"],**artillery_target))
            assert status==202,(status,receipt)
            assert "artillerySpotters" not in call(guest,"state")[1]
           second=artillery_target.pop("second",None)
           if multi and os.getenv("TTC_NATIVE_UI_DEBUG"):
            seat=next(c.value for c in room_cookies if c.name=="ttc_seat")
            subprocess.run(["node","live/tests/native_ui.mjs",os.environ["TTC_NATIVE_UI_DEBUG"],str(port),"ARTILLERY",str(second["x"]),str(second["y"])],
                           env={**os.environ,"TTC_TEST_SEAT":seat},check=True,timeout=55)
           order=dict(gameId=gid,id=str(uuid.uuid4()),round=snap["round"],**artillery_target)
           assert call(host,"strikes/artillery",order)[0]==202
           assert call(host,"strikes/artillery",order)[0]==200
           if multi:
            assert call(host,"strikes/artillery",dict(order,slot=1))[0]==409
            another=dict(order,slot=1,id=str(uuid.uuid4()),**second)
            assert call(host,"strikes/artillery",another)[0]==202
            assert call(host,"strikes/artillery",another)[0]==200
            assert all(not c["available"] for c in call(host,"state")[1]["artilleryCards"])
           artillery_launch.update(order)
          if current.get("strafing",{}).get("canDeclare"):
           cell=dict(x=heli["x"],y=heli["y"]) if not copperhead else dict(x=snap["width"]-1,y=snap["height"]-1)
           order=dict(gameId=gid,id=strafe_id,round=snap["round"],hexes=[cell])
           assert call(client,"strikes/strafing",dict(order,hexes=[cell,cell]))[0]==400
           for _ in range(1 if aerospace_case or multi else 2 if artillery_case else 3):
            order["id"]=str(uuid.uuid4())
            assert call(client,"strikes/strafing",order)[0]==202
            assert call(client,"strikes/strafing",order)[0]==200
           order["id"]=str(uuid.uuid4())
           assert call(client,"strikes/strafing",order)[0]==409
           inventory=call(host,"state")[1]["strafing"]
           assert inventory["remaining"]==(3 if aerospace_case or multi else 2 if artillery_case else 1) and inventory["launchesLeft"]==0 and not inventory["canDeclare"],inventory
           if aerospace_case:
            guest_view=call(guest,"state")[1]["hostedAerospace"]
            assert guest_view["waiting"] and not guest_view["incoming"],guest_view
            assert call(host,"strikes/aerospace-decision",dict(gameId=gid,round=snap["round"],lock=True))[0]==202
          if aerospace_case and client is guest and not defense_done:
           flow=current["hostedAerospace"]
           if flow["canFinishDefense"]:
            assert len(flow["incoming"])==3,flow
            order=dict(gameId=gid,round=snap["round"],id=str(uuid.uuid4()),
                       attackId=hosted_attacks["HEAVY_AIR_STRIKE"],cover="LIGHT_AIR_COVER")
            assert call(guest,"strikes/aerospace-decision",order)[0]==202
            assert call(guest,"strikes/aerospace-decision",order)[0]==200
            assert call(guest,"strikes/aerospace-decision",dict(gameId=gid,round=snap["round"]))[0]==202
            defense_done=True
          if onboard and client is host and current.get("assetArtillery") and not onboard_order:
           gun=current["assetArtillery"][0]
           vehicle=next(unit for unit in snap["units"] if unit["id"]==gun["unit"])
           assert vehicle["trailer"]==dict(x=vehicle["x"],y=vehicle["y"]+1),vehicle
           site=next(cell for cell in gun["legal"] if cell not in gun["roofs"])
           order=dict(gameId=gid,round=snap["round"],unit=gun["unit"],**site)
           assert call(host,"strikes/asset-artillery",dict(order,x=vehicle["x"],y=vehicle["y"]-1))[0]==400
           assert call(host,"strikes/asset-artillery",dict(order,roof=True))[0]==400
           code,receipt=call(host,"strikes/asset-artillery",order)
           assert code==202,(code,receipt)
           onboard_order.update(order)
           continue
          if mine_clear and client is host and current.get("mineClear") and not clear_order:
           choice=current["mineClear"][0]
           order=dict(gameId=gid,round=snap["round"],**{key:choice[key] for key in ("unit","weapon","ammo","hex")})
           assert call(host,"strikes/mine-clear",dict(order,hex=dict(x=23,y=6)))[0]==400
           code,reply=call(host,"strikes/mine-clear",order)
           assert code==202,(code,reply)
           clear_order.update(order)
           continue
          for unit in snap["units"]:
           if unit["fireable"]:
            if conventional_spot and client is host and "Wolverine" in unit["name"] and snap["round"] not in conventional_preview:
             enemy=next(u for u in snap["units"] if not u["friendly"])
             code,preview=call(host,f'weapons?unit={unit["id"]}&target={enemy["id"]}')
             assert code==200 and any("artillery spotting" in weapon["modifiers"] for weapon in preview),(code,preview)
             conventional_preview.add(snap["round"])
            order=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[])
            if client is host and (indirect_case and "Condor" in unit["name"] or arrow_case and "Vedette" in unit["name"]):
             enemy=next(other for other in snap["units"] if other["id"]==tag_receipt["target"])
             code,options=call(host,f'weapons?unit={unit["id"]}&target={enemy["id"]}')
             choice=-3 if indirect_case else -102
             selected=next((weapon for weapon in options if weapon["id"]==choice and weapon["available"]),None) if code==200 else None
             assert selected,(unit,enemy,code,options)
             order.update(target=enemy["id"],weapons=[choice])
             alternative_fire.update(order)
            call(client,"fire",order)
       firing=wait(fly_strafing,p,45)
       if displacement_case:
        assert firing=="displaced"
        print("The vehicle owner chose a private displacement hex and native firing resumed.")
        continue
       assert firing.count("Strafing Strike over")== (1 if aerospace_case or multi else 2 if artillery_case else 3) and (copperhead or "Strafing against Warrior" in firing),firing
       if aerospace_case:
        assert "Light Bombing against" in firing and "against Heavy Air Strike rolled" in firing,firing
        if os.getenv("TTC_BFS_TEST_AEROSPACE")=="hit":
         assert "Heavy Air Strike canceled by air cover" in firing and "Heavy Air Strike against " not in firing,firing
        else:
         assert "Heavy Air Strike canceled by air cover" not in firing and "Heavy Air Strike against " in firing,firing
        print("Hosted attack lock, interception, independent bombing and the shared launch cap passed.")
       final=call(host,"state")[1]
       flown=next(u for u in final["snapshot"]["units"] if u["id"]==heli["id"])
       assert flown["support"]["elevation"]==flight["elevation"],(flight,flown)
       assert mined and "Minefield triggered" in str(final["phaseReports"]),final["phaseReports"]
       if indirect_case or arrow_case:
        assert alternative_fire and ("Condor Heavy Hover Tank (Upgrade) fires" if indirect_case else "Arrow IV targets") in firing,firing
        print("The Asset used its alternate attack against a friendly TAG designation.")
       if onboard:
        assert onboard_order and "Long Tom rolls" in firing,firing
        assert final["snapshot"]["round"]==onboard_order["round"]
        print("On-board artillery respected its forward range and resolved during the same firing phase.")
       if mine_clear:
        assert clear_order and "Missiles cleared minefields" in firing,firing
        assert final["minefield"]["remaining"]==0,final["minefield"]
        print("A conventional missile attack cleared a known minefield.")
       if mine_interrupt:
        stopped=next(unit for unit in final["snapshot"]["units"] if unit["id"]==mine_order["unit"])
        assert (stopped["x"],stopped["y"])==(survey["x"],survey["y"]),stopped
        assert final["actions"][mine_order["id"]]["status"]=="interrupted",final["actions"][mine_order["id"]]
        print("A detonation stopped the tracked Unit in the entered hex before the plotted destination.")
       if tag_case:
        assert tag_receipt.get("hit"),final["phaseReports"]
        print("Hosted TAG declared and resolved before ranged fire.")
       if jump_case:
        jumped=next(u for u in final["snapshot"]["units"] if u["id"]==jump_order["unit"])
        assert (jumped["x"],jumped["y"])==(jump_order["x"],jump_order["y"]),jumped
        print("Jump infantry Asset deployed and completed a jump.")
       if popup:
        ams_fired=set()
        def popup_emerged():
         for client in (host,guest):
          current=call(client,"state")[1]
          snap=current.get("snapshot",{})
          if not snap: continue
          turret=next((unit for unit in snap["units"] if unit["id"]==hidden["unit"]),None)
          if client is host and turret:
           assert (turret["x"],turret["y"])==(hidden["hex"]["x"],hidden["hex"]["y"]),turret
           if not asset_ams: return True
           if "AMS engaged!" in str(current.get("firingReport")): return True
          phase=snap["phase"]
          gid=current["gameId"]
          if phase.endswith("_REPORT"):
           call(client,"ready",dict(gameId=gid,round=snap["round"],report=phase))
          elif snap["canPass"]:
           call(client,"phase-pass",dict(gameId=gid,round=snap["round"],phase=phase))
          elif phase=="PHYSICAL":
           for unit in snap["units"]:
            if unit["physical"]: call(client,"physical",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"]))
          elif phase=="MOVEMENT":
           for unit in snap["units"]:
            if not unit["movable"]: continue
            order=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],x=unit["x"],y=unit["y"],standStill=True)
            if asset_ams and client is guest and turret:
             dx=turret["x"]-unit["x"]
             dy=turret["y"]-unit["y"]+((turret["x"]%2)-(unit["x"]%2))/2
             angle=math.atan2(1.5*dx,-math.sqrt(3)*dy)
             facing=math.floor(angle/(math.pi/3)+.5)%6
             if facing!=unit["facing"]: order.update(standStill=False,mode="WALK",facing=facing,route=[])
            call(client,"moves",order)
          elif phase=="FIRING" and snap["round"]==2:
           for unit in snap["units"]:
            if not unit["fireable"]: continue
            order=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[])
            if client is guest and unit["id"] not in ams_fired:
             code,options=call(guest,f'weapons?unit={unit["id"]}&target={hidden["unit"]}')
             assert code==200,(code,options)
             launchers=[weapon["id"] for weapon in options if weapon["available"] and "LRM" in weapon["name"]]
             assert launchers,options
             order.update(target=hidden["unit"],weapons=launchers)
             ams_fired.add(unit["id"])
            call(client,"fire",order)
        wait(popup_emerged,p,45)
        print("Popup stayed out of both tactical boards until its owner emerged at End Phase.")
        if asset_ams: print("The emerged turret used native AMS against a Catapult's missile salvo.")
       if artillery_case:
        assert "Strike launched" in firing and "Strike impacts" not in firing,firing
        arrival_spotted=set()
        def reach_artillery_impact():
         for client in (host,guest):
          current=call(client,"state")[1]
          snap=current.get("snapshot",{})
          if not snap: continue
          if client is host and any(marker in str(current.get("firingReport")) for marker in
                  ("Strike impacts","without an arrival-round TAG hit")): return current
          gid=current["gameId"]
          phase=snap["phase"]
          if "REPORT" in phase:
           call(client,"ready",dict(gameId=gid,report=phase,round=snap["round"]))
          elif snap["canPass"]:
           if mounted_tag and client is host and phase=="OFFBOARD" and current.get("assetTag"):
            option=current["assetTag"][0]
            enemy=next(u for u in snap["units"] if not u["friendly"])
            assert str(enemy["id"]) in option["targets"],option
            order=dict(gameId=gid,round=snap["round"],unit=option["unit"],target=enemy["id"])
            assert call(host,"strikes/tag",dict(order,target=option["unit"]))[0]==400
            status,receipt=call(host,"strikes/tag",order)
            assert status==202,(status,receipt)
            assert call(host,"strikes/tag",order)[0]==409
            assert "assetTag" not in call(guest,"state")[1]
            tag_receipt.update(receipt)
            continue
           call(client,"phase-pass",dict(gameId=gid,phase=phase,round=snap["round"]))
          elif phase=="MOVEMENT":
           if restart_case and not restarted: return "checkpoint"
           for unit in snap["units"]:
            if unit["movable"]: call(client,"moves",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],
                 x=unit["x"],y=unit["y"],standStill=True))
          elif phase=="FIRING":
           if copperhead and not mounted_tag and client is host and snap["round"] not in arrival_spotted:
            target=tag_receipt["target"] if copperhead=="arrival" else None
            order=dict(gameId=gid,round=snap["round"],unit=tag_receipt["unit"],target=target)
            code,receipt=call(host,"strikes/tag",order)
            assert code==202,(code,receipt)
            if target is not None: assert receipt["hit"],receipt
            arrival_spotted.add(snap["round"])
           if spot_case and client is host and snap["round"] not in arrival_spotted:
            scout=next(u for u in snap["units"] if u["friendly"]
                 and ("Wolverine" if conventional_spot else "Vedette") in u["name"])
            status,receipt=call(host,"strikes/spot",dict(gameId=gid,round=snap["round"],
                 unit=scout["id"],**artillery_target))
            assert status==202,(status,receipt)
            arrival_spotted.add(snap["round"])
           for unit in snap["units"]:
            if unit["fireable"]: call(client,"fire",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[]))
          elif phase=="PHYSICAL":
           for unit in snap["units"]:
            if unit["physical"]: call(client,"physical",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"]))
        restarted=False
        impact=wait(reach_artillery_impact,p,75)
        if restart_case:
         assert impact=="checkpoint",impact
         checkpoint_files=list(runtime.glob("savegames/ttc-"+room["code"]+"*"))
         assert checkpoint_files
         p.terminate()
         p.wait(timeout=10)
         p=subprocess.Popen(p.args,env={**os.environ,"MEGAMEK_SCENARIO":scenario},cwd=runtime,stdout=log,stderr=log,
                            creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0))
         def recovered_state():
          s=call(host,"state")[1]
          return s if s.get("room",{}).get("recovered") and s.get("snapshot") else None
         recovered=wait(recovered_state,p,75)
         assert recovered["artillery"]["designated"] and recovered["minefield"]["knownHex"],recovered
         assert "artillery" not in call(guest,"state")[1]
         restarted=True
         impact=wait(reach_artillery_impact,p,75)
        report=impact["firingReport"]
        if mounted_tag:
         assert tag_receipt, "Mounted TAG never received a native off-board turn"
         offboard=impact["phaseReports"]["OFFBOARD_REPORT"]
         assert offboard["round"]==tag_receipt["round"]==impact["snapshot"]["round"],offboard
         tag_line=next(line for line in offboard["text"].splitlines() if "TAG at Wolverine" in line)
         print(tag_line.strip())
        if mounted_tag and "misses" in tag_line:
         assert "without an arrival-round TAG hit" in report and "Thumper Copperhead applies" not in report,report
        elif copperhead=="arrival":
         assert "Thumper Copperhead applies 1 groups of 5" in report,report
        elif copperhead:
         assert "without an arrival-round TAG hit" in report and "Thumper Copperhead applies" not in report,report
        else:
         assert ("rolled 6 against 6" if spot_case else "predesignated auto-hit") in report,report
        assert impact["snapshot"]["round"]==artillery_launch["round"]+1,report
        if multi: assert report.count("predesignated auto-hit")==2,report
        if conventional_spot:
         assert artillery_launch["round"] in conventional_preview,conventional_preview
         print("A conventional BattleMech spotted both rounds and showed the native firing penalty.")
        if smoke_case:
         terrain=impact["snapshot"]["terrain"][artillery_target["x"]*impact["snapshot"]["height"]+artillery_target["y"]]
         assert terrain["smoke"]==2,terrain
        print("Hosted artillery predesignation, shared launch allowance and next-round impact passed.")
       print("Hosted mixed vehicle deployment, VTOL climb, private minefield placement and Strafing declaration passed.")
      finally:
       call(host,"matches/leave",{})
      continue
     regular=dict(id=asset["id"],supportGrade="REGULAR")
     veteran=dict(id=asset["id"],supportGrade="VETERAN")
     stock=dict(id=mech["id"],piloting=5,gunnery=4)
     code,integrated=api(port,"setup/support-quote",dict(units=[regular,veteran,stock]))
     assert code==200,(code,integrated)
     one,two,three=integrated["units"]
     assert one["support"]["grade"]=="Regular" and two["support"]["grade"]=="Veteran",integrated
     assert integrated["bsp"]==one["support"]["bsp"]+two["support"]["bsp"]
     assert integrated["bv"]==one["bv"]+two["bv"]+three["bv"]
     code,separate=api(port,"setup/support-quote",dict(units=[regular,veteran,stock],bspLimit=integrated["bsp"]-1))
     assert code==200 and separate["bv"]==three["bv"] and separate["overBudget"],separate
     code,reject=api(port,"setup/start",dict(units=[regular],battlefieldSupportVersion=1))
     assert code==409,reject
     asset=next(u for u in catalog if u["supportAsset"] and "Maxim" in u["name"])
     bases=[u for u in catalog if not u["supportAsset"] and u["name"]==asset["name"]]
     assert bases,(asset,catalog[:3])
     def sprite(id):
      with urlopen(f"http://127.0.0.1:{port}/catalog-sprite/{id}",timeout=10) as response: return response.read()
     assert sprite(asset["id"])==sprite(bases[0]["id"]),"Asset sprite must match its linked model"
     catalog = api(port, "catalog")[1]
     expected_prices = {
         "BLUFF": 5, "LIGHT_AIR_STRIKE": 10, "LIGHT_BOMBING": 13, "HEAVY_AIR_STRIKE": 16,
         "HEAVY_BOMBING": 18, "STRAFING": 22, "LIGHT_AIR_COVER": 5, "HEAVY_AIR_COVER": 8,
         "ARROW_IV": 16, "THUMPER": 12, "SNIPER": 16, "LONG_TOM": 24,
         "SMOKE_ARROW_IV": 8, "SMOKE_THUMPER": 6, "SMOKE_SNIPER": 8, "SMOKE_LONG_TOM": 12,
         "COPPERHEAD_THUMPER": 6, "COPPERHEAD_SNIPER": 8, "COPPERHEAD_LONG_TOM": 12,
         "LIGHT_MINEFIELD": 3, "MEDIUM_MINEFIELD": 5, "HEAVY_MINEFIELD": 8,
     }
     assert {card["id"]: card["bsp"] for card in catalog["strikes"]} == expected_prices
     assert all(card["bv"] == 20 * card["bsp"] for card in catalog["strikes"])
     strikes = ["THUMPER", "THUMPER", "HEAVY_AIR_COVER", "LIGHT_MINEFIELD"]
     status, quote = api(port, "setup/support-quote", dict(units=[stock], strikes=strikes))
     assert status == 200 and quote["bsp"] == 35 and quote["bv"] == three["bv"] + 700, quote
     assert [card["id"] for card in quote["strikes"]] == strikes, quote
     status, quote = api(port, "setup/support-quote", dict(units=[stock], strikes=strikes, bspLimit=34))
     assert status == 200 and quote["bv"] == three["bv"] and quote["overBudget"], quote
     assert api(port, "setup/support-quote", dict(strikes=["BLUFF"]))[0] == 400
     assert api(port, "setup/support-quote", dict(strikes=["BLUFF", "BLUFF"], hiddenAerospace=True))[0] == 400
     status, quote = api(port, "setup/support-quote", dict(strikes=["BLUFF"], hiddenAerospace=True))
     assert status == 200 and quote["bsp"] == 5, quote
     status, _ = api(port, "setup/start", dict(units=[stock], strikes=["STRAFING"]))
     assert status == 409, status
     print("Native BFS quote, linked model, all 22 Strike prices, repeat purchases and both budget modes passed.")
     if os.getenv("TTC_BFS_TEST_UNITS"):
      playable=next(u for u in catalog["units"] if u["name"]=="Vedette Medium Tank" and u["supportPlayable"])
      force=[stock,dict(id=playable["id"],supportGrade="REGULAR")]
      bombing=os.getenv("TTC_BFS_TEST_BOMBING") in ("1", "structure")
      air_card="LIGHT_BOMBING" if bombing else "HEAVY_AIR_STRIKE"
      order=dict(units=force,strikes=["THUMPER",air_card] + ([] if structure_case else ["LIGHT_AIR_COVER"]))
      order["map"]="City BattleMats/32x17 Shopping District" if structure_case else api(port,"maps")[1]["defaultMap"]
      status,quote=api(port,"setup/support-quote",dict(units=force,strikes=order["strikes"]))
      assert status==200,(status,quote)
      assert api(port,"setup/start",dict(order,bspLimit=quote["bsp"]-1))[0]==400
      if not structure_case:
       sheet=next(m["id"] for m in api(port,"maps")[1]["maps"] if m["width"]==16 and m["height"]==17)
       invalid=api(port,"setup/start",dict(order,map=sheet,strikes=["THUMPER","THUMPER"]))
       assert invalid[0]==400 and "map sheets" in invalid[1]["error"],invalid
      status,result=api(port,"setup/start",dict(order,bspLimit=quote["bsp"]))
      assert status==201,(status,result)
      state=wait(
          lambda: next((s for s in [api(port,"state")[1]] if (s.get("artillery") or {}).get("setupRequired")),None),p)
      gid=state["gameId"]
      inventory=state["artillery"]
      legal=inventory["legalHexes"][:5]
      assert len(legal)==5 and not inventory["canDeclare"],inventory
      for unit in state["snapshot"]["deployments"][:1]:
       blocked=dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],facing=0,**unit["zone"][0])
       assert api(port,"deploy",blocked)[0]==409
      assert api(port,"strikes/predesignate",dict(gameId=gid,hexes=[legal[0]]*5))[0]==400
      status,updated=api(port,"strikes/predesignate",dict(gameId=gid,hexes=legal))
      assert status==200 and updated["designated"]==legal and not updated["setupRequired"],(status,updated)
      def deploy_purchased():
       s=api(port,"state")[1]
       snap=s.get("snapshot",{})
       if snap.get("phase")!="DEPLOYMENT": return snap
       if snap["deployments"] and snap["deployments"][0]["zone"]:
        unit=snap["deployments"][0]
        status,result=api(port,"deploy",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],facing=0,**unit["zone"][0]))
        assert status in (202,409),(status,result)
      deployed=wait(deploy_purchased,p)
      assert any(u.get("support") and "Vedette" in u["name"] for u in deployed["units"]),deployed["units"]
      air_id=str(uuid.uuid4())
      thumper_id=str(uuid.uuid4())
      cover_decision=None
      def play_purchased_strikes():
       global cover_decision
       current=api(port,"state")[1]
       snap=current["snapshot"]
       phase=snap["phase"]
       if current.get("firingReport"): return str(current["firingReport"])
       if phase=="MOVEMENT":
        for unit in snap["units"]:
         if unit["movable"]:
          api(port,"moves",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],x=unit["x"],y=unit["y"],standStill=True))
       elif phase=="FIRING":
        cover=current.get("airCover")
        if cover and cover["incomingStrike"]:
         assert cover["targetNumber"]==4,cover
         shooter=next((u for u in snap["units"] if u["fireable"]),None)
         if shooter:
          blocked=dict(gameId=gid,id=str(uuid.uuid4()),unit=shooter["id"],weapons=[])
          assert api(port,"fire",blocked)[0]==409
         cover_decision=dict(gameId=gid,round=snap["round"],intercept=True)
         assert api(port,"strikes/air-cover",dict(cover_decision,round=snap["round"]+1))[0]==409
         assert api(port,"strikes/air-cover",cover_decision)[0]==202
         assert api(port,"strikes/air-cover",cover_decision)[0]==200
         assert api(port,"strikes/air-cover",dict(cover_decision,intercept=False))[0]==409
        inventory=current["airStrike"]
        if inventory["canDeclare"]:
         invalid=dict(gameId=gid,id=air_id,round=snap["round"],target=1)
         assert api(port,"strikes/air",invalid)[0]==400
         if structure_case:
          occupied={(u["x"],u["y"]) for u in snap["units"]}
          empty=next(h for h in inventory["structures"] if (h["x"],h["y"]) not in occupied)
          air=dict(gameId=gid,id=air_id,round=snap["round"],**empty)
         else:
          assert inventory["targets"],inventory
          air=dict(gameId=gid,id=air_id,round=snap["round"],target=inventory["targets"][0])
         assert api(port,"strikes/air",air)[0]==202
         assert api(port,"strikes/air",air)[0]==200
        if current["artillery"]["canDeclare"]:
         strike=dict(gameId=gid,id=thumper_id,round=snap["round"],**legal[0])
         assert api(port,"strikes/artillery",strike)[0]==202
        for unit in snap["units"]:
         if unit["fireable"]:
          api(port,"fire",dict(gameId=gid,id=str(uuid.uuid4()),unit=unit["id"],weapons=[]))
       elif "REPORT" in phase:
        api(port,"ready",dict(gameId=gid,report=phase,round=snap["round"]))
      report=wait(play_purchased_strikes,p)
      air_name="Light Bombing" if bombing else "Heavy Air Strike"
      assert report.count(air_name+" against")==1 and report.count("Thumper Strike launched")==1,report
      if structure_case:
       assert "takes 15 structural damage" in report and "; destroyed." in report,report
      elif bombing:
       assert "Light Bombing applies 3 groups of 5" in report or "Light Bombing impacts" in report or "Light Bombing scattered off the board" in report,report
      else:
       assert "Heavy Air Strike applies 4 groups of 5" in report or "against 6 and missed" in report,report
      if not structure_case:
       assert cover_decision and report.count("Light Air Cover rolled")==1,report
       if "intercepted the incoming Light Air Strike" in report:
        assert "Incoming Light Air Strike against" not in report,report
       else:
        assert "missed the interception" in report and "Incoming Light Air Strike against" in report,report
      print("Empty building took one 15-point bombing payload and failed its structural check."
            if structure_case else "Purchased Vedette, outgoing Strikes, and the Air Cover interception window passed in Solo Practice.")

     continue
    def deploy_assets():
     state=api(port,"state")[1]
     snapshot=state.get("snapshot",{})
     if snapshot.get("phase")!="DEPLOYMENT": return state if snapshot else None
     for unit in snapshot.get("deployments",[]):
      preferred=next((cell for cell in unit["zone"] if cell["x"]==(5 if unit["id"]==2 else 3) and cell["y"]==5),None)
      if preferred is None: continue
      code,body=api(port,"deploy",dict(gameId=state["gameId"],id=str(uuid.uuid4()),unit=unit["id"],facing=0,**preferred))
      assert code in (202,409),(unit,code,body)
    wait(deploy_assets,p,60)
    def move_turn():
     state=api(port,"state")[1]
     snap=state["snapshot"]
     units=snap["units"]
     if "REPORT" in snap["phase"]:
      api(port,"ready",dict(gameId=state["gameId"],report=snap["phase"],round=snap["round"]))
     if snap["phase"]=="MOVEMENT":
      asset=next(u for u in units if u["id"]==2)
      if asset["movable"]: return state,asset
      for u in units:
       if u["movable"]:
        api(port,"moves",dict(gameId=state["gameId"],id=str(uuid.uuid4()),unit=u["id"],x=u["x"],y=u["y"],standStill=True))
    state,asset=wait(move_turn,p)
    expected = dict(mp=5, reverseMp=3, tmm=1, threshold=5, check=7, originalCheck=7, skill=6,
                    grade="Regular", bsp=10, bv=200)
    assert all(asset["support"][key] == value for key, value in expected.items()), asset
    route = [dict(x=asset["x"], y=asset["y"] - step) for step in range(1, 4)]
    order = dict(gameId=state["gameId"], id=str(uuid.uuid4()), unit=2, route=route, **route[-1])
    code,body=api(port,"move-preview",dict(order,mode="RUN"))
    assert code==400,(code,body)
    reverse=dict(order,mode="REVERSE",x=asset["x"],y=asset["y"]+1,route=[dict(x=asset["x"],y=asset["y"]+1)])
    code,preview=api(port,"move-preview",reverse)
    assert code==200 and preview["used"]+preview["remaining"]==3,(code,preview)
    if scenario == "bfs-ground":
     heavy_woods = dict(x=asset["x"] + 1, y=asset["y"])
     bad = dict(order, mode="WALK", route=[heavy_woods], **heavy_woods)
     code, reason = api(port, "move-preview", bad)
     assert code == 400 and "cannot enter terrain" in reason["error"], (code, reason)
    code,preview=api(port,"move-preview",dict(order,mode="WALK"))
    expected_cost = 4 if scenario == "bfs-ground" else 3
    assert code==200 and preview["used"]==expected_cost and preview["used"]+preview["remaining"]==5,(code,preview)
    code,receipt=api(port,"moves",dict(order,mode="WALK"))
    assert code==202,(code,receipt)
    def completed():
     s=api(port,"state")[1]
     u=next(u for u in s["snapshot"]["units"] if u["id"]==2)
     return u if u["y"]==order["y"] else None
    wait(completed,p)
    traveled = api(port, "state")[1]["unitTravel"][str(asset["id"])]
    assert (traveled["origin"]["x"], traveled["origin"]["y"]) == (asset["x"], asset["y"]), traveled
    visited = [(step["x"], step["y"]) for step in traveled["steps"]]
    assert list(dict.fromkeys(visited)) == [(cell["x"], cell["y"]) for cell in route], traveled
    strike = None
    if scenario == "bfs-artillery":
     early = api(port, "state")[1]
     artillery = early["artillery"]
     strike = dict(gameId=early["gameId"], id=str(uuid.uuid4()), round=early["snapshot"]["round"],
                   **artillery["predesignated"])
     assert not artillery["canDeclare"]
     assert api(port, "strikes/artillery", strike)[0] == 409

    def resolve_grouped_fire():
     current = api(port, "state")[1]
     snapshot = current["snapshot"]
     if current.get("firingReport"):
      return current["firingReport"]
     phase = snapshot["phase"]
     if phase == "MOVEMENT":
      for unit in snapshot["units"]:
       if unit["movable"]:
        api(port, "moves", dict(gameId=current["gameId"], id=str(uuid.uuid4()), unit=unit["id"],
                                x=unit["x"], y=unit["y"], standStill=True))
     elif snapshot.get("canPass"):
      api(port, "phase-pass", dict(gameId=current["gameId"], round=snapshot["round"], phase=phase))
     if phase != "FIRING":
      return None
     if strike and current["artillery"]["canDeclare"]:
      assert api(port, "strikes/artillery", strike)[0] == 202
      assert api(port, "strikes/artillery", strike)[0] == 200
      after = api(port, "state")[1]
      assert [unit["fireable"] for unit in after["snapshot"]["units"]] == [unit["fireable"] for unit in snapshot["units"]]
      assert not after["artillery"]["available"]
     for unit in snapshot["units"]:
      if not unit["fireable"]:
       continue
      if unit["id"] == 2:
       code, choices = api(port, "weapons?unit=2&target=3")
       assert code == 200 and len(choices) == 1, (code, choices)
       shot = choices[0]
       assert shot["available"] and "2 groups of 3" in shot["name"], shot
       assert "Attacker movement" not in shot["modifiers"], shot
       command = dict(gameId=current["gameId"], id=str(uuid.uuid4()), unit=2, target=3, weapons=[shot["id"]])
       assert api(port, "fire", dict(command, weapons=[shot["id"], shot["id"]]))[0] == 400
       assert api(port, "fire", command)[0] == 202
       assert api(port, "fire", command)[0] == 200
      else:
       api(port, "fire", dict(gameId=current["gameId"], id=str(uuid.uuid4()), unit=unit["id"], weapons=[]))
     return None

    target_armor = next(unit["armor"] for unit in api(port, "state")[1]["snapshot"]["units"] if unit["id"] == 3)
    report = str(wait(resolve_grouped_fire, p))
    assert report.count("Asset group 1/2") == 1 and report.count("Asset group 2/2") == 1, report
    groups_hit = report.count("| 3 damage")
    target_after = next(unit["armor"] for unit in api(port, "state")[1]["snapshot"]["units"] if unit["id"] == 3)
    assert target_armor - target_after >= 3 * groups_hit or "Internal Structure" in report, (target_armor, target_after, report)
    print(f"Native armor matched {groups_hit} successful Asset groups.")
    if strike:
     assert report.count("Thumper Strike launched") == 1 and "Thumper Strike impacts" not in report, report

     def reach_impact():
      current = api(port, "state")[1]
      snap = current["snapshot"]
      report = str(current.get("firingReport"))
      game = current["gameId"]
      phase = snap["phase"]
      if "Thumper Strike impacts" in report:
       return current
      if phase.endswith("_REPORT"):
       api(port, "ready", dict(gameId=game, report=phase, round=snap["round"]))
      elif snap.get("canPass"):
       api(port, "phase-pass", dict(gameId=game, phase=phase, round=snap["round"]))
      elif phase == "MOVEMENT":
       for unit in snap["units"]:
        if unit["movable"]:
         api(port, "moves", dict(gameId=game, id=str(uuid.uuid4()), unit=unit["id"],
                                 x=unit["x"], y=unit["y"], standStill=True))
      elif phase in ("FIRING", "PHYSICAL"):
       for unit in snap["units"]:
        if phase == "FIRING" and unit["fireable"]:
         api(port, "fire", dict(gameId=game, id=str(uuid.uuid4()), unit=unit["id"], weapons=[]))
        elif phase == "PHYSICAL" and unit["physical"]:
         api(port, "physical", dict(gameId=game, id=str(uuid.uuid4()), unit=unit["id"]))
      return None

     arrival = wait(reach_impact, p)
     assert arrival["snapshot"]["round"] == strike["round"] + 1, arrival["snapshot"]["round"]
     assert arrival["firingReport"].count("Thumper Strike impacts") == 1, arrival["firingReport"]
     native_target = next(unit for unit in arrival["snapshot"]["units"] if unit["id"] == 3)
     impact_report = str(arrival["firingReport"]).split("Ranged Attack Phase", 1)[0]
     assert impact_report.count("takes 5 damage to") == 3, impact_report
     assert native_target["armor"] < target_after, native_target
     print("Thumper launch was independent of unit fire; the next-round auto-hit applied three native 5-point groups once.")
   except Exception:
    output=(pathlib.Path(directory)/f"{scenario}.log").read_text(encoding="utf-8",errors="replace")
    print("\n".join(line for line in output.splitlines() if "Exception" in line and "Unable to delete file" not in line)[-1200:])
    raise
   finally:
    p.terminate()
    p.wait(timeout=10)
 if os.getenv("TTC_BFS_TEST_HOSTED")!="1":
  if gunnery_case: print(f"Hosted {gunnery_case} passed.")
  else: print("Mixed-force deployment and native tracked movement passed across TTC HTTP, including the 5 MP allowance, 3 MP reverse preview, and two independently resolved fire groups.")
