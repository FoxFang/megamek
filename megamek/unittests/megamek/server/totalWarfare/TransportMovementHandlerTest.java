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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import megamek.common.game.Game;
import megamek.common.moves.MoveStep;
import megamek.common.units.Entity;
import org.junit.jupiter.api.Test;

class TransportMovementHandlerTest {
    @Test
    void onlySuccessfulMountEndsMovement() {
        TWGameManager manager = mock(TWGameManager.class);
        Game game = mock(Game.class);
        when(manager.getGame()).thenReturn(game);
        MoveStep step = mock(MoveStep.class);
        Entity passenger = mock(Entity.class);
        Entity carrier = mock(Entity.class);
        when(step.getTarget(game)).thenReturn(carrier);
        when(carrier.canLoad(passenger)).thenReturn(false, true);
        when(passenger.getTargetBay()).thenReturn(3);
        TransportMovementHandler handler = new TransportMovementHandler(manager);
        assertFalse(handler.mount(passenger, step));
        verify(passenger, never()).setDone(true);
        assertTrue(handler.mount(passenger, step));
        verify(passenger).setDone(true);
        verify(manager).loadUnit(carrier, passenger, 3);
        verify(manager).entityUpdate(carrier.getId());
    }
}
