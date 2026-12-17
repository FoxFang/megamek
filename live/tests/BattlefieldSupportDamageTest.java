import java.util.concurrent.atomic.AtomicInteger;

import megamek.common.HitData;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BFSSpecial;
import megamek.common.enums.HitDamageType;
import java.util.List;
import megamek.common.weapons.DamageType;

public final class BattlefieldSupportDamageTest {
    private static void expect(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var ledger = new LiveGateway.SupportDamage(false);
        var rolls = new AtomicInteger();
        java.util.function.IntSupplier six = () -> {
            rolls.incrementAndGet();
            return 6;
        };
        ledger.apply(1, 4, 10, false);
        expect(ledger.resolve(1, 5, 10, 10, 0, six) == null, "B02 subthreshold damage");
        ledger.apply(2, 1, 10, false);
        expect(ledger.resolve(2, 5, 10, 10, 0, six) == null, "B02 damage cannot carry across turns");
        ledger.apply(3, 4, 10, false);
        ledger.apply(3, 1, 11, false);
        var threshold = ledger.resolve(3, 5, 10, 10, 0, six);
        expect(threshold.damage() == 5 && threshold.lastAttacker() == 11, "B02 aggregate events and attribution");
        expect(rolls.get() == 1, "B02 only a triggered check consumes dice");
        ledger.apply(4, 35, 11, false);
        var survived = ledger.resolve(4, 5, 10, 10, 0, six);
        expect(survived.bonus() == 3 && survived.remainingCheck() == 9 && !survived.destroyed(), "B03 survive on natural six");
        expect(ledger.resolve(4, 5, 10, 10, 0, six) == null && rolls.get() == 2, "B03 replay must not reroll");
        ledger.apply(5, 35, 11, false);
        expect(ledger.resolve(5, 5, 10, 10, 0, () -> 7).destroyed(), "B03 destroy on natural seven");

        var interrupted = new LiveGateway.SupportDamage(true);
        interrupted.apply(6, 4, 10, true);
        var restored = new LiveGateway.SupportDamage(true);
        restored.restore(interrupted.checkpoint());
        restored.apply(6, 1, 11, false);
        var recovered = restored.resolve(6, 5, 8, 8, 0, () -> 2);
        expect(recovered.damage() == 5 && recovered.remainingCheck() == 6 && recovered.lastAttacker() == 11,
              "Restart preserves damage, attribution and the anti-infantry flag");
        var replay = new LiveGateway.SupportDamage(true);
        replay.restore(restored.checkpoint());
        expect(replay.resolve(6, 5, 8, 8, 0, () -> { throw new AssertionError("Restart rerolled a resolved check"); }) == null,
              "Restart preserves resolved state");

        var infantry = new LiveGateway.SupportDamage(true);
        infantry.apply(1, 3, 10, true);
        infantry.apply(1, 2, 11, true);
        expect(infantry.resolve(1, 5, 4, 4, 0, () -> 2).remainingCheck() == 2, "B04 multiple AI hits degrade Check once");
        infantry.apply(2, 4, 10, false);
        expect(infantry.resolve(2, 5, 2, 2, 0, six) == null, "B04 Check 2 survives subthreshold damage");
        infantry.apply(3, 5, 11, false);
        var automatic = infantry.resolve(3, 5, 2, 2, 0, () -> {
            throw new AssertionError("Automatic destruction must not consume dice");
        });
        expect(automatic.destroyed() && automatic.naturalRoll() == null, "B04 next triggered check destroys");
        var battleArmor = new LiveGateway.SupportDamage(false);
        battleArmor.apply(1, 5, 10, true);
        expect(battleArmor.resolve(1, 5, 4, 4, 0, () -> 2).remainingCheck() == 3, "B04 BA has no infantry AI penalty");

        var manager = new LiveGateway.ManagedGame();
        var asset = new BattlefieldSupportAsset();
        asset.setId(1);
        asset.setChassis("Synthetic test");
        asset.setModel("Conventional infantry");
        asset.setAssetType(BFSAssetType.CONV_INFANTRY);
        asset.setODestroyCheck(4);
        asset.setDestroyCheck(4);
        asset.setThreshold(5);
        manager.getGame().addEntity(asset);
        manager.getGame().setRoundCount(1);
        manager.registerSupportAsset(asset);
        manager.damageEntity(asset, new HitData(0), 3, false, DamageType.ANTI_INFANTRY, false);
        manager.damageEntity(asset, new HitData(0), 2);
        expect(asset.getDestroyCheck() == 4, "Native damage calls must not change persistent Check before End Phase");
        manager.resolveSupportDamage(() -> 2);
        expect(asset.getDestroyCheck() == 2 && asset.getODestroyCheck() == 4 && !asset.isDestroyed(),
              "Native damage manager collects both calls and changes only the current Check");
        manager.resolveSupportDamage(() -> { throw new AssertionError("Native replay consumed dice"); });
        asset.setSpecials(List.of(BFSSpecial.of("RCA")));
        expect(LiveGateway.supportResistedDamage(asset, 5, HitDamageType.DAMAGE_NONE, true) == 3,
              "RCA halves area damage and rounds upward");
        expect(LiveGateway.supportResistedDamage(asset, 5, HitDamageType.DAMAGE_MISSILE, false) == 3,
              "RCA halves missile damage");
        expect(LiveGateway.supportResistedDamage(asset, 5, HitDamageType.DAMAGE_ENERGY, false) == 5,
              "RCA does not halve direct energy damage");
        asset.setSpecials(List.of(BFSSpecial.of("RFA")));
        expect(LiveGateway.supportResistedDamage(asset, 5, HitDamageType.DAMAGE_PHYSICAL, false) == 3,
              "RFA halves physical damage");
        asset.setSpecials(List.of(BFSSpecial.of("BRA")));
        expect(LiveGateway.supportResistedDamage(asset, 5, HitDamageType.DAMAGE_BALLISTIC, false) == 3,
              "BRA halves ballistic damage");
        System.out.println("B02, B03, B04 and native damage manager dispatch passed.");
    }
}
