import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import megamek.common.board.Board;
import megamek.common.board.BoardLocation;
import megamek.common.board.Coords;

public final class BattlefieldSupportSmokeDeploymentTest {
    private static final Board BOARD = Board.createEmptyBoard(31, 17);
    private static final Predicate<BoardLocation> PLAYABLE = BOARD::contains;
    private static final BoardLocation CENTER = cell(16, 9);

    private static BoardLocation cell(int printedColumn, int printedRow) {
        return BoardLocation.of(new Coords(printedColumn - 1, printedRow - 1), BOARD.getBoardId());
    }

    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        footprints();
        activationAndDecay();
        overlappingSmoke();
        terrainAndTargetModifiers();
        deploymentGeometry();
        System.out.println("BFS S1-S4, S6-S10 policy, S13, S16 policy and D1-D4, D6-D7 geometry passed.");
    }

    private static void footprints() {
        var sizes = List.of(1, 7, 7, 19);
        var costs = List.of(6, 8, 8, 12);
        var types = LiveGateway.SupportSmokeType.values();
        for (int index = 0; index < types.length; index++) {
            var type = types[index];
            expect(type.footprint(CENTER, PLAYABLE).size() == sizes.get(index), "S1 central footprint " + type);
            expect(type.bv() == 20 * costs.get(index), "S1 cost " + type);
        }
        var corner = cell(1, 1);
        var footprint = LiveGateway.SupportSmokeType.LONG_TOM.footprint(corner, PLAYABLE);
        expect(footprint.size() < 19 && footprint.contains(corner)
              && footprint.stream().allMatch(hex -> PLAYABLE.test(hex) && hex.coords().distance(corner.coords()) <= 2),
              "S4 clip the final impact footprint once");
    }

    private static void activationAndDecay() {
        var smoke = new LiveGateway.SupportSmoke();
        expect(smoke.recordImpact("arrow", 10, 2, LiveGateway.SupportSmokeType.ARROW_IV, CENTER, PLAYABLE), "S2 record");
        smoke.onPhase(10, hex -> false);
        expect(smoke.columns().isEmpty(), "S2 no smoke during impact phase");
        smoke.onPhase(13, hex -> false);
        expect(smoke.columns().size() == 7 && smoke.columns().values().stream().allMatch(column -> column.height() == 2),
              "S1/S2 heavy smoke appears on the next actual phase at height two");
        expect(!smoke.recordImpact("arrow", 13, 2, LiveGateway.SupportSmokeType.ARROW_IV, CENTER, PLAYABLE),
              "Duplicate impact IDs do not reapply");
        smoke.onEnd(2);
        expect(density(smoke, CENTER) == LiveGateway.SmokeDensity.HEAVY, "S2 stays heavy through End 2");
        smoke.onEnd(3);
        smoke.onEnd(3);
        expect(density(smoke, CENTER) == LiveGateway.SmokeDensity.LIGHT, "S2 becomes light, including repeated End 3");
        smoke.onEnd(4);
        expect(smoke.columns().isEmpty(), "S2 removed at End 4");
    }

    private static LiveGateway.SmokeDensity density(LiveGateway.SupportSmoke smoke, BoardLocation hex) {
        var column = smoke.columns().get(hex);
        return column == null ? null : column.density();
    }

    private static void overlappingSmoke() {
        var smoke = new LiveGateway.SupportSmoke();
        var newer = cell(23, 9);
        var external = cell(13, 9);
        smoke.recordImpact("old", 5, 1, LiveGateway.SupportSmokeType.THUMPER, CENTER, PLAYABLE);
        smoke.onPhase(6, hex -> false);
        smoke.recordImpact("overlap", 12, 2, LiveGateway.SupportSmokeType.THUMPER, CENTER, PLAYABLE);
        smoke.recordImpact("new", 12, 2, LiveGateway.SupportSmokeType.THUMPER, newer, PLAYABLE);
        smoke.recordImpact("external", 12, 2, LiveGateway.SupportSmokeType.THUMPER, external, PLAYABLE);
        smoke.onPhase(13, Set.of(external)::contains);
        expect(!smoke.columns().containsKey(external), "S3 external heavy gains no artillery expiry");
        smoke.onEnd(2);
        expect(density(smoke, CENTER) == LiveGateway.SmokeDensity.LIGHT, "S3 heavy overlap retains expiry");
        smoke.onEnd(3);
        expect(density(smoke, CENTER) == null && density(smoke, newer) == LiveGateway.SmokeDensity.LIGHT,
              "S6 expire old light while downgrading new heavy");
        smoke.recordImpact("upgrade", 20, 4, LiveGateway.SupportSmokeType.THUMPER, newer, PLAYABLE);
        smoke.onPhase(21, hex -> false);
        smoke.onEnd(4);
        expect(density(smoke, newer) == LiveGateway.SmokeDensity.HEAVY, "S3 timed light upgrades with a fresh cycle");
    }

    private static void terrainAndTargetModifiers() {
        expect(LiveGateway.supportObscuration(0, 1 + 1) == 2, "S7 independent light sources stack");
        expect(LiveGateway.supportObscuration(1, 2) == 2 && LiveGateway.supportObscuration(2, 1) == 2, "S8 per-hex cap");
        expect(LiveGateway.supportObscuration(3, 2) == 3, "S8 cannot reduce pre-existing terrain");
        expect(LiveGateway.supportObscuration(1, 2) + LiveGateway.supportObscuration(1, 1) == 4, "S9 no path-wide cap");
        expect(LiveGateway.supportObscuration(1, 0) == 1, "S10 recompute TN from woods after removing eligible obscuration");
        var ground = LiveGateway.supportTargetCover(2, 2, false);
        expect(ground.modifier() == 2 && ground.fromTerrain(), "S13 terrain wins a TMM tie");
        var vtol = LiveGateway.supportTargetCover(2, 1, true);
        expect(vtol.modifier() == 1 && !vtol.fromTerrain(), "S16 VTOL has no target terrain bonus");
    }

    private static void deploymentGeometry() {
        var north = List.of(cell(1, 1));
        expect(LiveGateway.emplacementDistance(cell(1, 7), null, north) == LiveGateway.SupportPlacement.TOO_CLOSE,
              "D2/D7 edge distance six");
        expect(LiveGateway.emplacementDistance(cell(1, 8), null, north) == LiveGateway.SupportPlacement.ALLOWED,
              "D2/D7 edge distance seven");
        var zone = List.of(cell(1, 1), cell(1, 2), cell(3, 1));
        expect(LiveGateway.emplacementDistance(cell(1, 8), zone, north) == LiveGateway.SupportPlacement.TOO_CLOSE,
              "D1/D3 irregular zone overrides the edge");
        expect(LiveGateway.emplacementDistance(cell(1, 9), zone, north) == LiveGateway.SupportPlacement.ALLOWED,
              "D1 nearest irregular zone cell at seven");
        expect(LiveGateway.emplacementDistance(cell(1, 9), null, null) == LiveGateway.SupportPlacement.MISSING_OPPOSING_REFERENCE,
              "D4 no fallback when mission geometry is missing");
        var cells = List.of(cell(1, 16), cell(1, 17), cell(2, 16), cell(2, 17),
              cell(3, 16), cell(3, 17), cell(4, 16), cell(4, 17));
        var edge = LiveGateway.printedSouthEdge(cells, 17, 16,
              hex -> new Coords(hex.coords().getX() + 1, hex.coords().getY() + 1));
        expect(edge.equals(List.of(cell(1, 17), cell(2, 16), cell(3, 17), cell(4, 16))), "D6 printed south edge parity");
    }
}
