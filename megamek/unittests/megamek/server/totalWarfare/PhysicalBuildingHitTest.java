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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.Vector;

import megamek.common.Report;
import megamek.common.board.Coords;
import megamek.common.units.IBuilding;
import org.junit.jupiter.api.Test;

class PhysicalBuildingHitTest {
    @Test
    void directHitAttributesBuildingReportsAndPreservesInfantrySubjects() {
        TWGameManager manager = mock(TWGameManager.class, CALLS_REAL_METHODS);
        IBuilding building = mock(IBuilding.class);
        Coords hex = new Coords(3, 4);
        Vector<Report> damage = new Vector<>();
        damage.add(new Report(1));
        damage.add(new Report(2));
        Vector<Report> infantry = new Vector<>();
        infantry.add(Report.subjectReport(3, 17));
        doReturn(damage).when(manager).damageBuilding(building, 5, hex);
        doReturn(infantry).when(manager).damageInfantryIn(building, 5, hex);
        doNothing().when(manager).addReport(any(Report.class));
        doNothing().when(manager).addReport(org.mockito.ArgumentMatchers.<Vector<Report>>any());

        manager.resolvePhysicalBuildingHit(42, building, 5, hex);

        var order = inOrder(manager);
        order.verify(manager).addReport(org.mockito.ArgumentMatchers.<Report>argThat(
              report -> report.messageId == 4040 && report.subject == 42));
        order.verify(manager).damageBuilding(building, 5, hex);
        order.verify(manager).addReport(damage);
        order.verify(manager).damageInfantryIn(building, 5, hex);
        order.verify(manager).addReport(infantry);
        damage.forEach(report -> assertEquals(42, report.subject));
        assertEquals(17, infantry.firstElement().subject);
    }
}
