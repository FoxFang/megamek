import java.util.List;

import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.board.BoardLocation;
import megamek.common.board.Coords;

public final class BattlefieldSupportUrbanRulesTest {
    private static BoardLocation cell(int printedColumn, int printedRow) {
        return BoardLocation.of(new Coords(printedColumn - 1, printedRow - 1), 0);
    }

    private static boolean playable(BoardLocation hex) {
        return hex.boardId() == 0 && hex.coords().getX() >= 0 && hex.coords().getY() >= 0
              && hex.coords().getX() < 9 && hex.coords().getY() < 7;
    }

    private static void expect(boolean condition, String caseName) {
        if (!condition) throw new AssertionError(caseName);
    }

    public static void main(String[] args) throws Exception {
        buildingRules();
        trailerGeometry();
        scatter();
        arrowRange();
        var light = LiveGateway.SupportBuildingClass.LIGHT;
        int heavyOnLight = LiveGateway.roofWeightExcess(light, 3);
        expect(heavyOnLight == 2 && !LiveGateway.roofOverloaded(light, heavyOnLight, 2)
              && LiveGateway.roofOverloaded(light, heavyOnLight, 3),
              "A Heavy Mek on a Light structure adds four against Destroy TN seven");
        expect(!LiveGateway.roofOverloaded(light, LiveGateway.roofWeightExcess(light, 1), 12),
              "A Light Mek is within the Light structure's safe roof load");
        liveEntry(false, false);
        liveEntry(true, false);
        liveEntry(false, true);
        liveLanding(true, true);
        liveLanding(false, true);
        liveLanding(false, false);
        liveRoofFall();
        turretDeployment();
        vehicleDisplacement();
        System.out.println("Urban building costs and protection, six trailer facings, endpoint checks, and off-board scatter passed.");
    }

    private static void buildingRules() {
        var light = LiveGateway.SupportBuildingClass.LIGHT;
        var medium = LiveGateway.SupportBuildingClass.MEDIUM;
        var castle = LiveGateway.SupportBuildingClass.CASTLE_BRIAN;
        var counter = LiveGateway.supportBuildingLevels(4, 2, false);
        expect(counter.roof() == 6 && counter.height() == 2
              && counter.equals(LiveGateway.supportBuildingLevels(4, 6, true)), "U01 absolute and counter heights");
        expect(LiveGateway.inferredBuildingGround(List.of(4, 2, 0)) == 0, "U01 ties choose low ground");
        expect(LiveGateway.inferredBuildingGround(List.of(4, 2, 2, 0)) == 2, "U01 most frequent adjacent ground");
        expect(LiveGateway.supportInteriorEntryCost(light, true, BFSAssetType.VEHICLE, false, false, false, 1) == 2,
              "U02 Garage surcharge applies only once");
        try {
            LiveGateway.supportInteriorEntryCost(light, false, BFSAssetType.VEHICLE, false, false, false, 1);
            throw new AssertionError("U02 tracked vehicle cannot enter ordinary building");
        } catch (IllegalArgumentException expected) { }
        try {
            LiveGateway.supportInteriorEntryCost(light, true, BFSAssetType.VEHICLE, false, true, false, 1);
            throw new AssertionError("U02 VTOL cannot enter garage");
        } catch (IllegalArgumentException expected) { }
        expect(LiveGateway.supportInteriorEntryCost(medium, false, BFSAssetType.BATTLE_ARMOR, false, false, false, 2) == 1,
              "U03 ordinary infantry entry costs one MP");
        var water = new megamek.common.Hex(0, "water:1", "", new Coords(0, 0));
        var quad = new megamek.common.units.QuadMek();
        var biped = new megamek.common.units.BipedMek();
        quad.setElevation(-1);
        biped.setElevation(-1);
        int front = megamek.common.ToHitData.SIDE_FRONT;
        int rear = megamek.common.ToHitData.SIDE_REAR;
        var legs = new int[] { megamek.common.units.Mek.LOC_LEFT_LEG, megamek.common.units.Mek.LOC_RIGHT_LEG };
        for (int leg : legs) {
            expect(LiveGateway.strikeWaterBlocks(water, biped, leg, front), "Biped legs receive water cover");
            expect(LiveGateway.strikeWaterBlocks(water, quad, leg, rear), "Quad rear legs receive water cover");
        }
        var arms = new int[] { megamek.common.units.Mek.LOC_LEFT_ARM, megamek.common.units.Mek.LOC_RIGHT_ARM };
        for (int arm : arms) {
            expect(!LiveGateway.strikeWaterBlocks(water, biped, arm, front), "Biped arms remain exposed");
            expect(LiveGateway.strikeWaterBlocks(water, quad, arm, rear), "Quad front legs receive water cover");
        }
        expect(!LiveGateway.strikeWaterBlocks(water, quad, megamek.common.units.Mek.LOC_CENTER_TORSO, front),
              "Quad torso remains exposed");
        quad.setElevation(0);
        expect(!LiveGateway.strikeWaterBlocks(water, quad, arms[0], front), "Elevated quad legs remain exposed");
        expect(LiveGateway.bombingDeckReaches(2, 2, 4, true), "Deck occupant is in the blast");
        expect(LiveGateway.bombingDeckReaches(2, 0, 2, true), "Standing Mek reaches deck two");
        expect(!LiveGateway.bombingDeckReaches(2, 0, 1, true), "Prone Mek is below the blast");
        expect(!LiveGateway.bombingDeckReaches(2, 1, 3, true), "Mek cannot fit underneath");
        expect(!LiveGateway.bombingDeckReaches(3, 0, 2, true), "Standing Mek is below deck three");
        expect(LiveGateway.bombingDeckReaches(2, 0, 3, false), "Non-Mek LOS may reach deck plus one");
        expect(LiveGateway.supportBuildingCheckBonus(20) == 0 && LiveGateway.supportBuildingCheckBonus(21) == 1
              && LiveGateway.supportBuildingCheckBonus(30) == 1 && LiveGateway.supportBuildingCheckBonus(31) == 2,
              "U06 structural bonus thresholds");
        expect(LiveGateway.ManagedGame.structureIgnitionHeat(medium, 4) == 8, "Urban ignition combines heat across four floors");
        expect(LiveGateway.ManagedGame.structureIgnitionHeat(castle, 4) == 20, "Castle Brian requires five heat per level");
        expect(LiveGateway.supportProtectedCheck(8, castle, true, false) == 11, "U11 interior protection caps at eleven");
        expect(LiveGateway.supportProtectedCheck(8, medium, false, false) == 8
              && LiveGateway.supportProtectedCheck(8, medium, true, true) == 8, "U11 no cover outside or against same-interior infantry");
    }

