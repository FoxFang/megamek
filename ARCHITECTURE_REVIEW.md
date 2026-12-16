# MegaMek architecture primer and engineering assessment

This review describes MegaMek commit `a872a956c5fa625d149f3345a26e2deb2d7f439e` and its sibling `mm-data` commit `3680929f7424d8e6e62102995d56d94dd77f9986`. It uses local source inspection and the recorded Windows build and test results for those commits. Findings identify observed constraints and their implications. A possible failure mode is marked as such where it was not reproduced.

For the subsequent transport, physical attack, Princess and game isolation changes, see [Game isolation and gameplay refactors](GAME_ISOLATION.md). The observations below describe the original review commit.

## 1. How the pieces fit

MegaMek is a Java desktop application with an authoritative multiplayer server. A host can run a local server and play through a client, or launch a dedicated server. The server owns the canonical match. Clients keep a local game model for the lobby, board view, previews and reports. Princess participates as a client and submits its decisions through the same game protocol.

```text
Swing phase controls / Princess
      │ declared actions
      ▼
Client / BotClient ─── packet connection ─── Server
      ▲                                      │
      │ state updates, visibility, reports   ▼
      └────────────────────────────── TWGameManager
                                         │      │
                              shared Game state  rules and phase handlers
```

Paths in the rest of this section are relative to [the Java source root](megamek/src/megamek).

