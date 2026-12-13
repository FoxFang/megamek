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

import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import megamek.common.Player;
import megamek.common.Report;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/** Applies double-blind report rules to live reports and to the history sent on reconnect. */
final class TWReportFilter {
    private static final MMLogger LOGGER = MMLogger.create(TWReportFilter.class);

    private final Game game;
    private final boolean doubleBlind;

    TWReportFilter(Game game, boolean doubleBlind) {
        this.game = game;
        this.doubleBlind = doubleBlind;
    }

    /**
     * Filter a {@link Report} <code>Vector</code> for double-blind.
     *
     * @param originalReportVector the original <code>Vector<Report></code>
     * @param p                    the <code>Player</code> who should see stuff only visible to him
     *
     * @return the <code>Vector<Report></code> with stuff only Player p can see
     */
    Vector<Report> filterCurrentReports(Vector<Report> originalReportVector, Player p) {
        // If no double-blind, no filtering to do
        if (!doubleBlind) {
            return new Vector<>(originalReportVector);
        }
        // But if it is, then filter everything properly.
        Vector<Report> filteredReportVector = new Vector<>();
        for (Report r : originalReportVector) {
            Report filteredReport = filterReport(r, p, false);
            if (filteredReport != null) {
                filteredReportVector.addElement(filteredReport);
            }
        }
        return filteredReportVector;
    }

    /**
     * Filter a single report so that the correct double-blind obscuration takes place. To mark a message as "this
     * should be visible to anyone seeing this entity" set r.subject to the entity id to mark a message as "only visible
     * to the player" set r.player to that player's id and set r.type to Report.PLAYER to mark a message as visible to
     * all, set r.type to Report.PUBLIC
     *
     * @param r         the Report to filter
     * @param p         the Player that we are going to send the filtered report to
     * @param omitCheck boolean indicating that this report happened in the past, so we no longer have access to the
     *                  Player
     *
     * @return a new Report, which has possibly been obscured
     */
    private Report filterReport(Report r, Player p, boolean omitCheck) {
        if ((r.subject == Entity.NONE) && (r.type != Report.PLAYER) && (r.type != Report.PUBLIC)) {
            // Reports that don't have a subject should be public.
            LOGGER.info("Attempting to filter a Report object that is not public yet but has no subject. messageId: {}",
                  r.messageId);
            return r;
        }
        if ((r.type == Report.PUBLIC) || ((p == null) && !omitCheck)) {
            return r;
        }
        Entity entity = game.getEntity(r.subject);
        if (entity == null) {
            entity = game.getOutOfGameEntity(r.subject);
        }
        Player owner = null;
        if (entity != null) {
            owner = entity.getOwner();
            // off board (Artillery) units get treated as public messages
            if (entity.isOffBoard()) {
                return r;
            }
        }

        if ((r.type != Report.PLAYER) && !omitCheck && ((entity == null) || (owner == null))) {
            LOGGER.error(
                  "Attempting to filter a report object that is not public but has a subject ({}) with owner ({}).\n\tmessageId: {}",
                  entity,
                  owner,
                  r.messageId);
            return r;
        }

        boolean shouldObscure = omitCheck ||
              ((entity != null) && !entity.hasSeenEntity(p)) ||
              ((r.type == Report.PLAYER) && (p.getId() != r.player));
        // If suppressing double-blind messages, don't send this report at all.
        if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_SUPPRESS_ALL_DB_MESSAGES) && shouldObscure) {
            // Mark the original report to indicate it was filtered
            if (p != null) {
                r.addObscuredRecipient(p.getName());
            }
            return null;
        }
        Report copy = new Report(r);
        // Otherwise, obscure data in the report
        for (int j = 0; j < copy.dataCount(); j++) {
            if (shouldObscure) {
                // This report should be obscured
                if (r.isValueObscured(j)) {
                    copy.hideData(j);
                    // Mark the original report to indicate which players
                    // received an obscured version of it.
                    if (p != null) {
                        r.addObscuredRecipient(p.getName());
                    }
                }
            }
        }

        if (shouldObscure) {
            copy.obscureImg();
        }

        return copy;
    }

    /**
     * @return a vector which has as its keys the round number and as its elements vectors that contain all the reports
     *       for the specified player that round. The reports returned this way are properly filtered for double-blind.
     */
    List<List<Report>> filterPastReports(List<List<Report>> pastReports, Player p) {
        // Only actually bother with the filtering if double-blind is in effect.
        if (!doubleBlind) {
            return pastReports;
        }
        // Perform filtering
        List<List<Report>> filteredReports = new ArrayList<>();
        for (List<Report> roundReports : pastReports) {
            List<Report> filteredRoundReports = new ArrayList<>();
            for (Report r : roundReports) {
                if (r.isObscuredRecipient(p.getName())) {
                    r = filterReport(r, null, true);
                }
                if (r != null) {
                    filteredRoundReports.add(r);
                }
            }
            filteredReports.add(filteredRoundReports);
        }
        return filteredReports;
    }
}
