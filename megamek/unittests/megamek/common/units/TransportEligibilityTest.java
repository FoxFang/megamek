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
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.HashSet;
import java.util.List;

import megamek.common.board.Coords;
import megamek.common.game.Game;
import org.junit.jupiter.api.Test;

class TransportEligibilityTest {
    private final Coords hex = new Coords(3, 4);

    @Test
    void stalePositionsArePrunedWhileIterating() {
        Game game = new Game();
        for (int id : List.of(1, 2, 3)) {
            Entity missing = mock(Entity.class);
            when(missing.getId()).thenReturn(id);
            when(missing.getOccupiedCoords()).thenReturn(new HashSet<>(List.of(hex)));
            game.updateEntityPositionLookup(missing, null);
        }
        assertTrue(game.getEntitiesVector(hex).isEmpty());
        assertTrue(game.getEntitiesVector(hex).isEmpty());
    }

    @Test
    void loadUsesProjectedBoardElevationAndExactReservation() {
        Game game = mock(Game.class);
        Entity carrier = mock(Entity.class);
        Entity passenger = mock(Entity.class);
        when(passenger.getId()).thenReturn(15);
        when(passenger.isLoadableThisTurn()).thenReturn(true);
        when(passenger.getTargetBay()).thenReturn(UNSET_BAY);
        when(game.getEntitiesVector(hex, 7)).thenReturn(List.of(carrier, passenger));
        when(carrier.canLoad(passenger, true, 2)).thenReturn(true);
        assertEquals(List.of(passenger), TransportEligibility.choices(game, carrier, hex, 7, 2));
        assertTrue(TransportEligibility.choices(game, carrier, hex, 8, 2).isEmpty());
        assertTrue(TransportEligibility.choices(game, carrier, hex, 7, 1).isEmpty());
        assertNull(TransportEligibility.resolve(game, carrier, hex, 7, 2, 19));
        assertSame(passenger, TransportEligibility.resolve(game, carrier, hex, 7, 2, Entity.NONE));
        when(passenger.getTargetBay()).thenReturn(1);
        assertTrue(TransportEligibility.choices(game, carrier, hex, 7, 2).isEmpty());
        assertSame(passenger, TransportEligibility.resolve(game, carrier, hex, 7, 2, 15));
        when(passenger.isLoadableThisTurn()).thenReturn(false);
        assertNull(TransportEligibility.resolve(game, carrier, hex, 7, 2, 15));
    }
}
