import java.util.List;
import megamek.common.Hex;
import megamek.common.enums.GamePhase;
import megamek.common.units.EntityMovementMode;

public final class BattlefieldSupportGroundRulesTest {
    private static void expect(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        terrain();
        strikePhases();
        var strafeBoard = megamek.common.board.Board.createEmptyBoard(9, 9);
        var first = new megamek.common.board.Coords(4, 4);
        var second = first.translated(0);
        var third = second.translated(0);
        expect(LiveGateway.validStrafingLine(java.util.List.of(first, second, third), strafeBoard),
              "Contiguous straight strafing path");
        expect(!LiveGateway.validStrafingLine(java.util.List.of(first, third), strafeBoard),
              "Strafing rejects gaps");
        expect(!LiveGateway.validStrafingLine(java.util.List.of(first, second, second.translated(1)), strafeBoard),
              "Strafing rejects bends");
        var aim = new megamek.common.board.Coords(4, 5);
        expect(LiveGateway.artillerySpottingBonus(aim, java.util.List.of(4, 5, false),
              java.util.List.of(4, 5, false)) == 2, "Both rounds spotted without firing");
        expect(LiveGateway.artillerySpottingBonus(aim, java.util.List.of(4, 5, true),
              java.util.List.of(4, 5, false)) == 1, "Firing reduces the paired spotting bonus");
        expect(LiveGateway.artillerySpottingBonus(aim, java.util.List.of(4, 5, false),
              java.util.List.of(4, 6, false)) == 0, "The same hex must be spotted on both rounds");
        var copperheadAim = megamek.common.board.BoardLocation.of(new megamek.common.board.Coords(4, 5), 0);
        expect(LiveGateway.ManagedGame.copperheadTagQualifies(2, 2, true, true, copperheadAim, copperheadAim),
              "Friendly TAG hit in the arrival round guides Copperhead");
        int sameRound = LiveGateway.ManagedGame.artilleryArrivalRound(2, 2);
        expect(LiveGateway.ManagedGame.copperheadTagQualifies(2, sameRound, true, true, copperheadAim, copperheadAim),
              "TAG in the launch round guides Copperhead when the strike also arrives in that round");
        expect(LiveGateway.ManagedGame.artilleryArrivalRound(2, null) == 3,
              "Prior checkpoints without an explicit arrival round retain the off-board delay");
        expect(!LiveGateway.ManagedGame.copperheadTagQualifies(1, 2, true, true, copperheadAim, copperheadAim),
              "Launch-round TAG does not guide Copperhead");
        expect(!LiveGateway.ManagedGame.copperheadTagQualifies(2, 2, false, true, copperheadAim, copperheadAim)
              && !LiveGateway.ManagedGame.copperheadTagQualifies(2, 2, true, false, copperheadAim, copperheadAim),
              "Missed and hostile TAG cannot guide Copperhead");
        expect(LiveGateway.SupportStrikeCard.COPPERHEAD_THUMPER.copperheadGroups() == 1
              && LiveGateway.SupportStrikeCard.COPPERHEAD_SNIPER.copperheadGroups() == 2
              && LiveGateway.SupportStrikeCard.COPPERHEAD_LONG_TOM.copperheadGroups() == 3,
              "Copperhead uses its own three damage profiles");
        System.out.println("BFS ground terrain, level changes, condition MP and B09 Strike phase checks passed.");
    }

