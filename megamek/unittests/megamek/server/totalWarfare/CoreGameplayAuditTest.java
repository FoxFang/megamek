package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import megamek.common.CriticalSlot;
import megamek.common.LosEffects;
import megamek.common.MMRandom;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeSideTable;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.Engine;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.MiscType;
import megamek.common.equipment.Mounted;
import megamek.common.game.Game;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.marshalling.PacketMarshaller;
import megamek.common.net.marshalling.PacketMarshallerFactory;
import megamek.common.net.packets.Packet;
import megamek.common.options.OptionsConstants;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.common.util.SerializationHelper;
import megamek.server.GameManagerPacketHelper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** CAT37101 audit. H09 and R03 use the intentional TTC tie-breaking rules. */
class CoreGameplayAuditTest {
    private static final int LT = Mek.LOC_LEFT_TORSO;
    private static final int RT = Mek.LOC_RIGHT_TORSO;

    // Stop at the explosion dispatch boundary so transfer and pilot dice cannot mask the selected bin.
    private static class Recorder extends TWGameManager {
        @Override
        public void send(megamek.common.net.packets.Packet packet) {
            // The fixture has no connected clients.
        }

        final List<Integer> fallTargets = new ArrayList<>();

        @Override
        Vector<Report> doEntityFall(Entity unit, Coords pos, int height, int facing,
              megamek.common.rolls.PilotingRollData roll, boolean basement, boolean cliff) {
            fallTargets.add(roll.getValue());
            return new Vector<>();
        }

        final List<Integer> exploded = new ArrayList<>();

        @Override
        public Vector<Report> explodeEquipment(Entity entity, int location, Mounted<?> bin) {
            exploded.add(location);
            return new Vector<>();
        }
    }

    private static class Dice extends MMRandom {
        final List<Integer> faces = new ArrayList<>();
        final List<Integer> used = new ArrayList<>();

        void total(int roll) {
            faces.add(roll / 2);
            faces.add(roll - roll / 2);
        }

        @Override
        public int randomInt(int max) {
            assertEquals(6, max);
            assertFalse(faces.isEmpty(), "Unexpected roll after " + used);
            int face = faces.removeFirst();
            used.add(face);
            return face - 1;
        }

        @Override
        public float randomFloat() {
            throw new AssertionError("Unexpected random float");
        }
    }

    private final Recorder manager = new Recorder();
    private final Game game = manager.getGame();
    private final Dice dice = new Dice();
    private final BipedMek mek = new BipedMek();

