/*
 * Copyright (C) 2025, 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */

package megamek.server.totalWarfare;

import java.util.Vector;

import megamek.common.HitData;
import megamek.common.Report;
import megamek.common.equipment.BridgeLayerLogic;
import megamek.common.equipment.BridgeLayerState;
import megamek.common.equipment.MiscMounted;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;
import megamek.server.totalWarfare.TWDamageManager.ModsInfo;

/** Applies damage absorbed by mounted protection before it reaches the hit location. */
final class TWDamageAbsorption {
    private static final MMLogger AVLB_LOGGER = MMLogger.create(BridgeLayerState.DIAGNOSTIC_LOGGER_NAME);

    private TWDamageAbsorption() {
    }

    static int applyModularArmor(Entity entity, HitData hit, int damage, boolean ammoExplosion, boolean damageIS,
          Vector<Report> reportVec) {

        // modular armor might absorb some damage if the location mounts any.
        if (!ammoExplosion &&
              !damageIS &&
              ((hit.getEffect() & HitData.EFFECT_NO_CRITICAL_SLOTS) != HitData.EFFECT_NO_CRITICAL_SLOTS)) {
            int damageNew = entity.getDamageReductionFromModularArmor(hit, damage, reportVec);
            int damageDiff = damage - damageNew;
            entity.damageThisPhase += damageDiff;
            damage = damageNew;
        }
        return damage;
    }

    /**
     * Applies a carried Bridge-Layer (AVLB) folding bridge as damage protection, TM p.242 / TW: an attack that would
     * hit the location where the bridge is mounted (or, on a Support Vehicle, the turret) hits the bridge instead,
     * reducing its Construction Factor by the damage. Once the bridge's CF reaches 0 it is destroyed and any remaining
     * damage passes to the location normally. A critical hit while the bridge is still carried disables the deploy
     * mechanism (the first one; further crits have no effect) and does not carry through to the location. The carried
     * bridge does not protect against ammo explosions or damage applied directly to internal structure.
     *
     * @param entity        the unit being damaged
     * @param hit           the incoming hit
     * @param damage        the incoming damage
     * @param ammoExplosion whether the damage is from an ammo explosion (not absorbed)
     * @param mods          damage modifiers; critical-hit flags are cleared when a crit is consumed by the bridge
     * @param reportVec     the running report list, appended to with absorption/destruction/crit reports
     *
     * @return the damage remaining after the bridge absorbs what it can
     */
    static int applyBridgeLayerAbsorption(Entity entity, HitData hit, int damage, boolean ammoExplosion,
          ModsInfo mods, Vector<Report> reportVec) {
        if (ammoExplosion || mods.damageIS) {
            return damage;
        }
        MiscMounted bridgeLayer = BridgeLayerLogic.getBridgeLayerForHit(entity, hit);
        if (bridgeLayer == null) {
            logBridgeAbsorptionMiss(entity, hit);
            return damage;
        }
        BridgeLayerState bridgeState = bridgeLayer.getBridgeLayerState();
        int currentCF = bridgeState.getCurrentCF();
        int absorbed = Math.min(currentCF, damage);
        AVLB_LOGGER.debug("[AVLB] {}: bridge at loc {} absorbs hit to loc {} ({} dmg, CF {} -> {})",
              entity.getShortName(), bridgeLayer.getLocation(), hit.getLocation(), absorbed, currentCF,
              currentCF - absorbed);
        int remainingCF = currentCF - absorbed;
        bridgeState.setCurrentCF(remainingCF);
        entity.damageThisPhase += absorbed;

        Report absorbReport = bridgeReport(4296, entity);
        absorbReport.add(absorbed);
        absorbReport.add(remainingCF);
        reportVec.addElement(absorbReport);

        // A critical hit to the carried bridge disables the deploy mechanism (the first one); further crits have no
        // effect while the bridge is carried, and the crit does not carry through to the location.
        if ((hit.getEffect() & HitData.EFFECT_CRITICAL) == HitData.EFFECT_CRITICAL) {
            if (!bridgeState.isDeployMechanismDisabled()) {
                bridgeState.setDeployMechanismDisabled(true);
                Report critReport = bridgeReport(4298, entity);
                reportVec.addElement(critReport);
            }
            mods.clearCriticalChecks();
            mods.specCrits = 0;
        }

        if (remainingCF <= 0) {
            Report destroyedReport = bridgeReport(4297, entity);
            reportVec.addElement(destroyedReport);
        }
        return damage - absorbed;
    }

    /**
     * Logs (at debug, [AVLB]) why a hit was NOT absorbed by a carried bridge when the unit carries one or more
     * bridgelayers - listing the hit location and each bridgelayer's location and state - so a playtest can tell a
     * deployed/destroyed bridge from a location mismatch. Does nothing for units with no bridgelayer.
     *
     * @param entity the unit being damaged
     * @param hit    the incoming hit that was not absorbed
     */
    private static void logBridgeAbsorptionMiss(Entity entity, HitData hit) {
        for (MiscMounted misc : entity.getMisc()) {
            BridgeLayerState bridgeState = misc.getBridgeLayerState();
            if (bridgeState == null) {
                continue;
            }
            AVLB_LOGGER.debug("[AVLB] {}: hit to loc {} NOT absorbed; bridgelayer at loc {} (deployed={}, CF={}, "
                        + "mechanismDisabled={}, missing={})", entity.getShortName(), hit.getLocation(), misc.getLocation(),
                  bridgeState.isDeployed(), bridgeState.getCurrentCF(), bridgeState.isDeployMechanismDisabled(),
                  misc.isMissing());
        }
    }

    private static Report bridgeReport(int messageId, Entity entity) {
        Report report = new Report(messageId);
        report.subject = entity.getId();
        report.indent(3);
        report.addDesc(entity);
        return report;
    }
}