    private static void terrain() {
        var wheeled = EntityMovementMode.WHEELED;
        var tracked = EntityMovementMode.TRACKED;
        var hover = EntityMovementMode.HOVER;
        var foot = EntityMovementMode.INF_LEG;
        var lightWoods = new Hex(0, "woods:1", "");
        var heavyWoods = new Hex(0, "woods:2", "");
        var rubble = new Hex(0, "rubble:1", "");
        var deep = new Hex(0, "water:2", "");
        var ice = new Hex(0, "water:2;ice:1", "");
        var snow = new Hex(0, "snow:1", "");
        expect(LiveGateway.supportGroundEntry(tracked, lightWoods, false, false), "tracked enters light woods");
        expect(!LiveGateway.supportGroundEntry(tracked, heavyWoods, false, false), "tracked is blocked by heavy woods");
        expect(!LiveGateway.supportGroundEntry(wheeled, rubble, false, false), "wheeled is blocked by rubble");
        expect(!LiveGateway.supportGroundEntry(hover, lightWoods, false, false), "hover is blocked by woods");
        expect(LiveGateway.supportGroundEntry(hover, deep, false, false), "hover crosses deep water");
        expect(!LiveGateway.supportGroundEntry(tracked, deep, false, false), "tracked is blocked by deep water");
        expect(LiveGateway.supportGroundEntry(wheeled, ice, false, false), "ice is a ground surface");
        expect(LiveGateway.supportConditionCost(wheeled, ice, false, false) == 1
              && LiveGateway.supportConditionCost(wheeled, ice, true, false) == 0, "S17 wheeled ice cost and Snow exception");
        expect(!LiveGateway.supportGroundEntry(foot, snow, false, false)
              && LiveGateway.supportGroundEntry(foot, snow, false, true), "foot Snow special");
        var muddySand = new Hex(0, "mud:1;sand:1", "");
        expect(LiveGateway.supportConditionCost(wheeled, muddySand, false, false) == 2
              && LiveGateway.supportConditionCost(hover, muddySand, false, false) == 0, "S17 one application per condition");
        expect(LiveGateway.supportElevationCost(0, 1, false, false) == 2, "single level costs two MP");
        expect(LiveGateway.supportElevationCost(2, 0, false, true) == 4, "two road levels cost four MP");
        try {
            LiveGateway.supportElevationCost(1, 2, true, true);
            throw new AssertionError("B06 reverse level changes must fail");
        } catch (IllegalArgumentException expected) { }
    }

    private static void strikePhases() {
        var air = LiveGateway.SupportStrikeKind.AIR_ATTACK;
        var artillery = LiveGateway.SupportStrikeKind.ARTILLERY;
        var cover = LiveGateway.SupportStrikeKind.AIR_COVER;
        var bluff = LiveGateway.SupportStrikeKind.BLUFF;
        var mine = LiveGateway.SupportStrikeKind.MINEFIELD;
        var orders = new LiveGateway.SupportStrikeOrders(List.of(
              new LiveGateway.SupportStrikePurchase("air", 1, 1, air),
              new LiveGateway.SupportStrikePurchase("artillery", 1, 1, artillery),
              new LiveGateway.SupportStrikePurchase("second-air", 1, 1, air),
              new LiveGateway.SupportStrikePurchase("fourth", 1, 1, air),
              new LiveGateway.SupportStrikePurchase("cover", 2, 2, cover),
              new LiveGateway.SupportStrikePurchase("friendly-cover", 1, 1, cover),
              new LiveGateway.SupportStrikePurchase("bluff", 1, 1, bluff),
              new LiveGateway.SupportStrikePurchase("mine", 1, 1, mine)));
        var firing = GamePhase.FIRING;
        expect(!orders.declare(GamePhase.PRE_FIRING, 1, 1, "air", null, false, false), "Pre-firing is for other actions");
        expect(!orders.declare(GamePhase.FIRING_REPORT, 1, 1, "air", null, false, false), "reports are too late");
        expect(!orders.declare(firing, 1, 2, "air", null, false, false), "purchase ownership");
        expect(orders.declare(firing, 1, 1, "air", null, false, false), "air attack in firing");
        expect(orders.declare(firing, 1, 1, "artillery", null, false, false), "artillery launch in firing");
        expect(orders.declare(firing, 1, 1, "second-air", null, false, false), "third launch allowed");
        expect(!orders.declare(firing, 1, 1, "fourth", null, false, false), "B09 fourth launch rejected");
        expect(!orders.declare(firing, 1, 1, "air", null, false, false), "purchase cannot be declared twice");
        expect(!orders.declare(firing, 1, 2, "cover", "air", false, false), "cover waits for defense");
        expect(!orders.declare(firing, 1, 1, "friendly-cover", "air", true, false), "own side cannot intercept");
        expect(orders.declare(firing, 1, 2, "cover", "air", true, false), "cover can defend after declarations");
        expect(!orders.declare(firing, 1, 1, "bluff", null, false, false), "bluff requires hidden air");
        expect(orders.declare(firing, 1, 1, "bluff", null, false, true), "bluff is exempt from launch cap");
        expect(!orders.declare(firing, 1, 1, "mine", null, false, false), "mines are placed in setup");
        expect(orders.declare(GamePhase.DEPLOY_MINEFIELDS, 0, 1, "mine", null, false, false), "mine setup not counted as launch");
        expect(orders.declare(firing, 2, 1, "fourth", null, false, false), "B09 prior artillery launch does not consume next round slot");
    }
}
