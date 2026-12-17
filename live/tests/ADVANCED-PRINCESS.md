# Advanced Princess investigation

TTC uses MegaMek 0.51.02.1, Java 21 source-file launch and one embedded server for Solo Practice.
At 5a11553 LiveGateway.startGame uses a stationary HeadlessClient. There is no TTC bot chooser.
Hosted seats and external connections have separate owners and stay unchanged.

## Engine trace

In megamek/client/bot, BotClient's game listener starts a CalculateBotTurn worker.
calculateMyTurnWorker serializes one bot's orders and calls moveEntity once for the selected path.
Princess.calculateMoveTurn chooses a mover by calculateMoveIndex. continueMovementFor uses
Precognition's PathEnumerator, behavior, withdrawal and special-case paths, pacing and
IPathRanker.rankPaths. This is heuristic, pruned search. BasicPathRanker evaluates movement and
exposure with per-bot caches and FireControl. PathRanker.getBestPath returns the first reverse
TreeSet element. RankedPath.compareTo uses rank, hexes moved, expected damage, then earlier
creation. Do not rebuild that ordering or reroll anything. Empty paths and postprocessing belong
to Princess. calculateDeploymentPathForMovementPhase also calls getBestPath and must be excluded.
calculateDeployment, calculateFiringTurn (firing plans and heat), calculatePhysicalTurn (physical
options), infantry, aerospace and experimental Utility ranking remain native.

## Boundaries and tests

Use initializePathRankers/registerPathRanker on the bundled runtime to adapt only the Basic slot.
Keep MovePath objects on the turn worker. No packet or save format changes. Standard delegates
to the native selector. Send only bounded scalar summaries from the bot client, never server
entities, raw rank reasons, names or chat. Cancel on state change and bound the wait on this bot's
worker. Do not hold the server or Swing dispatch thread for I/O. Characterize fixed paths first,
then compare the standard adapter, test fake responses, stale decisions and limits, then exercise
a loopback provider and real native move submission. No paid tests.

Baseline on the adjacent MegaMek checkout 108e1b150c passed 127 tests using Gradle offline with
RankedPathTest, BasicPathRankerTest and PrincessTest wildcard filters. TTC's four BattlefieldSupport
Java suites passed. PrincessTest.java uses a fixed Wolverine on a blank board with no dice rolls.

## Running a private deployment

Use the normal setup scenario. Standard and range modes need no provider.
For a JVM sharing a network namespace with an unauthenticated local service,
these example environment settings enable the optional provider.

```sh
export MEGAMEK_SCENARIO=setup
export TTC_PRINCESS_ENABLED=true
export TTC_PRINCESS_ENDPOINT=http://127.0.0.1:11434/v1/chat/completions
export TTC_PRINCESS_MODEL=your-installed-model
```

The endpoint must implement the [Chat Completions contract](https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create)
including max_completion_tokens, a non-streaming choices[0].message.content
string, and optional usage.prompt_tokens and usage.completion_tokens.
The prompt asks for exactly two fields, nonce and candidateId. A response such as
`{"nonce":"<copied from request>","candidateId":"c1"}` is accepted only for a
current, advertised choice. Text, code fences, additional fields, duplicate keys
and trailing JSON are rejected. Provider responses are limited to 16 KiB.

