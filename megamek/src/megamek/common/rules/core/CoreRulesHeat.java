package megamek.common.rules.core;
/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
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


import java.util.ArrayList;

import jakarta.annotation.Nullable;
import megamek.common.CriticalSlot;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.Mounted;
import megamek.common.rules.RulesHeat;

public class CoreRulesHeat extends RulesHeat {

    /**
     * {@inheritDoc}
     * Attempts to stand do not generate heat (Core p.102 Movement Heat, p.51 Standing Up)
     */
    @Override
    public int standingHeat() {
        return 0;
    }

    /**
     * {@inheritDoc}
     * The Core Rules roll 2D6 against the Shutdown Avoid Target Number, Core p.104, and have no Avoiding Shutdown rule
     * of their own. The Tactical Operations rule, TO:AR p.102, is still played on top of them when its option is on.
     */
    @Override
    public boolean usesAvoidingShutdown(boolean avoidingShutdownOption) {
        return avoidingShutdownOption;
    }

    /**
     * {@inheritDoc}
     * Life support crit hits affect heat and pilot damage. Core p.98
     */
    @Nullable
    @Override
    public LifeSupportHeat checkLifeSupportHeat(int damageHeat,
          boolean torsoMountedCockpit,
          boolean mtHeat, boolean bPainShunt) {
        if (bPainShunt) {
            return null;
        }
        if ((damageHeat >= 47) && mtHeat) {
            // mekwarrior takes 5 damage
            return new LifeSupportHeat(47, 5);
        } else if ((damageHeat >= 39) && mtHeat) {
            // mekwarrior takes 4 damage
            return new LifeSupportHeat(39, 4);
        } else if ((damageHeat >= 32) && mtHeat) {
            // mekwarrior takes 3 damage
            return new LifeSupportHeat(32, 3);
        } else if (damageHeat >= 20) {
            // mekwarrior takes 2 damage
            return new LifeSupportHeat(20, 2);
        } else if (damageHeat >= 15 && torsoMountedCockpit) {
            return new LifeSupportHeat(15, 2);
        } else if (damageHeat >=1 && torsoMountedCockpit) {
            return new LifeSupportHeat(1, 1);
        } else if (damageHeat >= 10) {
            // mekwarrior takes 1 damage
            return new LifeSupportHeat(10, 1);
        }
        return null;
    }

    /**
     * {@inheritDoc}
     * Ammo explosions from heat Core p.107
     */
    @Nullable
    @Override
    public CriticalSlot explodeAmmo(ArrayList<CriticalSlot> ammoCriticals) {
        var eligible = new ArrayList<CriticalSlot>();
        int bestRack = 0;
        int mostShots = 0;
        for (CriticalSlot slot : ammoCriticals) {
            Mounted<?> bin = slot.getMount();
            if (slot.isHit() || slot.isDestroyed() || slot.isMissing() || bin == null
                  || bin.isHit() || bin.getHittableShotsLeft() <= 0
                  || !(bin.getType() instanceof AmmoType ammo) || !ammo.isExplosive(bin)) {
                continue;
            }
            int rack = ammo.getDamagePerShot() * ammo.getRackSize();
            int shots = bin.getHittableShotsLeft();
            var second = slot.getMount2();
            if (second != null && !second.isHit() && second.getHittableShotsLeft() > 0
                  && second.getType() instanceof AmmoType other && other.isExplosive(second)) {
                rack += other.getDamagePerShot() * other.getRackSize();
                shots += second.getHittableShotsLeft();
            }
            if (rack > bestRack || (rack == bestRack && shots > mostShots)) {
                eligible.clear();
                bestRack = rack;
                mostShots = shots;
            }
            if (rack == bestRack && shots == mostShots) {
                eligible.add(slot);
            }
        }
        if (eligible.size() < 2) {
            return eligible.isEmpty() ? null : eligible.getFirst();
        }
        // TTC deviation from CAT37101 p. 107. Only the final tie is random.
        var owner = eligible.getFirst().getMount().getEntity();
        var game = owner == null ? null : owner.getGame();
        int index = game == null ? megamek.common.compute.Compute.randomInt(eligible.size())
              : game.selectHeatBin(owner.getId(), eligible.size());
        return eligible.get(index);
    }
}
