/*
 * Copyright (C) 2022-2026 The MegaMek Team. All Rights Reserved.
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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import megamek.common.Player;
import megamek.common.Report;
import megamek.common.enums.GamePhase;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import org.junit.jupiter.api.Test;

class TWReportFilterTest {
    @Test
    void reconnectReplaysTheRedactionRecordedWhenTheReportWasSent() {
        TWGameManager manager = new TWGameManager();
        Game game = manager.getGame();
        game.setPhase(GamePhase.MOVEMENT);
        game.setRoundCount(1);
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        Player author = new Player(0, "Author");
        Player other = new Player(1, "Other");
        game.addPlayer(author.getId(), author);
        game.addPlayer(other.getId(), other);

        String secret = "private report data";
        Report report = new Report(3150, Report.PLAYER).add(secret, true);
        report.player = author.getId();
        manager.addReport(report);

        List<?> live = (List<?>) manager.createReportPacket(other).getObject(0);
        assertFalse(((Report) live.getFirst()).text().contains(secret));
        assertTrue(report.isObscuredRecipient(other.getName()));
        assertFalse(report.isObscuredRecipient(author.getName()));
        game.addReports(List.of(report));

        assertFalse(historyText(manager, other).contains(secret));
        assertTrue(historyText(manager, author).contains(secret));
    }

    private static String historyText(TWGameManager manager, Player player) {
        List<?> rounds = (List<?>) manager.createAllReportsPacket(player).getObject(0);
        List<?> reports = (List<?>) rounds.getLast();
        return ((Report) reports.getFirst()).text();
    }
}