For a trusted HTTPS gateway, supply TTC_PRINCESS_KEY_FILE with an absolute
read-only secret path containing a dedicated scoped [bearer credential](https://developers.openai.com/api/reference/overview).
Compose passes the path through. Mount the file separately with a private
Compose override or secret mount. Never commit it. In containers, loopback
means the live service's network namespace. For CFAICore use a loopback
sidecar in that namespace or a trusted HTTPS gateway with a valid certificate.
Only a single administrator-configured endpoint is allowed. Redirects are off.
The browser receives the configured model label and cannot submit an endpoint
or credentials. Keep that label public. It does not verify connectivity.

**Use only on a private, access-controlled Solo deployment.** Anyone with access
to Solo setup could authorize usage of the configured account. The authorization
checkbox is consent, not authentication. Leave inference disabled on a shared
server. Invites-only deployments disable it. Hosted human seats, external
servers, player-provided keys and consumer ChatGPT authentication are outside
this slice. Each payer should control their own private gateway and set a real
quota there. No credentials are required for the offline tests.

## Runtime and limits

LiveGateway contains the adapters so Java 21 can still launch one source file.
PracticePrincess registers MovementOptimizer in the Basic slot. Standard uses
the native first path. AdvancedSelector builds one immutable Decision per
activation, with up to 12 choices, distinct endpoints first, up to 16 visible
contacts and three recent chosen destinations. Only units owned by the bot
include detailed health and ammunition. The current practice scenario has no
custom mission objectives. No names, chat, arbitrary instructions, rank reasons,
or game objects go to the provider. Unavailable token counts are reported as -1
after a response without usage. The setup profile is intentionally fixed by the
operator. Doctrine, time and usage limits are per match.

ChoiceProvider runs asynchronously. Only the native bot turn worker waits,
bounded by 100 to 5000 ms. There is one attempt per eligible decision, no retries.
Packet changes cancel stale requests. On a changed but still valid turn Princess
recomputes locally once. Native postprocessing, validation and submission stay
in MegaMek. On disconnect the bot cancels its pending request. The provider may
still bill a submitted request even if cancelled.

The server accepts 1 to 100 calls and 1024 to 250000 reserved tokens per game.
Each request reserves the UTF-8 summary byte count plus 512 for framing and
instructions, up to 8192 input units, plus 128 output tokens. These are conservative
estimates, not exact tokenizer counts or billing controls. Reservations are never
refunded. A reported overrun disables further inference for this game. Shadow
uses the same budget. Choose Standard to guarantee no inference requests.

## Three-round memory and optional command

Each human client and assisted Princess has separate in-memory TacticalMemory.
The observer uses its own client game and stores observations rather than raw
game objects. Contacts need a position and visual identification. A sensor
return alone cannot create a track. An enemy leaving sight keeps only its last
observed hex and round. Unseen movement, condition and destruction are excluded.
Loss of sight does not imply destruction. A fresh client cannot reconstruct
rounds before its connection. The SITREP dialog is independent of inference.

F and E tags are local aliases. Hex numbers use printed one-based columns
and rows. Facing runs clockwise from 0 (north). The current distribution
counts spotted enemies in equal west, center and east board thirds. Losses
are observed decreases in combined armor and structure, without attributing
a hit to a shooter. Enemy totals are omitted under double blind. Ammo is the
total of usable rounds across bins. A whole-unit support Asset may have no
conventional armor, internal or ammunition values.

The HUD retains up to 24 recent changes. The model receives at most 1600 UTF-8
bytes of recap JSON, with at most four friendly rows, six visible opponents,
four lost contacts and eight recent events. Detail is reduced first on large
boards. No extra provider call is required for the recap.

When bot.commander is true, the first eligible movement choice of each round
can request a CommandBrief. The gateway sends doctrine, recap, round, nonce
and a fixed list of intents. Return exactly two fields, for example
`{"nonce":"<copied from brief>","intent":"REGROUP"}`. The pilot receives the
validated intent with its regular candidate list for the rest of the round.
The planning call and the first pilot call share the same deadline. Both
count against the same call and token caps. If only one call fits, the pilot
takes priority. An invalid or failed command falls back to Standard for that
decision. There is no repeat command attempt that round. Shadow never executes
a model-selected path. The opposing player's HUD never receives the bot's plan.

Set TTC_TEST_MODES to COMMAND,ADVANCED,SHADOW,STANDARD to run all four
activation checks. The harness reports the serialized recap size in bytes.
The test provider handles both request types. No live model is required.

## Reproduce the tests

From the feature worktree, set MEGAMEK_RUNTIME to the extracted MegaMek
0.51.02.1 directory containing lib and data. Use a JDK supporting Java 21,
Python 3 and a local Chromium browser for the form test.

```powershell
$r = $env:MEGAMEK_RUNTIME
$out = Join-Path $env:TEMP ttc-princess-tests
javac --release 21 -proc:none -cp "$r/lib/*" -d $out live/LiveGateway.java live/tests/PrincessTest.java
Push-Location $r
try { java -D"java.awt.headless=true" -cp "$out;$r/lib/*" PrincessTest } finally { Pop-Location }
python live/tests/princess_ui.py
python live/tests/princess_smoke.py
$env:TTC_TEST_MODES = "MISSING,RATE,TIMEOUT,MALFORMED"
$env:TTC_TEST_SEEDS = "17"
python live/tests/princess_smoke.py
```

CHROME overrides the browser executable. The smoke test removes inherited
provider settings and starts its own loopback fake. It runs a fixed Wolverine
match through the first firing phase. Default Compute dice seeds are 17 and 37.
Other RNG sources and scheduling can vary. The JSON lines report mode, provider,
seed, survival, armor loss, elapsed movement phase time, usage, latency and
disagreements. Assertions compare actual server-side destination and facing
with the alternate path. These are activation checks. They do not measure
full-match victory rates, strategic strength or provider quality.