| System | What it owns | Where to start |
| --- | --- | --- |
| Launcher | Desktop and command-line startup, including dedicated mode | [MegaMek](megamek/src/megamek/MegaMek.java), [DedicatedServer](megamek/src/megamek/server/DedicatedServer.java) |
| Match state | Boards, units, phases, turns, actions and events. Shared types support both server execution and client presentation. | [Game](megamek/src/megamek/common/game/Game.java), [AbstractGame](megamek/src/megamek/common/game/AbstractGame.java), [IGame](megamek/src/megamek/common/game/IGame.java) |
| Classic BattleTech engine | Packet dispatch into gameplay, phase progression, validation, resolution, state changes and reports. Specialized handlers already own some of these mechanics. | [TWGameManager](megamek/src/megamek/server/totalWarfare/TWGameManager.java), [TWPhasePreparationManager](megamek/src/megamek/server/totalWarfare/TWPhasePreparationManager.java), [TWPhaseEndManager](megamek/src/megamek/server/totalWarfare/TWPhaseEndManager.java), [TWDamageManager](megamek/src/megamek/server/totalWarfare/TWDamageManager.java) |
| Rules and calculations | Core and Total Warfare rule providers coexist with shared calculations, action classes, unit and equipment types, and server handlers. Match options and phase context select many behaviors. | [RulesManager](megamek/src/megamek/common/rules/RulesManager.java), [CoreRulesManager](megamek/src/megamek/common/rules/core/CoreRulesManager.java), [TWRulesManager](megamek/src/megamek/common/rules/totalwarfare/TWRulesManager.java), [Compute](megamek/src/megamek/common/compute/Compute.java), [WeaponAttackAction](megamek/src/megamek/common/actions/WeaponAttackAction.java) |
| Client and networking | Connection lifecycle and packet dispatch, client-side game updates, Swing presentation and server-to-client synchronization. | [Server](megamek/src/megamek/server/Server.java), [AbstractClient](megamek/src/megamek/client/AbstractClient.java), [Client](megamek/src/megamek/client/Client.java), [packet commands](megamek/src/megamek/common/net/enums/PacketCommand.java), [client UI](megamek/src/megamek/client/ui) |
| Princess | Behavior profiles, per-phase decisions, candidate path generation and scoring, firing plans and deployment. | [Princess](megamek/src/megamek/client/bot/princess/Princess.java), [Precognition](megamek/src/megamek/client/bot/princess/Precognition.java), [PathEnumerator](megamek/src/megamek/client/bot/princess/PathEnumerator.java), [FireControl](megamek/src/megamek/client/bot/princess/FireControl.java), [BehaviorSettings](megamek/src/megamek/client/bot/princess/BehaviorSettings.java) |
| Persistence | Saved games serialize match state through XStream. Unit files and scenarios have their own loaders and compatibility considerations. | [GameManagerSaveHelper](megamek/src/megamek/server/GameManagerSaveHelper.java), [Server.loadGame](megamek/src/megamek/server/Server.java#L1023), [MekFileParser](megamek/src/megamek/common/loaders/MekFileParser.java) |
| Game data and artwork | The sibling checkout supplies boards, images, unit files, scenario and universe data, fonts and random assignment tables. The build stages these inputs and generates image atlases for packaging. | [Gradle staging tasks](megamek/build.gradle#L406), [Configuration](megamek/src/megamek/common/Configuration.java), [MekSummaryCache](megamek/src/megamek/common/loaders/MekSummaryCache.java), [TilesetManager](megamek/src/megamek/client/ui/tileset/TilesetManager.java) |

Strategic BattleForce has its own [server manager](megamek/src/megamek/server/sbf/SBFGameManager.java) and [client](megamek/src/megamek/client/SBFClient.java). Alpha Strike models and automatic resolution also live in this tree. The gameplay flow traced here is Classic BattleTech. Those adjacent subsystems can have different assumptions and should be reviewed where a change crosses into them.

## 2. Design assumptions that matter when changing behavior

- **The current phase determines which actions make sense.** In movement, the client submits an entity ID and a movement path via `ENTITY_MOVE`. `TWGameManager` handles that packet in the context of the authoritative game. Phase preparation and end managers coordinate processing that must happen before or after individual turns. A movement change may affect declaration, resolution, subsequent eligibility and what clients see. [Client submission](megamek/src/megamek/client/Client.java#L1906) · [Server dispatch](megamek/src/megamek/server/totalWarfare/TWGameManager.java#L1120)
- **Client previews and server outcomes have different responsibilities.** Shared math can calculate range and to-hit, while the server applies phase, ownership, visibility and resolution rules. A preview and a resolved attack can start from different information. Compare both behaviors when working on a rule that appears incorrect in the UI. [WeaponAttackAction](megamek/src/megamek/common/actions/WeaponAttackAction.java#L342) · [Server resynchronization](megamek/src/megamek/server/totalWarfare/TWGameManager.java#L1014)
- **Several parts of the process assume shared configuration.** The rules manager and random generator are static. Configuration and unit indexing also have process-level entry points. Spawning multiple `Game` objects or creating a fresh fixture alone does not isolate all of those inputs. [Game rules selection](megamek/src/megamek/common/game/Game.java#L349) · [Compute RNG](megamek/src/megamek/common/compute/Compute.java#L400) · [Test isolation](megamek/unittests/megamek/testUtilities/TestEnvironmentIsolation.java#L79)
- **Saved state and assets form compatibility boundaries.** The save helper writes a live game object graph through a configured serializer. The asset pipeline stages a particular sibling data tree, and runtime code can resolve data by filenames and directories. A model rename, a changed unit identifier or an art path can affect existing user material as well as the current UI. The checkout's release records already provide for pinning suite inputs. [Save writer](megamek/src/megamek/server/GameManagerSaveHelper.java#L74) · [Release record contract](docs/game-suite-release-contract.md)
- **The bot plans from a changing view of the game.** Precognition updates a look-ahead cache from packets. Princess coordinates movement selection with that cache and refreshes candidate paths when needed. A gameplay or visibility change can therefore alter path selection even if no bot source is touched. [Precognition](megamek/src/megamek/client/bot/princess/Precognition.java#L407) · [Princess movement selection](megamek/src/megamek/client/bot/princess/Princess.java#L3309)

## 3. Deficiencies and review questions

### Rules selection and randomness are process-wide

`Game.rulesManager` is a public static field. An instance method replaces it based on the selected rules system and updates rules configuration. `Compute` also holds a static RNG with a setter. This constrains independent simulation and test runs in the same process. In particular, two Game instances configured with different rules cannot each own a distinct value of that static field. This inspection did not reproduce a supported multiplayer session choosing the wrong rules. Before acting, establish which simultaneous matches, bot simulations or test cases are expected to be isolated. [Game field and initialization](megamek/src/megamek/common/game/Game.java#L133) · [RNG setters](megamek/src/megamek/common/compute/Compute.java#L400)

### Phase orchestration and gameplay resolution share a large change surface

`TWGameManager` is 33,035 physical lines at this commit. It dispatches packets, sends current state, manages phases and handles many rule outcomes. The existing phase, damage and other narrow handlers show that there are already useful boundaries. The high-risk cases are mechanics whose effects span mutation, reports, visibility and phase transitions, where moving or changing one operation can alter ordering. A focused behavior trace and its tests are more informative for a proposed change than size alone. [Packet dispatch](megamek/src/megamek/server/totalWarfare/TWGameManager.java#L1120) · [Phase end](megamek/src/megamek/server/totalWarfare/TWPhaseEndManager.java)

### The normal suite leaves important interaction paths less exercised

The clean run passed 19,921 cases and skipped 9. The full-game `BasicGameTest` is gated by `ENABLE_TW_TESTS`, and the standard task excludes the `on-demand` tag. The skipped set also includes GUI, line-of-sight and aerospace cases. JaCoCo measured 47.1% line and 33.2% branch coverage across the module. For `TWGameManager` those figures were 26.2% and 21.4%, and for `Princess` they were 27.8% and 22.7%. These figures measure execution in this run and cannot establish tabletop fidelity or identify which unexecuted paths matter most. A future diagnosis should first identify the user workflow, relevant option combination and existing regression tests. [Full-game test gate](megamek/unittests/megamek/client/BasicGameTest.java#L65) · [Default test configuration](megamek/build.gradle#L830)

### Client event dispatch and bot planning have distinct timing boundaries

`AbstractClient` schedules incoming packet handling on Swing's event dispatch thread. Princess also reads a cache maintained by Precognition and uses per-unit path locks during selection. The key risks to investigate are response latency under heavy client updates, agreement between current visibility and ranked paths, and lifecycle transitions that pause or rebuild the path cache. Threading and cache boundaries are verified in source. A reproducible stall or stale decision was not established in this review. [Client callback](megamek/src/megamek/client/AbstractClient.java#L695) · [Princess path selection](megamek/src/megamek/client/bot/princess/Princess.java#L4162)

### Save compatibility depends on model shape and conversion behavior

The server writes and reads game state using XStream. Upstream already records a concrete constraint in `VictoryPointLevel`: keeping record values serializable and restorable requires a custom converter. Existing round-trip tests protect specific cases, such as artillery in flight. Model changes that alter persisted fields, types or collections warrant coverage with saves spanning versions and mid-phase states. Cross-version compatibility was not measured in this review. [Load implementation](megamek/src/megamek/server/Server.java#L1023) · [VictoryPointLevel](megamek/src/megamek/server/victory/VictoryPointLevel.java#L42) · [Artillery save regression test](megamek/unittests/megamek/common/weapons/handlers/artillery/ArtilleryInFlightSaveGameTest.java)

### Clean-build feedback is expensive, with known upgrade friction

The first clean Windows build took 24 minutes 27 seconds. Its task graph includes data staging, image atlas generation, packaging, Checkstyle, tests and coverage. That duration is a measurement of the whole baseline run on this machine. It does not establish typical incremental build time. Gradle 9.9.0 reported `Task.getAnt()` in the packaging script and Launch4j's `Configuration.setVisible(boolean)` call, scheduled for removal in Gradle 10 and 11 respectively. javac reported 11 application and 5 test removal warnings, including `Object.finalize()` and deprecated internal APIs. Log4j also reported four appender buffer configuration warnings. These were warnings on this run and did not prevent build completion. [Packaging script](megamek/build.gradle#L604)

## 4. Baseline and reproduction

| Item | Recorded value |
| --- | --- |
| Application | `a872a956c5fa625d149f3345a26e2deb2d7f439e` |
| Data | `3680929f7424d8e6e62102995d56d94dd77f9986` |
| Git | Full-history checkout. Local main tracks `origin/main` on FoxFang's fork. The official repo is `upstream`. |
| Toolchain | Windows 11 amd64, Temurin 21.0.13.1+2, Gradle wrapper 9.9.0, IntelliJ IDEA 2026.3.1 |
| Repositories | Maven Central for project libraries, Gradle Plugin Portal for plugins, and official `mm-data` as a sibling composite build |
| Build | Exit code 0. Packaging, both Checkstyle tasks, default JUnit and JaCoCo completed. |
| Tests | 1,204 suites, 19,930 cases, 19,921 passed, 9 skipped, 0 failed or errored |
| Dependency resolution | Runtime and test runtime graphs resolved. No missing modules were observed. |

With the two pinned checkouts as siblings, point `JAVA_HOME` and IntelliJ's Gradle JVM at JDK 21 and open the MegaMek root as a Gradle project. From that root:

```powershell
.\gradlew.bat --version
.\gradlew.bat clean build --continue --warning-mode all --console=plain
```

Baseline logs and the per-test outcome list are in the local sibling directory `../megamek-baseline`. The build generates the [JUnit report](megamek/build/reports/tests/test/index.html), [JaCoCo report](megamek/build/reports/jacoco/test/html/index.html) and distribution archive under `megamek/build`. This review reused the recorded clean run and did not rerun the build.

## 5. Licensing boundaries

Current source and build scripts are GPLv3. The full asset license and `mm-data/LICENSE` specify CC BY-NC-SA 4.0 for game data and assets. One paragraph in the root licensing summary omits ShareAlike, while the full license, overview and contribution terms include it. Preserve notices and attribution, account for ShareAlike when sharing adaptations, and review the project's third-party trademark notices. Fonts with their own OFL notices and third-party runtime libraries retain their individual terms. The earlier baseline includes the resolved Maven dependency license inventory. Artifact notices and the actual distribution contents still need to be checked for any release. [Root licensing summary](LICENSE) · [Code license](LICENSE.code) · [Asset license](LICENSE.assets)

For review, the central questions are which gameplay workflow should drive the first investigation, which compatibility promises matter for that workflow, and what evidence would show a behavior change. The findings above give starting points for that decision.
