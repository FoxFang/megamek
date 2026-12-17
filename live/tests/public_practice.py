"""Run only against a disposable public-practice Compose project."""
import http.cookiejar
import json
import sys
import uuid
import time
from urllib.error import HTTPError
from urllib.request import build_opener, HTTPCookieProcessor, Request

port = int(sys.argv[1])
base = f'http://127.0.0.1:{port}/api/'
def browser():
    jar = http.cookiejar.CookieJar()
    client = build_opener(HTTPCookieProcessor(jar))
    def call(path, data=None, code=200, headers=None):
        request = Request(base + path, None if data is None else json.dumps(data).encode(),
                          {'Content-Type':'application/json', **(headers or {})})
        try:
            response = client.open(request, timeout=100)
        except HTTPError as error:
            response = error
        with response:
            body = json.load(response)
            assert response.status in (code if isinstance(code, tuple) else (code,)), (path, response.status, str(body)[:170])
            return body
    call.jar = jar
    return call

one, two, third, host, guest = [browser() for _ in range(5)]
assert one('state')['invitesOnly']
one('server/connect', {}, 403)
board = one('maps')['defaultMap']
catalog = one('catalog')['units']
unit = next(u for u in catalog if u['name']=='Wolverine WVR-6R')
roster = [dict(id=unit['id'], piloting=5, gunnery=4)]
order = dict(map=board, units=roster, bot=dict(mode='STANDARD'))
start = 'setup/start'
for _ in range(100):
    status = one(start, dict(order, bot=dict(mode='ADVANCED')), (400,503))
    if 'busy' not in status['error']:break
    time.sleep(2)
else:raise AssertionError('No practice workers ready')
one(start, dict(order, units=roster*5), 400)
one(start, order, 201)
# Run with TTC_SOLO_IDLE_SECONDS=30 in the disposable Compose project.
if '--expiry' in sys.argv:
    from copy import copy
    saved = copy(next(iter(one.jar)))
    assert saved.has_nonstandard_attr('HttpOnly')
    impostor = browser()
    wrong = copy(saved)
    wrong.value = '0.00000000-0000-0000-0000-000000000000'
    impostor.jar.set_cookie(wrong)
    assert impostor('state')['practiceExpired']
    assert not list(impostor.jar)
    while not third(start,order,(201,503)).get("started"):
        time.sleep(1)
    gid = None
    for _ in range(50):
        third('state',code=(200,503),headers={'X-Practice-Input':'1'})
        s = one('state', code=(200,503))
        if s.get('gameId'): gid = s['gameId']
        if s.get('practiceExpired'): break
        time.sleep(1)
    assert gid and s.get('practiceExpired') and not list(one.jar),s.keys()
    print('Idle while polling, invalid token and cleanup passed',flush=True)
    for _ in range(120):
        third('state',headers={'X-Practice-Input':'1'})
        if two(start, order, (201,503)).get('started'): break
        time.sleep(2)
    assert next(iter(two.jar)).value.split('.')[0] == saved.value.split('.')[0]
    impostor.jar.set_cookie(saved)
    assert impostor('state')['practiceExpired']
    assert not list(impostor.jar)
    assert next(iter(two.jar)).value != saved.value
    print('Retired cookie rejected after worker reuse',flush=True)
    two('setup/end',{})
    third('setup/end',{})
    sys.exit()

for _ in range(90):
    if two(start, dict(order, bot=dict(mode='RANGE')), (201,503)).get('started'): break
    time.sleep(1)
else: raise AssertionError('Second slot unavailable')
third(start, order, 503)
assert third('state')['setup']
def ready(player):
    for _ in range(120):
        s = player('state',code=(200,503))
        if s.get('snapshot'): return s
        time.sleep(.25)
    raise AssertionError('Player connection failed')
first, second = ready(one), ready(two)
print('Two players connected', flush=True)
assert first['gameId'] != second['gameId']
assert one('state')['gameId'] == first['gameId']
one('matches/create', dict(name='Host',map=board), 409)
room = host('matches/create', dict(name='Host',map=board), 201)
guest('matches/join', dict(name='Guest',code=room['code']), 201)
for p in (host, guest):
    p(start,order,403)
    p('matches/ready',dict(units=roster))
host('matches/start',{},202)
for attempt in range(70):
    if host('state').get('snapshot'):break
    time.sleep(.5)
for p in (host,guest):
    assert ready(p)['room']['code'] == room['code']
assert not third('state').get('room')
assert one('state')['gameId']==first['gameId']
assert two('state')['gameId']==second['gameId']
last = None
for _ in range(240):
    s = ready(one)
    snap = s['snapshot']
    phase = snap['phase']
    gid = s['gameId']
    if phase != last:
        print(phase,flush=True)
        last = phase
    if phase == 'FIRING':break
    if phase.endswith('_REPORT'):
        one('ready',dict(gameId=gid,report=phase,round=snap['round']), (200,202,409))
    elif phase=='DEPLOYMENT' and snap['deployments']:
        u = snap['deployments'][0]
        if u['zone']:
            one('deploy',dict(gameId=gid,id=str(uuid.uuid4()),unit=u['id'],facing=0,**u['zone'][0]),(200,202,409))
    elif phase=='MOVEMENT':
        for u in snap['units']:
            if u['movable']:
                one('moves',dict(gameId=gid,id=str(uuid.uuid4()),unit=u['id'],x=u['x'],y=u['y'],standStill=True),(200,202,409))
    time.sleep(.25)
assert last=='FIRING'
saved = next(iter(one.jar))
assert saved.name=='ttc_practice' and saved.path=='/api/' and saved.has_nonstandard_attr('HttpOnly')
assert saved.value != next(iter(two.jar)).value
fresh = browser()
fresh.jar.set_cookie(saved)
assert fresh('state')['gameId']==first['gameId']
one('setup/end',{})
assert one('state')['setup']
assert second['gameId']==two('state')['gameId']
two('setup/end',{})
host('matches/leave',{})
print('Parallel practice, capacity, isolation and hosted game passed.')
