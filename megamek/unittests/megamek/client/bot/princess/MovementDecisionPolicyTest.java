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
package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Comparator;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

class MovementDecisionPolicyTest {
    @Test
    void preservesCustomRankerAndAllowsOnlySuppliedAlternatives() {
        IPathRanker ranker = mock(IPathRanker.class);
        RankedPath first = mock(RankedPath.class);
        RankedPath preferred = mock(RankedPath.class);
        TreeSet<RankedPath> ranked = new TreeSet<>(Comparator.comparing(path -> path != first));
        assertNull(MovementDecisionPolicy.STANDARD.select(ranker, ranked));
        ranked.add(first);
        ranked.add(preferred);
        when(ranker.getBestPath(ranked)).thenReturn(preferred);
        assertSame(preferred, MovementDecisionPolicy.STANDARD.select(ranker, ranked));
        MovementDecisionPolicy alternate = (best, candidates) -> {
            assertThrows(UnsupportedOperationException.class, candidates::clear);
            return candidates.getFirst();
        };
        assertSame(first, alternate.select(ranker, ranked));
        MovementDecisionPolicy unknown = (best, candidates) -> mock(RankedPath.class);
        assertSame(preferred, unknown.select(ranker, ranked));
        MovementDecisionPolicy defer = (best, candidates) -> null;
        assertSame(preferred, defer.select(ranker, ranked));
    }
}