    private static void trailerGeometry() {
        var primary = cell(5, 3);
        var trailers = List.of(cell(5, 4), cell(4, 3), cell(4, 2), cell(5, 2), cell(6, 2), cell(6, 3));
        for (int facing = 0; facing < trailers.size(); facing++) {
            expect(LiveGateway.supportTrailerFootprint(primary, facing).equals(List.of(primary, trailers.get(facing))),
                  "U21 face " + facing);
        }
        var reversed = LiveGateway.supportTrailerFootprint(trailers.getFirst(), 0);
        expect(reversed.equals(List.of(cell(5, 4), cell(5, 5))), "U22 trailer remains behind the new primary");
        expect(LiveGateway.supportFootprintFits(reversed, BattlefieldSupportUrbanRulesTest::playable, hex -> 0, hex -> true),
              "U22 valid reverse endpoint");
        expect(!LiveGateway.supportFootprintFits(reversed, BattlefieldSupportUrbanRulesTest::playable,
              hex -> hex.equals(reversed.getLast()) ? 1 : 0, hex -> true), "U23 uneven endpoint rejected");
        expect(!LiveGateway.supportFootprintFits(reversed, BattlefieldSupportUrbanRulesTest::playable,
              hex -> 0, hex -> !hex.equals(reversed.getLast())), "U23 occupied trailer cell rejected");
        expect(!LiveGateway.supportFootprintFits(LiveGateway.supportTrailerFootprint(cell(1, 1), 3),
              BattlefieldSupportUrbanRulesTest::playable, hex -> 0, hex -> true), "U23 off-board trailer rejected");
    }

    private static void arrowRange() {
        var origin = cell(8, 8).coords();
        expect(LiveGateway.ManagedGame.arrowCanReach(origin, 0, origin.translated(0, 17)),
              "On-board Arrow IV reaches seventeen hexes in its arc");
        expect(!LiveGateway.ManagedGame.arrowCanReach(origin, 0, origin.translated(0, 18)),
              "On-board Arrow IV stops at seventeen");
        expect(!LiveGateway.ManagedGame.arrowCanReach(origin, 0, origin.translated(3, 3)),
              "On-board Arrow IV cannot use its rear arc");
    }

