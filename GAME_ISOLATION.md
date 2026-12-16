# Game isolation and gameplay refactors

This update applies to the local MegaMek engine fork. It keeps the existing packet formats, move-step types and TTC gateway calls. The separate TTC runtime needs an engine rebuild or an explicit classpath override to use this code.

## Transport and movement

The position index now prunes stale entity IDs through the iterator that owns the traversal. A valid occupant remains visible even if several stale IDs share its hex.

Swing, MoveStep and the authoritative LOAD handler share `TransportEligibility`. They check the projected position, board, elevation, passenger availability, crane requirements, towing and bay reservations. The picker excludes reserved passengers. An explicit order may name a reserved passenger and must fail if that passenger is no longer eligible. An older order without an ID may still use the first eligible passenger.

`TransportMovementHandler` resolves LOAD, MOUNT, UNLOAD, PICKUP_CARGO and DROP_CARGO. The path loop retains control over stopping, step ordering and subsequent unloading turns. Crane operations and recovery retain their separate handling.

## Physical attacks and Princess

Six direct building-hit paths share the same hit, building and infantry report sequence. Building damage reports carry the attacker ID. Infantry reports keep their own subjects. Misses and absorbed damage can use the building-only helper without adding a direct-hit report or extra infantry damage.

`Princess.movementDecisionPolicy()` supplies the default decision policy for ranked movement and deployment paths. The ranker still chooses the preferred path. A custom policy can select another candidate by identity or defer with null. The list is read-only, but its path objects are mutable and implementations must leave them intact. The policy runs synchronously. Keep blocking I/O outside it. Path generation, deployment filtering and post-processing remain in Princess.

## Running independent simulations

Set up one Game per simulation. Prepare shared equipment data before starting workers. Set the rules option before attaching a manager so a later options refresh selects the same system. Seed the game once, then enter its context on each worker that calls engine code.

```java
static List<Integer> sample(String system, long seed) {
    Game game = new Game();
    game.getOptions().getOption(OptionsConstants.RULES_SYSTEM).setValue(system);
    game.refreshRulesFromOptions();
    game.setRandomSeed(seed);
    return game.callInContext(() -> List.of(Compute.d6(2), Compute.randomInt(100)));
}

try (var workers = Executors.newFixedThreadPool(2)) {
    var core = workers.submit(() -> sample(OptionsConstants.RULES_CORE, 31L));
    var tw = workers.submit(() -> sample(OptionsConstants.RULES_TW, 92L));
    System.out.println(core.get());
    System.out.println(tw.get());
}
```

Use `runInContext` for operations without a return value. Both entry points restore the previous thread context on normal return or exception. Executor submissions and child threads need their own entry. Never mutate the same Game concurrently. Server packet and phase processing, client packets, bot turns and Princess precognition enter the appropriate game context automatically.

### Compatibility

- Use `game.getRulesManager()` for the owning game, `Game.rulesFor(game)` for potentially detached objects and `Game.rules()` for helpers within a scope. The public `Game.rulesManager` field remains a fallback for legacy unbound calls. Initializing one game no longer rewrites this field. Callers that previously created a disposable game to switch another game's rules must configure the intended game.
- `initializeRulesManager` changes the live manager. `refreshRulesFromOptions` reconstructs it from the game options, including walk-on deployment. Alternate ammo BV is calculated by `getBV(entity)` using the owner or active context. `getBaseBV()` remains the catalog value. Legacy bulk BV update methods remain callable as no-ops.
- `Compute.setRNG` outside a scope configures the fallback stream. In a scope it replaces only that game's generator. A pinned source survives lobby RNG changes. Rules and generator instances are transient. Saved games retain their options. Exact RNG continuation after reloading requires external state management.
- Repeatability covers scoped Compute draws, shuffling and game-owned random selection with the same inputs, seed and call order. It does not guarantee identical network matches, timing-dependent bot choices, external model replies, random map generation or the separate auto-resolve engine. Server singletons, resource configuration and equipment indexes still exist at process scope.

## Regression checks

Run `./gradlew :megamek:test` or `.\gradlew.bat :megamek:test` on Windows. The normal task excludes opt-in scenarios. Key tests include `TransportEligibilityTest`, `TransportMovementHandlerTest`, `PhysicalBuildingHitTest`, `MovementDecisionPolicyTest` and `GameIsolationTest`. The isolation tests compare parallel draws against serial replays, check nested failure cleanup on a reused worker and exercise different rules against a shared equipment catalog. Existing rules-dependent fixtures now configure the game they exercise.

For TTC integration, the hosted `live/tests/bfs_movement_smoke.py` transport cases are `adjacent`, `vtol`, `embarked` and `asset`. During local verification the engine classes in `megamek/build/classes/java/main` precede the packaged libraries on the Java classpath. This leaves the installed runtime unchanged.

### Local verification on 2026-12-16

- Pass 1 ran 29 focused tests successfully.
- Pass 2 ran 201 focused tests successfully.
- The final standard Gradle suite reported 19,944 cases, 19,935 passed, 9 skipped and zero failures or errors. These counts include the focused suites.
- The four hosted TTC transport cases passed. Two more hosted checks verified interrupted movement on a mine detonation and same-phase on-board artillery. No manual Swing playthrough or remote deployment was performed.
