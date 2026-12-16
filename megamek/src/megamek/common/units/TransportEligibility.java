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
package megamek.common.units;

import static megamek.common.bays.Bay.UNSET_BAY;

import java.util.List;

import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.game.Game;

/** Ground LOAD candidates at the carrier's projected position. Crane, cargo and MOUNT steps have separate rules. */
public final class TransportEligibility {
    private TransportEligibility() {
    }

    /** The picker must not offer already reserved bays. An explicit order can carry a bay reservation. */
    public static List<Entity> choices(Game game, Entity carrier, Coords position, int boardId, int elevation) {
        return candidates(game, carrier, position, boardId, elevation)
              .filter(unit -> unit.getTargetBay() == UNSET_BAY)
              .toList();
    }

    /** Untargeted legacy steps may select the first eligible unit. Never substitute for a named passenger. */
    public static Entity resolve(Game game, Entity carrier, Coords position, int boardId, int elevation, int targetId) {
        return candidates(game, carrier, position, boardId, elevation)
              .filter(unit -> targetId == Entity.NONE ? unit.getTargetBay() == UNSET_BAY : unit.getId() == targetId)
              .findFirst().orElse(null);
    }

    private static java.util.stream.Stream<Entity> candidates(Game game, Entity carrier, Coords position, int boardId,
          int elevation) {
        return Compute.getLoadableCoords(carrier, position, boardId).stream()
              .flatMap(coords -> game.getEntitiesVector(coords, boardId).stream())
              .filter(unit -> unit.getId() != carrier.getId() && unit.isLoadableThisTurn()
                    && !carrier.canTow(unit.getId()) && !CraneRules.mustBoardByCrane(carrier, unit)
                    && carrier.canLoad(unit, true, elevation))
              .distinct();
    }
}