    private static void vehicleDisplacement() throws Exception {
        var manager = new LiveGateway.ManagedGame() {
            boolean resumed;
            @Override protected void endCurrentPhase() { resumed = !awaitVehicleDisplacement(); }
        };
        var game = manager.getGame();
        game.setVictoryContext(new java.util.HashMap<>());
        var server = new megamek.server.Server(null, 0, manager, false, null, null, true);
        try {
            var board = megamek.common.board.Board.createEmptyBoard(7, 7);
            game.setBoard(board);
            var owner = new megamek.common.Player(0, "Owner");
            game.addPlayer(0, owner);
            var cell = new megamek.common.board.Coords(3, 3);
            var mek = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            mek.setId(1);
            mek.setOwner(owner);
            game.addEntity(mek);
            mek.setPosition(cell);
            mek.setDeployed(true);
            var vehicle = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            vehicle.setId(2);
            vehicle.setOwner(owner);
            vehicle.setMovementMode(megamek.common.units.EntityMovementMode.TRACKED);
            vehicle.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.VEHICLE);
            game.addEntity(vehicle);
            vehicle.setPosition(cell);
            vehicle.setDeployed(true);
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            var hit = new megamek.common.HitData(megamek.common.units.Mek.LOC_RIGHT_ARM);
            hit.makeFallDamage(true);
            manager.damageEntity(mek, hit, 1);
            mek.setPosition(cell.translated(0));
            expect(!manager.awaitVehicleDisplacement(), "A Mek that leaves the hex avoids displacement");
            mek.setPosition(cell);
            manager.damageEntity(mek, hit, 1);
            board.getHex(cell.translated(0)).addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.WATER, 1));
            manager.endCurrentPhase();
            expect(!manager.resumed && manager.displacementChoice(1) == null, "Only the vehicle owner can choose");
            var choice = manager.displacementChoice(0);
            expect(choice.destinations().size() == 5, "A tracked vehicle cannot displace into water");
            var destination = choice.destinations().getFirst();
            var order = new LiveGateway.DisplacementOrder("test", game.getRoundCount(), vehicle.getId(), choice.origin(), destination);
            manager.displaceVehicle(1, order);
            expect(cell.equals(vehicle.getPosition()), "Opponent cannot submit a displacement");
            manager.displaceVehicle(0, order);
            expect(manager.resumed && manager.displacementChoice(0) == null
                  && new megamek.common.board.Coords(destination.x(), destination.y()).equals(vehicle.getPosition()),
                  "Owner's displacement resumes the phase exactly once");
            vehicle.setPosition(cell);
            manager.damageEntity(mek, hit, 1);
            for (var adjacent : cell.allAdjacent()) {
                board.getHex(adjacent).addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.WATER, 1));
            }
            var exit = cell.translated(0);
            board.getHex(exit).removeTerrain(megamek.common.units.Terrains.WATER);
            var blocker = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            blocker.setId(3);
            blocker.setOwner(owner);
            blocker.setMovementMode(megamek.common.units.EntityMovementMode.TRACKED);
            blocker.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.VEHICLE);
            game.addEntity(blocker);
            blocker.setPosition(exit);
            blocker.setDeployed(true);
            manager.endCurrentPhase();
            var only = manager.displacementChoice(0);
            expect(only != null && only.destinations().size() == 1, "Only the occupied escape hex is available");
            manager.displaceVehicle(0, new LiveGateway.DisplacementOrder("test", game.getRoundCount(), vehicle.getId(),
                  only.origin(), only.destinations().getFirst()));
            expect(vehicle.getPosition().equals(exit) && blocker.getPosition().equals(exit.translated(0)),
                  "Displacement pushes a blocking vehicle forward without stacking");
            vehicle.setPosition(cell);
            manager.damageEntity(mek, hit, 1);
            board.getHex(exit).addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.WATER, 1));
            expect(!manager.awaitVehicleDisplacement() && (vehicle.isDoomed() || vehicle.isDestroyed()),
                  "A vehicle surrounded entirely by prohibited terrain is destroyed");
        } finally {
            server.die();
        }
    }

    private static void turretDeployment() throws Exception {
        var manager = new LiveGateway.ManagedGame();
        var game = manager.getGame();
        game.setVictoryContext(new java.util.HashMap<>());
        var server = new megamek.server.Server(null, 0, manager, false, null, null, true);
        try {
            var board = megamek.common.board.Board.createEmptyBoard(10, 20);
            game.setBoard(board);
            var mount = new megamek.common.board.Coords(4, 7);
            var hex = board.getHex(mount);
            hex.setTheme("ttc-turret");
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 2));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 40));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 3));
            var turret = new megamek.common.units.BuildingTerrain(mount, board, megamek.common.units.Terrains.BUILDING,
                  megamek.common.enums.BasementType.NONE);
            turret.setBoardId(board.getBoardId());
            board.addBuildingToBoard(turret);
            var defender = new megamek.common.Player(0, "Defender");
            defender.setTeam(2);
            defender.setStartingPos(megamek.common.board.Board.START_N);
            defender.setStartWidth(2);
            game.addPlayer(0, defender);
            var attacker = new megamek.common.Player(1, "Attacker");
            attacker.setTeam(1);
            attacker.setStartingPos(megamek.common.board.Board.START_S);
            attacker.setStartWidth(2);
            game.addPlayer(1, attacker);
            var unit = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            unit.setId(1);
            unit.setOwner(defender);
            unit.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.EMPLACEMENT);
            unit.setDeployed(false);
            game.addEntity(unit);
            game.setPhase(megamek.common.enums.GamePhase.DEPLOYMENT);
            game.setTurnVector(List.of(new megamek.common.game.GameTurn(0), new megamek.common.game.GameTurn(1)));
            game.setTurnIndex(0, -1);
            unit.setDone(false);
            expect(!board.isLegalDeployment(mount, unit) && !manager.defenderMount(board, unit, mount),
                  "Normal deployment excludes the remote turret");
            manager.fortifiedDefense = true;
            defender.setTeam(1);
            expect(!manager.defenderMount(board, unit, mount), "An attacking team has no special placement permission");
            defender.setTeam(2);
            expect(!manager.defenderMount(board, unit, mount.translated(0)), "Ordinary terrain stays outside the zone");
            expect(manager.defenderMount(board, unit, mount), "Defender may mount the purchased emplacement");
            int elevation = LiveGateway.supportDeploymentElevation(board, unit, mount);
            expect(elevation == 3, "Mounted emplacement uses the turret height");
            attacker.setStartWidth(7);
            manager.handlePacket(0, new megamek.common.net.packets.Packet(
                  megamek.common.net.enums.PacketCommand.ENTITY_DEPLOY, unit.getId(), mount, board.getBoardId(), 0, elevation, 0, false));
            expect(!unit.isDeployed(), "A turret six hexes from the opposing deployment zone stays excluded");
            attacker.setStartWidth(2);
            manager.handlePacket(0, new megamek.common.net.packets.Packet(
                  megamek.common.net.enums.PacketCommand.ENTITY_DEPLOY, unit.getId(), mount, board.getBoardId(), 0, elevation, 0, false));
            expect(unit.isDeployed() && mount.equals(unit.getPosition()) && unit.getElevation() == 3
                  && !board.isLegalDeployment(mount, unit), "Native deployment accepts only the turret exception");
            manager.checkBombingStructure(BoardLocation.of(mount, board.getBoardId()), hex, 200);
            manager.resolveBombingCollapses();
            expect(unit.isDestroyed() || unit.isDoomed(), "Turret destruction removes its mounted emplacement");
        } finally {
            server.die();
        }
    }

    private static void liveEntry(boolean reverse, boolean civilian) throws Exception {
        var manager = new LiveGateway.ManagedGame() {
            @Override int structureRoll() { return 12; }
        };
        var game = manager.getGame();
        game.setVictoryContext(new java.util.HashMap<>());
        var server = new megamek.server.Server(null, 0, manager, false, null, null, true);
        try {
            game.initializeRulesManager(megamek.common.options.OptionsConstants.RULES_CORE);
            game.getOptions().getOption(megamek.common.options.OptionsConstants.RULES_SYSTEM)
                  .setValue(megamek.common.options.OptionsConstants.RULES_CORE);
            var board = megamek.common.board.Board.createEmptyBoard(7, 7);
            var cell = new megamek.common.board.Coords(3, 3);
            var hex = board.getHex(cell);
            if (civilian) hex.setTheme("ttc-civilian");
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, civilian ? 1 : 2));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 10));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var structure = new megamek.common.units.BuildingTerrain(cell, board, megamek.common.units.Terrains.BUILDING,
                  megamek.common.enums.BasementType.NONE);
            structure.setBoardId(board.getBoardId());
            board.addBuildingToBoard(structure);
            game.setBoard(board);
            var player = new megamek.common.Player(0, "Test");
            game.addPlayer(0, player);
            var mek = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            mek.setId(1);
            mek.setOwner(player);
            game.addEntity(mek);
            mek.setPosition(cell.translated(3));
            mek.setFacing(reverse ? 3 : 0);
            mek.setDeployed(true);
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            game.setTurnVector(List.of(new megamek.common.game.GameTurn(0), new megamek.common.game.GameTurn(0)));
            game.setTurnIndex(0, -1);
            mek.setDone(false);
            var path = new megamek.common.moves.MovePath(game, mek);
            path.addStep(reverse ? megamek.common.enums.MoveStepType.BACKWARDS : megamek.common.enums.MoveStepType.FORWARDS);
            var entry = LiveGateway.splitEntry(path, (megamek.common.units.Mek) mek, cell, !civilian);
            expect(entry != null && entry.cost() == 2 && path.length() == 0, "Ground entry adds one MP, reverse=" + reverse);
            expect(manager.queueForcedEntry(0, mek.getId(), entry), "Eligible forced entry queued");
            manager.handlePacket(0, new megamek.common.net.packets.Packet(
                  megamek.common.net.enums.PacketCommand.ENTITY_MOVE, mek.getId(), path));
            expect(cell.equals(mek.getPosition()) && mek.mpUsed == 2 && !mek.isProne()
                  && !board.getHex(cell).containsTerrain(megamek.common.units.Terrains.BUILDING),
                  "Entry immediately destroys the structure without an independent fall: " + mek.getPosition() + " mp=" + mek.mpUsed);
        } finally {
            server.die();
        }
    }

    private static void liveLanding(boolean jump, boolean civilian) throws Exception {
        var manager = new LiveGateway.ManagedGame();
        var game = manager.getGame();
        game.setVictoryContext(new java.util.HashMap<>());
        var server = new megamek.server.Server(null, 0, manager, false, null, null, true);
        try {
            game.initializeRulesManager(megamek.common.options.OptionsConstants.RULES_CORE);
            game.getOptions().getOption(megamek.common.options.OptionsConstants.RULES_SYSTEM)
                  .setValue(megamek.common.options.OptionsConstants.RULES_CORE);
            var board = megamek.common.board.Board.createEmptyBoard(7, 7);
            var cell = new megamek.common.board.Coords(3, 3);
            var hex = board.getHex(cell);
            if (civilian) hex.setTheme("ttc-civilian");
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, civilian ? 1 : 2));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 10));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var structure = new megamek.common.units.BuildingTerrain(cell, board, megamek.common.units.Terrains.BUILDING,
                  megamek.common.enums.BasementType.NONE);
            structure.setBoardId(board.getBoardId());
            board.addBuildingToBoard(structure);
            game.setBoard(board);
            var player = new megamek.common.Player(0, "Test");
            game.addPlayer(0, player);
            var mek = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            mek.setId(1);
            mek.setOwner(player);
            game.addEntity(mek);
            mek.setPosition(cell.translated(3));
            mek.setFacing(0);
            mek.setDeployed(true);
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            game.setTurnVector(List.of(new megamek.common.game.GameTurn(0), new megamek.common.game.GameTurn(0)));
            game.setTurnIndex(0, -1);
            mek.setDone(false);
            if (!jump) {
                var origin = board.getHex(mek.getPosition());
                origin.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 1));
                origin.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 100));
                origin.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
                mek.setElevation(2);
                mek.setClimbMode(true);
            }
            var path = new megamek.common.moves.MovePath(game, mek);
            if (jump) path.addStep(megamek.common.enums.MoveStepType.START_JUMP);
            path.addStep(megamek.common.enums.MoveStepType.FORWARDS);
            expect(path.isMoveLegal() && path.getFinalElevation() == 2, "Movement reaches the test roof, jump=" + jump + " elevation=" + path.getFinalElevation());
            manager.handlePacket(0, new megamek.common.net.packets.Packet(
                  megamek.common.net.enums.PacketCommand.ENTITY_MOVE, mek.getId(), path));
            if (!civilian) {
                expect(cell.equals(mek.getPosition()) && !mek.isProne() && mek.getElevation() == 2
                      && structure.getCurrentCF(cell) == 10, "Medium roof supports a Medium Mek and retains its CF");
                return;
            }
            expect(cell.equals(mek.getPosition()) && mek.isProne() && mek.getElevation() == 0
                  && !board.getHex(cell).containsTerrain(megamek.common.units.Terrains.BUILDING),
                  "Native packet collapses a civilian roof and resolves the fall, jump=" + jump + " elevation=" + mek.getElevation());
        } finally {
            server.die();
        }
    }

    private static void resolvePush(LiveGateway.ManagedGame manager, megamek.common.units.Entity attacker,
          megamek.common.units.Entity target) throws Exception {
        var result = new megamek.common.PhysicalResult();
        result.aaa = new megamek.common.actions.PushAttackAction(attacker.getId(), target.getId(), target.getPosition());
        result.toHit = new megamek.common.ToHitData(2, "Fixture push");
        result.roll = megamek.common.compute.Compute.rollD6(2);
        var resolver = megamek.server.totalWarfare.TWGameManager.class.getDeclaredMethod(
              "resolvePushAttack", megamek.common.PhysicalResult.class, int.class);
        resolver.setAccessible(true);
        resolver.invoke(manager, result, -1);
    }

    private static void liveRoofFall() throws Exception {
        var manager = new LiveGateway.ManagedGame() {
            @Override
            int displacementRoll() { return 2; }

            int structureChecks;

            @Override
            int structureRoll() {
                structureChecks++;
                return 2;
            }
        };
        var game = manager.getGame();
        game.setVictoryContext(new java.util.HashMap<>());
        var server = new megamek.server.Server(null, 0, manager, false, null, null, true);
        try {
            var board = megamek.common.board.Board.createEmptyBoard(7, 7);
            var cell = new megamek.common.board.Coords(3, 3);
            var hex = board.getHex(cell);
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 2));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 40));
            hex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var structure = new megamek.common.units.BuildingTerrain(cell, board, megamek.common.units.Terrains.BUILDING,
                  megamek.common.enums.BasementType.NONE);
            structure.setBoardId(board.getBoardId());
            board.addBuildingToBoard(structure);
            game.setBoard(board);
            var player = new megamek.common.Player(0, "Test");
            game.addPlayer(0, player);
            var mek = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            mek.setId(1);
            mek.setOwner(player);
            game.addEntity(mek);
            mek.setPosition(cell);
            mek.setDeployed(true);
            var hardened = LiveGateway.SupportBuildingClass.HARDENED;
            expect(LiveGateway.ManagedGame.interiorCollapseDamage(mek, hardened, 8, false, false, 1) == 48,
                  "U07 a standing Mek occupies two levels");
            mek.setProne(true);
            expect(LiveGateway.ManagedGame.interiorCollapseDamage(mek, hardened, 8, false, false, 1) == 56,
                  "U07 a prone Mek occupies one level");
            mek.setProne(false);
            var armorTeam = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            armorTeam.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.BATTLE_ARMOR);
            armorTeam.setElevation(3);
            expect(LiveGateway.ManagedGame.interiorCollapseDamage(armorTeam, LiveGateway.SupportBuildingClass.MEDIUM,
                  5, false, false, 1) == 20, "U08 Battle Armor uses ground height regardless of firing level");
            expect(LiveGateway.ManagedGame.interiorCollapseDamage(armorTeam, LiveGateway.SupportBuildingClass.CIVILIAN,
                  4, false, false, 1) == 15, "U09 civilian collapse applies five per level above Battle Armor");
            expect(LiveGateway.ManagedGame.interiorCollapseDamage(armorTeam, LiveGateway.SupportBuildingClass.HEAVY,
                  4, true, false, 1) == 7, "U10 one level of damage below a Heavy bridge");
            var civilianClass = LiveGateway.SupportBuildingClass.CIVILIAN;
            expect(LiveGateway.ManagedGame.collapseDamage(armorTeam, civilianClass, 3, 0, false, false, 1) == 30,
                  "Civilian roof Battle Armor falls three levels without interior damage");
            expect(LiveGateway.ManagedGame.collapseDamage(armorTeam, civilianClass, 3, -2, true, false, 1) == 50,
                  "A bridge deck fall includes the depth below the span");
            var vehicle = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            vehicle.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.VEHICLE);
            vehicle.setElevation(0);
            expect(LiveGateway.ManagedGame.collapseDamage(vehicle, civilianClass, 4, 0, false, true, 1) == 12,
                  "A civilian garage uses Light damage for three levels above a vehicle");
            expect(LiveGateway.ManagedGame.collapseDamage(vehicle, civilianClass, 4, 0, true, false, 1) == 4,
                  "A civilian bridge uses one Light level below the deck");
            expect(LiveGateway.ManagedGame.collapseDamage(mek, civilianClass, 4, 0, false, false, 1) == 0,
                  "Civilian entry does not inflict military interior damage on a Mek");
            mek.setElevation(2);
            int armor = mek.getTotalArmor();
            manager.checkBombingStructure(megamek.common.board.BoardLocation.of(cell, board.getBoardId()), hex, 200);
            expect(mek.getElevation() == 2 && hex.containsTerrain(megamek.common.units.Terrains.BUILDING),
                  "An attack collapse is deferred to phase close");
            var serializer = megamek.common.util.SerializationHelper.getLoadSaveGameXStream();
            var persisted = serializer.fromXML(serializer.toXML(game.getVictoryContext()));
            expect(persisted instanceof java.util.HashMap<?, ?> restored && !restored.isEmpty(),
                  "Native serialization retains the pending collapse");
            @SuppressWarnings("unchecked")
            var restored = (java.util.HashMap<String, Object>) persisted;
            game.setVictoryContext(restored);
            manager.resolveBombingCollapses();
            expect(mek.getElevation() == 0 && mek.isProne() && mek.getTotalArmor() < armor,
                  "A rooftop BattleMech suffers a native fall to ground");
            expect(!board.getHex(cell).containsTerrain(megamek.common.units.Terrains.BUILDING),
                  "The collapsed hex no longer obstructs line of sight");
            armor = mek.getTotalArmor();
            manager.resolveBombingCollapses();
            expect(mek.getTotalArmor() == armor, "Reprocessing phase close does not apply the fall twice");

            var bridge = cell.translated(2);
            var bridgeHex = board.getHex(bridge);
            bridgeHex.setTheme("ttc-civilian");
            bridgeHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BRIDGE, 1));
            bridgeHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BRIDGE_CF, 15));
            bridgeHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BRIDGE_ELEV, 3));
            bridgeHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.ROAD, 1));
            var paved = new megamek.common.units.BuildingTerrain(bridge, board, megamek.common.units.Terrains.BRIDGE,
                  megamek.common.enums.BasementType.NONE);
            paved.setBoardId(board.getBoardId());
            board.addBuildingToBoard(paved);
            mek.setPosition(bridge);
            mek.setProne(false);
            armor = mek.getTotalArmor();
            manager.checkBombingStructure(megamek.common.board.BoardLocation.of(bridge, board.getBoardId()), bridgeHex, 5);
            manager.resolveBombingCollapses();
            expect(armor - mek.getTotalArmor() == 4, "A unit below a civilian span takes one Light collapse level");

            game.getOptions().getOption(megamek.common.options.OptionsConstants.RULES_SYSTEM)
                  .setValue(megamek.common.options.OptionsConstants.RULES_CORE);
            game.setPhase(megamek.common.enums.GamePhase.PHYSICAL);
            var entry = bridge.translated(0);
            var entryway = board.getHex(entry);
            entryway.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 1));
            entryway.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 20));
            entryway.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var entrywayBuilding = new megamek.common.units.BuildingTerrain(entry, board,
                  megamek.common.units.Terrains.BUILDING, megamek.common.enums.BasementType.NONE);
            entrywayBuilding.setBoardId(board.getBoardId());
            entrywayBuilding.setBasement(entry, megamek.common.enums.BasementType.NONE);
            board.addBuildingToBoard(entrywayBuilding);
            var pusher = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            pusher.setId(42);
            pusher.setOwner(player);
            game.addEntity(pusher);
            var start = bridge.translated(3);
            pusher.setPosition(start);
            pusher.setFacing(0);
            pusher.setDeployed(true);
            entryway.setTheme("ttc-castle-brian");
            manager.entityUpdate(mek.getId());
            resolvePush(manager, pusher, mek);
            expect(bridge.equals(mek.getPosition()) && start.equals(pusher.getPosition()),
                  "Castle Brian blocks displacement and prevents follow-through");
            entryway.setTheme("ttc-wall");
            resolvePush(manager, pusher, mek);
            expect(bridge.equals(mek.getPosition()) && start.equals(pusher.getPosition()),
                  "A surviving wall blocks a native push");
            var fall = megamek.server.totalWarfare.TWGameManager.class.getDeclaredMethod("doEntityFall",
                  megamek.common.units.Entity.class, megamek.common.board.Coords.class, int.class,
                  megamek.common.rolls.PilotingRollData.class);
            fall.setAccessible(true);
            int beforeFall = mek.getTotalArmor() + mek.getTotalInternal();
            fall.invoke(manager, mek, bridge, 0, mek.getBasePilotingRoll());
            int loss = beforeFall - mek.getTotalArmor() - mek.getTotalInternal();
            expect(((megamek.common.units.Mek) mek).getLevelsFallen() == 2 && loss == 12,
                  "A blocked push adds one six-point fall level exactly once, loss=" + loss);
            mek.setProne(false);
            entryway.setTheme("ttc-civilian");
            resolvePush(manager, pusher, mek);
            expect(entry.equals(mek.getPosition()) && mek.getElevation() == 0 && board.getBuildingAt(entry) == null
                  && bridge.equals(pusher.getPosition()), "Native push target=" + mek.getPosition() + " elevation=" + mek.getElevation() + " attacker=" + pusher.getPosition() + " structure=" + board.getBuildingAt(entry) + " expected=" + entry);
            pusher.setPosition(null);
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);

            var span = java.util.stream.IntStream.rangeClosed(1, 4)
                  .mapToObj(y -> new megamek.common.board.Coords(0, y)).toList();
            for (int i = 0; i < span.size(); i++) {
                var segment = span.get(i);
                int exits = (i == 0 ? 0 : 1) | (i == span.size() - 1 ? 0 : 1 << 3);
                var segmentHex = board.getHex(segment);
                segmentHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BRIDGE, 3, true, exits));
                segmentHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BRIDGE_CF, 70));
                segmentHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BRIDGE_ELEV, 2));
                segmentHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.ROAD, 1));
                var bridgeSection = new megamek.common.units.BuildingTerrain(segment, board,
                      megamek.common.units.Terrains.BRIDGE, megamek.common.enums.BasementType.NONE);
                bridgeSection.setBoardId(board.getBoardId());
                board.addBuildingToBoard(bridgeSection);
            }
            for (int i = 0; i < 3; i++) {
                var segment = span.get(i);
                manager.checkBombingStructure(megamek.common.board.BoardLocation.of(segment, board.getBoardId()),
                      board.getHex(segment), 200);
                manager.resolveBombingCollapses();
                expect(board.getHex(span.getLast()).containsTerrain(megamek.common.units.Terrains.BRIDGE) == (i < 2),
                      "A bridge collapses only when losses exceed half the original span");
                @SuppressWarnings("unchecked")
                var checkpoint = (java.util.HashMap<String, Object>) serializer.fromXML(serializer.toXML(game.getVictoryContext()));
                game.setVictoryContext(checkpoint);
            }

            var stairHex = board.getHex(2, 4);
            stairHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 1));
            stairHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var infantry = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            infantry.setId(2);
            infantry.setOwner(player);
            infantry.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.CONV_INFANTRY);
            infantry.setMovementMode(megamek.common.units.EntityMovementMode.INF_LEG);
            infantry.setMp(1);
            infantry.setPosition(new megamek.common.board.Coords(2, 4));
            infantry.setDeployed(true);
            game.addEntity(infantry);
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            game.setTurnVector(List.of(new megamek.common.game.GameTurn(0)));
            game.setTurnIndex(0, -1);
            infantry.setDone(false);
            expect(manager.queueAssetRoof(0, infantry.getId(), 2), "An eligible Asset can declare roof access");
            expect(infantry.getElevation() == 0, "The Asset stays inside until it completes movement");
            infantry.setDone(true);
            manager.entityUpdate(infantry.getId());
            expect(infantry.getElevation() == 2, "The Asset reaches the roof after spending its movement turn");
            var approach = new megamek.common.board.Coords(2, 5);
            var heavy = new megamek.common.board.Coords(2, 4);
            stairHex.removeTerrain(megamek.common.units.Terrains.BUILDING);
            stairHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 4));
            mek.setPosition(approach);
            mek.setElevation(0);
            mek.setFacing(0);
            mek.setSecondaryFacing(0);
            mek.setDone(false);
            expect(manager.queueCarefulEntry(0, mek.getId(), new LiveGateway.PathHex(heavy.getX(), heavy.getY())),
                  "A careful entry can bypass building weight restrictions");
            mek.setDone(true);
            manager.entityUpdate(mek.getId());
            expect(mek.getPosition().equals(heavy) && mek.getElevation() == 0 && mek.mpUsed == mek.getRunMP(),
                  "Careful entry reaches ground level and spends the entire running move");

            manager.registerSupportAsset(infantry);
            var ignition = new megamek.common.board.Coords(5, 1);
            var ignitionHex = board.getHex(ignition);
            ignitionHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BUILDING, 2));
            ignitionHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_CF, 40));
            ignitionHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var ignitable = new megamek.common.units.BuildingTerrain(ignition, board, megamek.common.units.Terrains.BUILDING,
                  megamek.common.enums.BasementType.NONE);
            ignitable.setBoardId(board.getBoardId());
            board.addBuildingToBoard(ignitable);
            var ignite = new megamek.common.HexTarget(ignition, board, megamek.common.units.Targetable.TYPE_BLDG_IGNITE);
            for (int elevation = 0; elevation <= 4; elevation++) {
                infantry.setElevation(elevation);
                expect(LiveGateway.ManagedGame.artilleryBlastReaches(ignitionHex, infantry, true)
                      == (elevation == 2 || elevation == 3), "U13 roof blast at elevation " + elevation);
                expect(LiveGateway.ManagedGame.artilleryBlastReaches(ignitionHex, infantry, false)
                      == (elevation < 2), "U13 interior blast at elevation " + elevation);
            }
            infantry.setElevation(2);
            game.setPhase(megamek.common.enums.GamePhase.FIRING);
            var target = new megamek.common.units.BuildingTarget(ignition, board, false);
            var first = new megamek.common.actions.WeaponAttackAction(mek.getId(), target.getTargetType(), target.getId(), 0);
            var second = new megamek.common.actions.WeaponAttackAction(pusher.getId(), target.getTargetType(), target.getId(), 0);
            manager.structureChecks = 0;
            manager.noteStructureAttack(first);
            manager.noteStructureAttack(second);
            manager.damageBuilding(ignitable, 7, ignition).forEach(report -> report.subject = mek.getId());
            manager.damageBuilding(ignitable, 7, ignition).forEach(report -> report.subject = pusher.getId());
            manager.resolveStructuralHits();
            manager.resolveBombingCollapses();
            expect(board.getBuildingAt(ignition) == ignitable && ignitable.getCurrentCF(ignition) == 40,
                  "Separate subthreshold attack totals leave the building intact");
            manager.noteStructureAttack(first);
            manager.damageBuilding(ignitable, 7, ignition).forEach(report -> report.subject = mek.getId());
            manager.damageBuilding(ignitable, 7, ignition).forEach(report -> report.subject = mek.getId());
            manager.resolveStructuralHits();
            expect(manager.structureChecks == 1, "Two hits from one attacker trigger one structural check");
            manager.resolveBombingCollapses();
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            manager.deliverInfernoMissiles(mek, ignite, 1, 0, false);
            @SuppressWarnings("unchecked")
            var savedHeat = (java.util.HashMap<String, Object>) serializer.fromXML(serializer.toXML(game.getVictoryContext()));
            game.setVictoryContext(savedHeat);
            manager.deliverInfernoMissiles(pusher, ignite, 1, 0, false);
            expect(!ignitionHex.containsTerrain(megamek.common.units.Terrains.FIRE), "Inferno heat waits for phase close");
            manager.resolveUrbanIgnition();
            expect(ignitionHex.containsTerrain(megamek.common.units.Terrains.FIRE)
                  && ignitionHex.terrainLevel(megamek.common.units.Terrains.SMOKE) == 1,
                  "Heat from two declarations reaches the threshold and starts a smoke-producing fire");

            infantry.setPosition(ignition);
            infantry.setElevation(0);
            expect(LiveGateway.supportTargetTerrain(game, infantry).getValue() == 2,
                  "Interior protection excludes smoke from the burning building");
            infantry.setElevation(2);
            expect(LiveGateway.supportTargetTerrain(game, infantry).getValue() == 1,
                  "The roof receives light smoke and no interior protection");
            infantry.setElevation(4);
            expect(LiveGateway.supportTargetTerrain(game, infantry).getValue() == 0,
                  "An occupant above the smoke column gets no terrain bonus");
            infantry.setElevation(0);
            mek.setPosition(heavy);
            mek.setElevation(0);
            mek.setProne(false);
            stairHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 1));
            expect(LiveGateway.supportDirectLos(game, infantry, mek, 0).getTargetCover()
                  == megamek.common.LosEffects.COVER_HORIZONTAL, "Standing Mek in a one-level building has leg cover");
            expect(LiveGateway.supportDirectLos(game, mek, infantry, null).getTargetCover()
                  == megamek.common.LosEffects.COVER_NONE, "Assets never receive partial cover");
            stairHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 2));
            var ridge = board.getHex(5, 2);
            ridge.setLevel(2);
            ignitionHex.addTerrain(new megamek.common.units.Terrain(megamek.common.units.Terrains.BLDG_ELEV, 5));
            infantry.setElevation(0);
            mek.setPosition(new megamek.common.board.Coords(5, 4));
            expect(!megamek.common.LosEffects.calculateLOS(game, mek, infantry).canSee(), "Ridge hides the ground floor");
            expect(LiveGateway.supportDirectLos(game, mek, infantry, null).canSee() && infantry.getElevation() == 0,
                  "An upper interior floor provides LOS without moving the infantry");
            ridge.setLevel(0);
            mek.setPosition(heavy);
            infantry.setPosition(heavy);
            infantry.setElevation(2);

            var enemy = new megamek.common.Player(1, "Enemy");
            player.setTeam(1);
            enemy.setTeam(2);
            game.addPlayer(1, enemy);
            var popup = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            popup.setId(3);
            popup.setOwner(player);
            popup.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.EMPLACEMENT);
            popup.setSpecials(List.of(megamek.common.battlefieldSupport.BFSSpecial.of("Popup")));
            var door = new megamek.common.board.Coords(1, 1);
            popup.setPosition(door);
            popup.setDeployed(true);
            game.addEntity(popup);
            game.setPhase(megamek.common.enums.GamePhase.DEPLOYMENT);
            manager.entityUpdate(popup.getId());
            expect(popup.getPosition() == null, "A deployed Popup starts underground");
            var probe = new megamek.common.battlefieldSupport.BattlefieldSupportAsset();
            probe.setId(4);
            probe.setOwner(enemy);
            probe.setAssetType(megamek.common.battlefieldSupport.BFSAssetType.VEHICLE);
            probe.setSpecials(List.of(megamek.common.battlefieldSupport.BFSSpecial.of("PRB")));
            probe.setPosition(new megamek.common.board.Coords(1, 2));
            probe.setDeployed(true);
            probe.setDone(true);
            game.addEntity(probe);
            mek.setPosition(door);
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            manager.entityUpdate(probe.getId());
            expect(popup.getPosition() == null && manager.popupContacts(enemy.getId()).contains(new LiveGateway.PathHex(1, 1)),
                  "A probe exposes a full Popup location without forcing the emplacement to emerge or relocate");
            mek.setPosition(new megamek.common.board.Coords(5, 5));
            manager.entityUpdate(probe.getId());
            expect(door.equals(popup.getPosition()), "The detected Popup emerges in its original hex after the door clears");

        } finally {
            server.die();
        }
    }

    private static void scatter() {
        var center = cell(5, 3);
        var directions = List.of(cell(5, 2), cell(6, 2), cell(6, 3), cell(5, 4), cell(4, 3), cell(4, 2));
        for (int roll = 1; roll <= 6; roll++) {
            expect(LiveGateway.supportScatter(center, roll, 1, hex -> true, BattlefieldSupportUrbanRulesTest::playable)
                  .orElseThrow().equals(directions.get(roll - 1)), "Attack scatter direction " + roll);
        }
        var edge = cell(1, 1);
        expect(LiveGateway.supportScatter(edge, 1, 1, hex -> true, BattlefieldSupportUrbanRulesTest::playable).isEmpty(),
              "U16 off-board center is lost");
        expect(LiveGateway.supportScatter(edge, 1, 0, hex -> true, BattlefieldSupportUrbanRulesTest::playable)
              .orElseThrow().equals(edge), "U17 on-board edge remains legal");
        expect(LiveGateway.supportScatter(center, 1, 4, hex -> hex.coords().getY() >= 1,
              BattlefieldSupportUrbanRulesTest::playable).orElseThrow().equals(cell(5, 2)), "U19 use the last in-arc hex");
        var smoke = new LiveGateway.SupportSmoke();
        expect(smoke.recordScatteredImpact("off-board", 10, 2, LiveGateway.SupportSmokeType.LONG_TOM, edge, 1, 1,
              hex -> true, BattlefieldSupportUrbanRulesTest::playable), "U18 resolve lost smoke");
        smoke.onPhase(11, hex -> false);
        expect(smoke.columns().isEmpty(), "U16/U18 overlap cannot restore a lost strike");
        expect(!smoke.recordScatteredImpact("off-board", 11, 2, LiveGateway.SupportSmokeType.LONG_TOM, edge, 1, 0,
              hex -> true, BattlefieldSupportUrbanRulesTest::playable), "U18 replay cannot recover the spent strike");
    }
}