    @BeforeAll
    static void equipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game.initializeRulesManager(OptionsConstants.RULES_CORE);
        game.setBoard(Board.createEmptyBoard(5, 5));
        game.addPlayer(0, new Player(0, "Controller"));
        mek.setOwner(game.getPlayer(0));
        mek.setId(1);
        mek.setWeight(50);
        mek.setEngine(new Engine(250, Engine.NORMAL_ENGINE, 0));
        mek.setOriginalWalkMP(5);
        mek.addGyro();
        mek.addEngineCrits();
        mek.autoSetInternal();
        mek.initializeArmor(9, LT);
        mek.initializeArmor(12, RT);
        mek.setPosition(new Coords(2, 2));
        mek.setDeployed(true);
        mek.getCrew().setPiloting(5, 0);
        mek.getCrew().setGunnery(4, 0);
        game.addEntity(mek);
        game.setPhase(GamePhase.END);
        game.setRandomSource(dice);
        game.runInContext(() -> assertInstanceOf(CoreRulesManager.class, Game.rules()));
        System.out.println("Engine " + Game.class.getProtectionDomain().getCodeSource().getLocation());
    }

    private void heat(int level, int shutdown, int ammo) {
        mek.addEngineSinks(10, MiscType.F_HEAT_SINK);
        mek.heat = level + mek.getHeatCapacityWithWater();
        dice.total(shutdown);
        dice.total(ammo);
        game.runInContext(() -> new HeatResolver(manager).resolveHeat());
        System.out.println("Shutdown then ammo " + dice.used + ", dispatched " + manager.exploded);
        assertEquals(level, mek.heat);
        assertTrue(dice.faces.isEmpty(), "Unused dice " + dice.faces);
    }

    @ParameterizedTest
    @CsvSource({"false,0,LT", "true,0,LT", "false,3,RT", "true,3,RT"})
    void h09SeededTie(boolean reverse, long seed, String expected) throws Exception {
        game.setRoundCount(1);
        game.setRandomSeed(seed);
        game.setRandomSource(dice); // Only shutdown and avoidance consume combat dice.
        for (int location : reverse ? new int[]{RT, LT} : new int[]{LT, RT}) {
            mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), location).setShotsLeft(3);
        }
        heat(19, 12, 3);
        assertEquals(List.of(expected.equals("LT") ? LT : RT), manager.exploded);
    }

    @ParameterizedTest
    @CsvSource({"0,LT", "3,RT"})
    void extremeHeatTieAfterRestore(long seed, String expected) throws Exception {
        game.setRoundCount(1);
        game.setRandomSeed(seed);
        game.getPlanetaryConditions().setCoreTemperature(
              megamek.common.planetaryConditions.PlanetaryConditions.CoreTemperature.HEAT_1);
        mek.addEngineSinks(10, MiscType.F_HEAT_SINK);
        for (int location : new int[]{LT, RT}) {
            mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), location).setShotsLeft(3);
        }
        mek.heat = 17 + mek.getHeatCapacityWithWater();
        String xml = SerializationHelper.getSaveGameXStream().toXML(game);
        var restored = (Game) SerializationHelper.getLoadSaveGameXStream().fromXML(xml);
        var second = new Recorder();
        second.setGame(restored);
        for (var active : List.of(manager, second)) {
            var current = active.getGame();
            current.initializeRulesManager(OptionsConstants.RULES_CORE);
            var draws = new Dice();
            current.setRandomSource(draws);
            draws.total(12);
            draws.total(4); // Passes ordinary 4, fails Heat 1 at 5.
            current.runInContext(() -> new HeatResolver(active).resolveHeat());
            assertEquals(19, current.getEntity(1).heat);
            assertEquals(List.of(expected.equals("LT") ? LT : RT), active.exploded);
            assertTrue(draws.faces.isEmpty());
        }
    }

    @Test
    void reciprocalSmokeExpiryOnTwoClients() throws Exception {
        var defender = addDefender(2, new Coords(4, 2));
        game.setRandomSeed(42);
        game.setRoundCount(1);
        var packet = new GameManagerPacketHelper(manager).createCurrentRoundNumberPacket();
        class Observer extends megamek.client.Client {
            Observer() throws Exception {
                super("Observer", "localhost", 1234);
                getGame().setBoard(Board.createEmptyBoard(5, 5));
                getGame().initializeRulesManager(OptionsConstants.RULES_CORE);
                handlePacket(packet);
            }
        }
        var path = split(game, mek, defender);
        assertEquals(1, path.size());
        var reference = MMRandom.seeded(42);
        for (Game view : List.of(game, new Observer().getGame(), new Observer().getGame())) {
            var a = new BipedMek();
            var b = new BipedMek();
            a.setId(1);
            b.setId(2);
            a.setGame(view);
            b.setGame(view);
            a.setPosition(mek.getPosition());
            b.setPosition(defender.getPosition());
            var smoke = view.getBoard().getHex(path.getFirst());
            int type = megamek.common.units.Terrains.SMOKE;
            smoke.addTerrain(new megamek.common.units.Terrain(type, 1));
            for (int expected : List.of(1, 0)) {
                for (int preview = 0; preview < 4; preview++) {
                    assertEquals(path, split(view, a, b));
                    assertEquals(path, split(view, b, a));
                    assertEquals(expected, LosEffects.calculateLOS(view, a, b).getLightSmoke());
                }
                smoke.removeTerrain(type);
            }
        }
        assertEquals(reference.randomInt(10000), game.getRandomSource().randomInt(10000));
    }

    @Test
    void h09OnlyEligibleBinsParticipate() throws Exception {
        var slots = new ArrayList<CriticalSlot>();
        for (int shots : List.of(3, 3, 3, 2, 0, 5, 6, 7)) {
            var bin = mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT);
            bin.setShotsLeft(shots);
            slots.add(new CriticalSlot(bin));
        }
        slots.get(5).setHit(true);
        slots.get(6).getMount().setDestroyed(true);
        slots.get(7).getMount().setMissing(true);
        var heatRules = game.getRulesManager().getRulesHeat();
        var outcomes = new java.util.HashSet<Integer>();
        for (int seed = 0; seed < 64; seed++) {
            game.setRandomSeed(seed);
            var pick = heatRules.explodeAmmo(slots);
            outcomes.add(slots.indexOf(pick));
            game.setRandomSeed(seed);
            assertTrue(pick == heatRules.explodeAmmo(slots));
        }
        assertEquals(java.util.Set.of(0, 1, 2), outcomes);
        slots.subList(0, 4).clear();
        assertEquals(null, heatRules.explodeAmmo(slots));
    }

    @ParameterizedTest
    @CsvSource({"19,6,4", "22,8,4", "23,8,6", "26,10,6", "28,10,8"})
    void h06Avoidance(int level, int shutdown, int ammo) throws Exception {
        mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT).setShotsLeft(3);
        heat(level, shutdown, ammo);
        assertFalse(mek.isShutDown());
        assertTrue(manager.exploded.isEmpty());
    }

    @Test
    void g04Batches() {
        for (var row : new int[][]{{18,10,2,2,2,2,2,2,2,2,1,1}, {14,5,3,3,3,3,2}}) {
            for (int large : List.of(0, 1)) {
                int[] remaining = new int[2];
                remaining[large] = row[0];
                remaining[1-large] = row[1];
                var rules = game.getRulesManager().getRulesGame();
                for (int i = 2; i < row.length; i++) {
                    int min = remaining[1-large];
                    assertEquals(row[i], rules.getInitiativeOrder(remaining, large, min, false));
                    assertEquals(1, rules.getInitiativeOrder(remaining, 1-large, min, false));
                    remaining[large] -= row[i];
                    remaining[1-large]--;
                }
                assertArrayEquals(new int[2], remaining);
            }
        }
    }

    @Test
    void r13AimGate() {
        game.runInContext(() -> {
            for (int face = 1; face <= 6; face++) {
                dice.faces.add(face);
                assertEquals(face >= 4, Game.rules().getRulesTarget().checkAimedLocation());
            }
        });
    }

    @Test
    void p07Charge() {
        mek.setWeight(45);
        var defender = new BipedMek();
        defender.setWeight(55);
        game.runInContext(() -> {
            var rules = Game.rules().getRulesPhysical();
            assertEquals(27, rules.getChargeDamage(mek, defender, false, 0, 5));
            assertEquals(18, rules.getChargeDamage(mek, defender, false, 0, 4));
            assertEquals(6, rules.getChargeDamageTakenBy(mek, 55, false, 5));
        });
    }

    @Test
    void r06TargetMovement() {
        for (int distance = 0; distance <= 26; distance++) {
            int modifier = distance < 3 ? 0 : distance < 5 ? 1 : distance < 7 ? 2 :
                  distance < 10 ? 3 : distance < 18 ? 4 : distance < 25 ? 5 : 6;
            assertEquals(modifier, Compute.getTargetMovementModifier(distance, false, false, game).getValue());
            if (distance > 0) {
                assertEquals(modifier + 1, Compute.getTargetMovementModifier(distance, true, false, game).getValue());
            }
        }
    }

    @Test
    void r17Clusters() {
        // Independent p. 264 vectors supplied with the audit.
        int[] sizes={2,3,4,5,6,7,9,10,12,15,20,30,40};
    int[][] hits={
      {1,1,1,1,2,2,3,3,4,5,6,10,12},
      {1,1,2,2,2,2,3,3,4,5,6,10,12},
      {1,1,2,2,3,3,4,4,5,6,9,12,18},
      {1,2,2,3,3,4,5,6,8,9,12,18,24},
      {1,2,2,3,4,4,5,6,8,9,12,18,24},
      {1,2,3,3,4,4,5,6,8,9,12,18,24},
      {2,2,3,3,4,4,5,6,8,9,12,18,24},
      {2,2,3,4,5,6,7,8,10,12,16,24,32},
      {2,3,3,4,5,6,7,8,10,12,16,24,32},
      {2,3,4,5,6,7,9,10,12,15,20,30,40},
      {2,3,4,5,6,7,9,10,12,15,20,30,40}};
        game.runInContext(() -> {
            for (int j = 0; j < sizes.length; j++) {
                int size = sizes[j];
                for (int roll = 2; roll <= 12; roll++) {
                    dice.total(roll);
                    int expected = hits[roll - 2][j];
                    assertEquals(expected, Compute.calculateClusterHitTableAmount(roll, size));
                    assertEquals(expected, Compute.missilesHit(size, 0, false, false, false));
                }
                dice.total(2);
                assertEquals(hits[0][j], Compute.missilesHit(size, -1, false, false, false));
                dice.total(2);
                assertEquals(0, Compute.missilesHit(size, -1, false, false, true));
                dice.total(12);
                assertEquals(size, Compute.missilesHit(size, 1, false, false, false));
            }
        });
        assertTrue(dice.faces.isEmpty());
    }

    @Test
    void r16AndP04Locations() {
        int[] sides = {ToHitData.SIDE_FRONT, ToHitData.SIDE_REAR, ToHitData.SIDE_LEFT, ToHitData.SIDE_RIGHT};
        String[] normal = {"CT RA RA RL RT CT LT LL LA LA HD", "CT RA RA RL RT CT LT LL LA LA HD",
              "LT LL LA LA LL LT CT RT RA RL HD", "RT RL RA RA RL RT CT LT LA LL HD"};
        String[] punches = {"RA RT CT LT LA HD", "RA RT CT LT LA HD", "LT LT CT LA LA HD", "RT RT CT RA RA HD"};
        game.runInContext(() -> {
            for (int i = 0; i < sides.length; i++) {
                for (int n = 2; n <= 12; n++) {
                    dice.total(n);
                    var hit = mek.rollHitLocation(ToHitData.HIT_NORMAL, sides[i]);
                    assertEquals(normal[i].split(" ")[n - 2], mek.getLocationAbbr(hit.getLocation()));
                    assertEquals(i == 1, hit.isRear());
                    assertEquals(n == 2, (hit.getEffect() & megamek.common.HitData.EFFECT_CRITICAL) != 0);
                }
                for (int n = 1; n <= 6; n++) {
                    dice.faces.add(n);
                    var punch = mek.rollHitLocation(ToHitData.HIT_PUNCH, sides[i]);
                    assertEquals(punches[i].split(" ")[n - 1], mek.getLocationAbbr(punch.getLocation()));
                    dice.faces.add(n);
                    var kick = mek.rollHitLocation(ToHitData.HIT_KICK, sides[i]);
                    assertEquals(i == 2 || (i < 2 && n > 3) ? Mek.LOC_LEFT_LEG : Mek.LOC_RIGHT_LEG, kick.getLocation());
                    assertEquals(i == 1, kick.isRear());
                }
            }
        });
        assertTrue(dice.faces.isEmpty());
    }

    @Test
    void h05AndH11HeatScale() {
        game.runInContext(() -> {
            for (int h = 0; h < 30; h++) {
                mek.heat = h;
                assertEquals(h / 5, mek.getHeatMPReduction());
                assertEquals(h < 8 ? 0 : h < 13 ? 1 : h < 17 ? 2 : h < 24 ? 3 : 4, mek.getHeatFiringModifier());
                var result = Game.rules().getRulesHeat().checkLifeSupportHeat(h, false, false, false);
                assertEquals(h < 10 ? 0 : h < 20 ? 1 : 2, result == null ? 0 : result.damageAmount());
            }
        });
    }

    @Test
    void s12Consciousness() {
        game.runInContext(() -> {
            var pilot = Game.rules().getRulesPilot();
            for (int hit = 1; hit <= 2; hit++) {
                mek.getCrew().setHits(hit, 0);
                pilot.pilotHits(mek, hit, 1, 0, false, GamePhase.FIRING);
                assertTrue(mek.getCrew().hasPendingConRolls());
            }
            dice.total(5);
            pilot.rollConRolls(mek, false);
            assertFalse(mek.getCrew().hasPendingConRolls());
            assertFalse(mek.getCrew().isUnconscious());
            assertTrue(dice.faces.isEmpty());
            for (int hit = 1; hit <= 2; hit++) {
                mek.getCrew().setHits(hit, 0);
                dice.total(hit == 1 ? 3 : 5);
                pilot.pilotHits(mek, hit, 1, 0, false, GamePhase.MOVEMENT);
                assertTrue(dice.faces.isEmpty());
                assertFalse(mek.getCrew().isUnconscious());
            }
        });
    }

    @Test
    void s09AndS13Tables() {
        var rules = game.getRulesManager();
        assertEquals(2, rules.getRulesPSR().reduceFallDamageIntoWater(0, 1, 0, 45).waterDamage());
        assertEquals(12, rules.getRulesPSR().reduceFallDamageIntoWater(0, 2, 4, 45).waterDamage());
        int[] targets = {3, 5, 7, 10, 11};
        for (int i = 0; i < targets.length; i++) {
            assertEquals(targets[i], rules.getRulesCharts().escalatingFailure(i + 1));
        }
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void s02ThreeChecks(boolean failFirst) {
        game.runInContext(() -> {
            game.setPhase(GamePhase.FIRING);
            int ct = Mek.LOC_CENTER_TORSO;
            int leg = Mek.LOC_LEFT_LEG;
            assertEquals(Mek.SYSTEM_GYRO, mek.getCritical(ct, 3).getIndex());
            manager.applyCriticalHit(mek, ct, mek.getCritical(ct, 3), true, 0, false);
            manager.applyCriticalHit(mek, leg, mek.getCritical(leg, 0), true, 0, false);
            mek.damageThisPhase = 20;
            manager.checkForPSRFromDamage();
            if (failFirst) {
                dice.total(8);
                dice.faces.add(2); // Facing for the single resulting fall.
            } else {
                for (int n = 0; n < 3; n++) {
                    dice.total(9);
                }
            }
            var reports = manager.resolvePilotingRolls(mek);
            reports.stream().filter(r -> r.messageId == 2299).forEach(r -> System.out.println(r.text()));
            assertEquals(failFirst ? 1 : 3, reports.stream().filter(r -> r.messageId == 2299).count());
            assertTrue(dice.faces.isEmpty());
            assertEquals(failFirst ? List.of(9) : List.of(), manager.fallTargets);
        });
    }

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void d03RearTransfer(boolean armFirst) {
        game.runInContext(() -> {
            game.setPhase(GamePhase.FIRING);
            int ct = Mek.LOC_CENTER_TORSO;
            mek.initializeRearArmor(14, ct);
            mek.initializeRearArmor(4, LT);
            mek.initializeArmor(12, Mek.LOC_LEFT_ARM);
            Runnable arm = () -> manager.damageEntity(mek, new megamek.common.HitData(Mek.LOC_LEFT_ARM, true), 10);
            if (armFirst) {
                arm.run();
            }
            dice.total(2); // No additional critical damage.
            manager.damageEntity(mek, new megamek.common.HitData(LT, true), 4 + mek.getInternal(LT));
            assertTrue(mek.getInternal(Mek.LOC_LEFT_ARM) <= 0);
            if (!armFirst) {
                arm.run();
            }
            assertEquals(armFirst ? 14 : 4, mek.getArmor(ct, true));
        });
    }

    private BipedMek addDefender(int id, Coords pos) {
        var defender = new BipedMek();
        if (game.getPlayer(1) == null) {
            game.addPlayer(1, new Player(1, "Defender"));
        }
        defender.setOwner(game.getPlayer(1));
        defender.setId(id);
        defender.setDeployed(true);
        defender.setPosition(pos);
        game.addEntity(defender);
        return defender;
    }

    private static List<Coords> split(Game game, Entity a, Entity b) {
        return LosEffects.calculateLOS(game, a, b).getSelectedSplitHexes();
    }

    @Test
    void r03StableReciprocalAndRoundScoped() {
        var defender = addDefender(2, new Coords(4, 2));
        var other = addDefender(3, defender.getPosition());
        var woods = new Coords(3, 1);
        var clear = new Coords(3, 2);
        game.getBoard().getHex(woods).addTerrain(new megamek.common.units.Terrain(
              megamek.common.units.Terrains.WOODS, 1));
        game.getBoard().getHex(woods).addTerrain(new megamek.common.units.Terrain(
              megamek.common.units.Terrains.FOLIAGE_ELEV, 2));
        var seen = new java.util.HashSet<Coords>();
        boolean independent = false;
        game.setRandomSeed(42);
        var reference = MMRandom.seeded(42);
        for (int round = 1; round <= 32; round++) {
            game.setRoundCount(round);
            var path = split(game, mek, defender);
            assertEquals(1, path.size());
            seen.add(path.getFirst());
            assertEquals(path, split(game, defender, mek));
            independent |= !path.equals(split(game, mek, other));
            assertEquals(path, split(game, mek, defender));
            assertEquals(defender.sideTable(path.getLast()), ComputeSideTable.sideTable(mek, defender));
            assertEquals(mek.sideTable(path.getFirst()), ComputeSideTable.sideTable(defender, mek));
        }
        assertEquals(java.util.Set.of(woods, clear), seen);
        assertTrue(independent);
        assertEquals(reference.randomInt(100000), game.getRandomSource().randomInt(100000));
    }

    @Test
    void r03IllegalPathsNeverWin() {
        mek.setPosition(new Coords(2, 0));
        var defender = addDefender(2, new Coords(4, 0));
        for (int seed = 0; seed < 16; seed++) {
            game.setRandomSeed(seed);
            assertEquals(List.of(new Coords(3, 0)), split(game, mek, defender));
        }
        mek.setPosition(new Coords(2, 2));
        defender.setPosition(new Coords(4, 2));
        game.getBoard().getHex(new Coords(3, 1)).setLevel(5);
        for (int seed = 0; seed < 16; seed++) {
            game.setRandomSeed(seed);
            assertEquals(List.of(new Coords(3, 2)), split(game, mek, defender));
        }
        game.getBoard().getHex(new Coords(3, 2)).setLevel(5);
        assertFalse(LosEffects.calculateLOS(game, mek, defender).canSee());
    }

    @Test
    void r03WholePathAcrossAllSixBearings() {
        game.setBoard(Board.createEmptyBoard(21, 21));
        var origin = new Coords(10, 10);
        mek.setPosition(origin);
        var target = addDefender(2, new Coords(14, 10));
        game.setRandomSeed(9876);
        for (int bearing = 0; bearing < 6; bearing++) {
            target.setPosition(origin.translated(bearing, 2).translated((bearing + 1) % 6, 2));
            var cells = Coords.intervening(origin, target.getPosition(), true);
            var paths = java.util.Set.of(List.of(cells.get(1), cells.get(4)), List.of(cells.get(2), cells.get(5)));
            var seen = new java.util.HashSet<List<Coords>>();
            for (int round = 1; round <= 24; round++) {
                game.setRoundCount(round);
                var forward = split(game, mek, target);
                seen.add(forward);
                assertEquals(forward.reversed(), split(game, target, mek));
                for (int facing = 0; facing < 6; facing++) {
                    target.setFacing(facing);
                    assertEquals(target.sideTable(forward.getLast()), ComputeSideTable.sideTable(mek, target));
                }
            }
            assertEquals(paths, seen);
        }
    }

    @Test
    void r03RoundPacketAndSaveReplay() throws Exception {
        var target = addDefender(2, new Coords(4, 2));
        game.setRoundCount(7);
        game.setRandomSeed(919);
        var sender = new GameManagerPacketHelper(manager);
        var packet = sender.createCurrentRoundNumberPacket();
        class Receiver extends megamek.client.Client {
            Receiver() {
                super("Round replay", "localhost", 1234);
            }

            void receive(Packet sent) throws Exception {
                var codec = PacketMarshallerFactory.getInstance()
                      .getMarshaller(PacketMarshaller.NATIVE_SERIALIZATION_MARSHALING);
                var wire = new java.io.ByteArrayOutputStream();
                codec.marshall(sent, wire);
                handlePacket(codec.unmarshall(new java.io.ByteArrayInputStream(wire.toByteArray())));
            }
        }
        var receiver = new Receiver();
        Game client = receiver.getGame();
        client.setBoard(Board.createEmptyBoard(5, 5));
        client.initializeRulesManager(OptionsConstants.RULES_CORE);
        receiver.receive(packet);
        assertEquals(7, client.getRoundCount());
        assertEquals(game.currentLosSeed(), client.currentLosSeed());
        assertEquals(packet.getObject(1), sender.createCurrentRoundNumberPacket().getObject(1));
        var remoteAttacker = new BipedMek();
        remoteAttacker.setGame(client);
        remoteAttacker.setId(1);
        remoteAttacker.setPosition(mek.getPosition());
        var remoteTarget = new BipedMek();
        remoteTarget.setGame(client);
        remoteTarget.setId(2);
        remoteTarget.setPosition(target.getPosition());
        assertEquals(split(game, mek, target), split(client, remoteAttacker, remoteTarget));
        receiver.receive(new Packet(PacketCommand.ROUND_UPDATE, 7));
        assertEquals(null, client.currentLosSeed());
        String xml = SerializationHelper.getSaveGameXStream().toXML(game);
        Game restored = (Game) SerializationHelper.getLoadSaveGameXStream().fromXML(xml);
        restored.initializeRulesManager(OptionsConstants.RULES_CORE);
        assertEquals(game.currentLosSeed(), restored.currentLosSeed());
        assertEquals(split(game, mek, target), split(restored, restored.getEntity(1), restored.getEntity(2)));
        for (int round = 7; round < 24; round++) {
            game.setRoundCount(round);
            restored.setRoundCount(round);
            var update = sender.createCurrentRoundNumberPacket();
            receiver.receive(update);
            assertEquals(round, client.getRoundCount());
            assertEquals(split(game, mek, target), split(client, remoteTarget, remoteAttacker));
            assertEquals(game.selectHeatBin(1, 3), restored.selectHeatBin(1, 3));
            assertEquals(game.currentLosSeed(), restored.currentLosSeed());
        }
        game.initializeRulesManager(OptionsConstants.RULES_TW);
        assertEquals(1, sender.createCurrentRoundNumberPacket().data().length);
    }

    @ParameterizedTest
    @CsvSource({"5,0,0", "6,1,0", "9,4,0", "12,4,3"})
    void d02LimbTransfer(int damage, int lost, int transfer) {
        game.runInContext(() -> {
            game.setPhase(GamePhase.FIRING);
            int arm = Mek.LOC_LEFT_ARM;
            mek.initializeArmor(5, arm);
            mek.initializeInternal(4, arm);
            if (damage > 5) {
                dice.total(2);
            }
            manager.damageEntity(mek, new megamek.common.HitData(arm), damage);
            assertEquals(0, Math.max(0, mek.getArmor(arm)));
            assertEquals(4 - lost, Math.max(0, mek.getInternal(arm)));
            assertEquals(9 - transfer, mek.getArmor(LT));
        });
    }

    @Test
    void m01Movement() {
        game.runInContext(() -> {
            assertEquals(5, mek.getWalkMP());
            assertEquals(8, mek.getRunMP());
            assertEquals(0, Game.rules().getRulesHeat().standingHeat());
            assertEquals(1, mek.getWalkHeat());
            assertEquals(2, mek.getRunHeat());
        });
    }

    @ParameterizedTest
    @CsvSource({"JumpJet,3,3,3,4,7", "IS Improved Jump Jet,3,3,3,3,4"})
    void h01JumpHeat(String equipment, int a, int b, int c, int d, int e) throws Exception {
        mek.setOriginalWalkMP(7);
        mek.setEngine(new Engine(350, Engine.NORMAL_ENGINE, 0));
        for (int i = 0; i < 7; i++) {
            mek.addEquipment(EquipmentType.get(equipment), i < 4 ? LT : RT);
        }
        game.runInContext(() -> {
            int[] expected = {a, b, c, d, e};
            int index = 0;
            for (int distance : List.of(1, 2, 3, 4, 7)) {
                assertEquals(expected[index++], mek.getJumpHeatForDistance(distance));
            }
        });
    }

    @Test
    void m11AndS08WaterAndFalls() {
        game.runInContext(() -> {
            var rules = Game.rules();
            assertEquals(2, rules.getRulesMovement().getUnderwaterMPCost());
            assertFalse(rules.getRulesPSR().psrForWaterEntry(megamek.common.units.EntityMovementType.MOVE_WALK));
            assertTrue(rules.getRulesPSR().psrForWaterEntry(megamek.common.units.EntityMovementType.MOVE_RUN));
            assertTrue(rules.getRulesPSR().psrForWaterEntry(megamek.common.units.EntityMovementType.MOVE_JUMP));
            for (int face = 1; face <= 6; face++) {
                dice.faces.add(face);
                assertEquals(face == 1 ? 3 : 0, rules.getRulesCharts().getFacingForFall());
            }
        });
    }

    @ParameterizedTest
    @CsvSource({"19,6,4", "22,8,4", "23,8,6", "26,10,6", "28,10,8"})
    void h06AmmoFailure(int level, int shutdown, int ammo) throws Exception {
        mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT).setShotsLeft(3);
        heat(level, shutdown, ammo - 1);
        assertFalse(mek.isShutDown());
        assertEquals(List.of(LT), manager.exploded);
    }

    @Test
    void h08MoreRounds() throws Exception {
        mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), RT).setShotsLeft(2);
        mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT).setShotsLeft(3);
        heat(19, 12, 3);
        assertEquals(List.of(LT), manager.exploded);
    }

    @ParameterizedTest
    @CsvSource({"14,4", "18,6", "22,8", "26,10", "30,0"})
    void h06ShutdownFailure(int level, int tn) throws Exception {
        mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT).setShotsLeft(3);
        mek.addEngineSinks(10, MiscType.F_HEAT_SINK);
        mek.heat = level + mek.getHeatCapacityWithWater();
        if (tn > 0) {
            dice.total(tn - 1);
        }
        dice.total(12); // Pass shutdown PSR.
        if (level >= 19) {
            dice.total(12); // Avoid ammo explosion.
        }
        game.runInContext(() -> new HeatResolver(manager).resolveHeat());
        assertTrue(mek.isShutDown());
        assertEquals(level, mek.heat);
        assertTrue(dice.faces.isEmpty(), "Unused faces " + dice.faces);
    }

    @ParameterizedTest
    @CsvSource({"19,0", "20,1", "39,1", "40,1", "60,1"})
    void s01DamageThreshold(int damage, int count) {
        game.runInContext(() -> {
            game.setPhase(GamePhase.FIRING);
            mek.damageThisPhase = damage;
            manager.checkForPSRFromDamage();
            var rolls = java.util.Collections.list(game.getPSRs());
            assertEquals(count, rolls.size());
            if (count > 0) {
                assertEquals(1, rolls.getFirst().getValue());
            }
        });
    }

    @Test
    void p01PhysicalModifiers() {
        var rules = game.getRulesManager().getRulesPhysical();
        assertEquals(-1, rules.getKickModifier());
        assertEquals(-1, rules.getPunchModifier());
        assertEquals(-2, rules.getPilotDiffModifier(3, 5, false));
        assertEquals(2, rules.getPilotDiffModifier(6, 4, false));
        assertEquals(1, rules.getPilotDiffModifier(5, 2, true));
    }

    @Test
    void h08RackPriority() throws Exception {
        mek.addEquipment(EquipmentType.get("ISMG Ammo (200)"), RT).setShotsLeft(100);
        mek.addEquipment(EquipmentType.get("ISSRM6 Ammo"), RT).setShotsLeft(10);
        mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT).setShotsLeft(1);
        heat(19, 12, 3);
        assertEquals(List.of(LT), manager.exploded);
    }

    @Test
    void h03TenSingleSinks() {
        game.runInContext(() -> {
            mek.addEngineSinks(10, MiscType.F_HEAT_SINK);
            assertEquals(10, mek.getHeatCapacityWithWater());
            game.getBoard().getHex(mek.getPosition()).addTerrain(new megamek.common.units.Terrain(
                  megamek.common.units.Terrains.WATER, 2));
            mek.setElevation(-2);
            assertEquals(16, mek.getHeatCapacityWithWater());
        });
    }

    @ParameterizedTest
    @CsvSource({"18,10,0", "18,10,1", "14,5,0", "14,5,1"})
    void g04ManagerOrder(int large, int small, int loser) {
        game.setBoard(Board.createEmptyBoard(16, 17));
        game.addPlayer(1, new Player(1, "Other"));
        game.runInContext(() -> {
            for (int id = 2; id <= large + small; id++) {
                var unit = new BipedMek();
                unit.setOwner(game.getPlayer(id <= large ? 0 : 1));
                unit.setId(id);
                unit.setWeight(50);
                unit.setOriginalWalkMP(5);
                unit.setEngine(new Engine(250, Engine.NORMAL_ENGINE, 0));
                unit.autoSetInternal();
                unit.setPosition(new Coords(id % 16, 4 + id / 16));
                unit.setDeployed(true);
                game.addEntity(unit);
            }
            game.setupTeams();
            assertEquals(2, game.getTeams().size());
            for (var team : game.getTeams()) {
                dice.total(team.hasPlayer(game.getPlayer(loser)) ? 4 : 9);
                team.getInitiative().addRoll(0, "");
            }
            var expected = new ArrayList<Integer>();
            int[] batches = large == 18 ? new int[]{2,2,2,2,2,2,2,2,1,1} : new int[]{3,3,3,3,2};
            for (int n : batches) {
                for (int owner : List.of(loser, 1 - loser)) {
                    expected.addAll(java.util.Collections.nCopies(owner == 0 ? n : 1, owner));
                }
            }
            for (var phase : List.of(GamePhase.MOVEMENT, GamePhase.FIRING, GamePhase.PHYSICAL)) {
                game.setPhase(phase);
                manager.determineTurnOrder(phase);
                var actual = game.getTurnsList().stream().map(turn -> turn.playerId()).toList();
                assertEquals(expected, actual, phase.name());
            }
        });
    }

    private List<Integer> combatSample(String system, long seed, java.util.concurrent.CyclicBarrier barrier) {
        Game sample = new Game();
        sample.initializeRulesManager(system);
        sample.setRandomSeed(seed);
        var attacker = new BipedMek();
        attacker.setGame(sample);
        attacker.setWeight(45);
        var target = new BipedMek();
        target.setGame(sample);
        target.setWeight(55);
        return sample.callInContext(() -> {
            var values = new ArrayList<Integer>();
            for (int n = 0; n < 10; n++) {
                if (barrier != null) {
                    try {
                        barrier.await(10, java.util.concurrent.TimeUnit.SECONDS);
                    } catch (Exception e) {
                        throw new AssertionError(e);
                    }
                }
                assertEquals(sample.getRulesManager(), Game.rules());
                values.add(Game.rules().getRulesPhysical().getChargeDamage(attacker, target, false, 0, 5));
                values.add(Compute.d6(2));
            }
            return values;
        });
    }

    @Test
    void x03ParallelChargeReplay() throws Exception {
        var barrier = new java.util.concurrent.CyclicBarrier(2);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var core = pool.submit(() -> combatSample(OptionsConstants.RULES_CORE, 31, barrier));
            var legacy = pool.submit(() -> combatSample(OptionsConstants.RULES_TW, 92, barrier));
            var a = core.get(30, java.util.concurrent.TimeUnit.SECONDS);
            var b = legacy.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(27, a.getFirst().intValue());
            assertFalse(a.getFirst().equals(b.getFirst()));
            assertEquals(combatSample(OptionsConstants.RULES_CORE, 31, null), a);
            assertEquals(combatSample(OptionsConstants.RULES_TW, 92, null), b);
        }
    }

    @Test
    void r13ImmobileAim() throws Exception {
        var mode = megamek.common.enums.AimingMode.IMMOBILE;
        var missile = (megamek.common.equipment.WeaponMounted) mek.addEquipment(EquipmentType.get("ISLRM15"), LT);
        missile.setLinked(mek.addEquipment(EquipmentType.get("ISLRM15 Ammo"), LT));
        var laser = (megamek.common.equipment.WeaponMounted) mek.addEquipment(EquipmentType.get("Medium Laser"), RT);
        game.runInContext(() -> {
            mek.setShutDown(true);
            assertEquals(-4, Compute.getImmobileMod(mek, LT, mode).getValue());
            assertEquals(3, Compute.getImmobileMod(mek, Mek.LOC_HEAD, mode).getValue());
            assertTrue(Compute.allowAimedShotWith(laser, mode));
            assertFalse(Compute.allowAimedShotWith(missile, mode));
            dice.faces.add(3);
            dice.total(7);
            var fallback = mek.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT, LT, mode, 0);
            assertFalse(fallback.hitAimedLocation());
            assertEquals(Mek.LOC_CENTER_TORSO, fallback.getLocation());
            dice.faces.add(4);
            var aimed = mek.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT, LT, mode, 0);
            assertTrue(aimed.hitAimedLocation());
            assertEquals(LT, aimed.getLocation());
            assertTrue(dice.faces.isEmpty());
        });
    }

    @Test
    void h02HeatAndFloor() {
        mek.addEngineSinks(10, MiscType.F_HEAT_SINK);
        game.runInContext(() -> {
            mek.heat = 3;
            mek.heatBuildup = 16;
            new HeatResolver(manager).resolveHeat();
            assertEquals(9, mek.heat);
            assertEquals(1, mek.getHeatMPReduction());
            assertEquals(1, mek.getHeatFiringModifier());
            mek.heat = 1;
            mek.heatBuildup = 0;
            new HeatResolver(manager).resolveHeat();
            assertEquals(0, mek.heat);
        });
    }
}
