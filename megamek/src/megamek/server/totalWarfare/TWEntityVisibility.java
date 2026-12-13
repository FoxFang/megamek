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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;

import megamek.common.ECMInfo;
import megamek.common.LosEffects;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeECM;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.common.units.ReconCameraRules;
import megamek.common.units.UnitTargetPair;

/** Evaluates Total Warfare entity visibility and sensor detection for the current game. */
final class TWEntityVisibility {
    private final Game game;

    TWEntityVisibility(Game game) {
        this.game = game;
    }

    /**
     * Returns a vector of which players can see the given entity, optionally allowing for sensors to count.
     *
     * @param entity     The entity to check visibility for
     * @param useSensors A flag that determines whether sensors are allowed
     *
     * @return A vector of the players who can see the entity
     */
    Vector<Player> whoCanSee(Entity entity, boolean useSensors, Map<UnitTargetPair, LosEffects> losCache) {
        if (losCache == null) {
            losCache = new HashMap<>();
        }
        // Sometimes Null entities are sent to this
        if (entity == null) {
            return new Vector<>();
        }

        List<ECMInfo> allECMInfo = useSensors ? sensorECMInfo() : null;

        boolean bTeamVision = game.getOptions().booleanOption(OptionsConstants.ADVANCED_TEAM_VISION);
        List<Entity> vEntities = game.getEntitiesVector();

        Vector<Player> vCanSee = new Vector<>();
        vCanSee.addElement(entity.getOwner());
        if (bTeamVision) {
            addTeammates(vCanSee, entity.getOwner());
        }

        // Deal with special states
        for (Player player : game.getPlayersList()) {
            // Deal with players who can see all.
            if (player.canIgnoreDoubleBlind() && !vCanSee.contains(player)) {
                vCanSee.addElement(player);
            }
            // Players on a team who have a unit that observed this entity's off-board shots
            // can see it.
            if (entity.isOffBoard() && entity.isOffBoardObserved(player.getTeam()) && !vCanSee.contains(player)) {
                vCanSee.addElement(player);
            }
        }
        // A Recon Camera's whole side sees what the camera spotted this turn (TO:AUE p.150)
        for (Player player : ReconCameraRules.playersSeeingThroughCameras(game, entity)) {
            if (!vCanSee.contains(player)) {
                vCanSee.addElement(player);
            }
        }

        // If the entity is hidden, skip; no one else will be able to see it.
        if (entity.isHidden()) {
            return vCanSee;
        }
        for (Entity spotter : vEntities) {
            // Certain conditions make the spotter ineligible
            if (!spotter.isActive() || spotter.isOffBoard() || vCanSee.contains(spotter.getOwner())) {
                continue;
            }
            LosEffects los = cachedLos(spotter, entity, losCache);
            if (Compute.canSee(game, spotter, entity, useSensors, los, allECMInfo)) {
                if (!vCanSee.contains(spotter.getOwner())) {
                    vCanSee.addElement(spotter.getOwner());
                }
                if (bTeamVision) {
                    addTeammates(vCanSee, spotter.getOwner());
                }
                addObservers(vCanSee);
            }
        }
        return vCanSee;
    }

    /**
     * Determine which players can detect the given entity with sensors. Because recomputing ECM and LosEffects
     * frequently can get expensive, this data can be cached and passed in.
     *
     * @param entity     The Entity being detected.
     * @param allECMInfo Cached ECMInfo for all Entities in the game.
     * @param losCache   Cached LosEffects for particular Entity/Targetable pairs. Can be passed in null.
     *
     * @return Vector of {@link Player}'s
     */
    Vector<Player> whoCanDetect(Entity entity, List<ECMInfo> allECMInfo,
          Map<UnitTargetPair, LosEffects> losCache) {
        if (losCache == null) {
            losCache = new HashMap<>();
        }

        boolean bTeamVision = game.getOptions().booleanOption(OptionsConstants.ADVANCED_TEAM_VISION);
        List<Entity> vEntities = game.getEntitiesVector();

        Vector<Player> vCanDetect = new Vector<>();

        // If the entity is hidden, skip; no one else will be able to detect it
        if (entity.isHidden() || entity.isOffBoard()) {
            return vCanDetect;
        }

        for (Entity spotter : vEntities) {
            if (!spotter.isActive() || spotter.isOffBoard() || vCanDetect.contains(spotter.getOwner())
                  || !game.onTheSameBoard(entity, spotter)) {
                continue;
            }
            LosEffects los = cachedLos(spotter, entity, losCache);
            if (Compute.inSensorRange(game, los, spotter, entity, allECMInfo)) {
                if (!vCanDetect.contains(spotter.getOwner())) {
                    vCanDetect.addElement(spotter.getOwner());
                }
                if (bTeamVision) {
                    addTeammates(vCanDetect, spotter.getOwner());
                }
                addObservers(vCanDetect);
            }
        }

        return vCanDetect;
    }

    /**
     * Adds teammates of a player to the Vector. Utility function for whoCanSee.
     */
    private void addTeammates(Vector<Player> vector, Player player) {
        List<Player> playersVector = game.getPlayersList();
        for (Player p : playersVector) {
            if (!player.isEnemyOf(p) && !vector.contains(p)) {
                vector.addElement(p);
            }
        }
    }

    /**
     * Adds observers to the Vector. Utility function for whoCanSee.
     */
    private void addObservers(Vector<Player> vector) {
        List<Player> playersVector = game.getPlayersList();
        for (Player p : playersVector) {
            if (p.isObserver() && !vector.contains(p)) {
                vector.addElement(p);
            }
        }
    }

    /**
     * Filters an entity vector according to LOS
     */
    List<Entity> filterEntities(Player pViewer, List<Entity> vEntities,
          Map<UnitTargetPair, LosEffects> losCache) {
        if (losCache == null) {
            losCache = new HashMap<>();
        }
        Vector<Entity> vCanSee = new Vector<>();
        Vector<Entity> vMyEntities = new Vector<>();
        boolean bTeamVision = game.getOptions().booleanOption(OptionsConstants.ADVANCED_TEAM_VISION);

        // If they can see all, return the input list
        if (pViewer.canIgnoreDoubleBlind()) {
            return vEntities;
        }

        List<ECMInfo> allECMInfo = sensorECMInfo();

        // If they're an observer, they can see anything seen by any enemy.
        if (pViewer.isObserver()) {
            vMyEntities.addAll(vEntities);
            for (Entity a : vMyEntities) {
                for (Entity b : vMyEntities) {
                    if (a.isEnemyOf(b) && Compute.canSee(game, b, a, true, null, allECMInfo)) {
                        addVisibleEntity(vCanSee, a);
                        break;
                    }
                }
            }
            return vCanSee;
        }

        // If they aren't an observer and can't see all, create the list of
        // "friendly" units.
        for (Entity e : vEntities) {
            if ((e.getOwner() == pViewer) || (bTeamVision && !e.getOwner().isEnemyOf(pViewer))) {
                vMyEntities.addElement(e);
            }
        }

        // Then, break down the list by whether they're friendly,
        // or whether any friendly unit can see them.
        for (Entity entity : vEntities) {
            // If it's their own unit, obviously, they can see it.
            if (vMyEntities.contains(entity)) {
                addVisibleEntity(vCanSee, entity);
                continue;
            } else if (entity.isHidden()) {
                // If it's NOT friendly and is hidden, they can't see it, period.
                // LOS doesn't matter.
                continue;
            } else if (entity.isOffBoardObserved(pViewer.getTeam())) {
                // if it's hostile and has been observed for counter-battery fire, we can "see"
                // it
                addVisibleEntity(vCanSee, entity);
                continue;
            } else if (ReconCameraRules.playersSeeingThroughCameras(game, entity).contains(pViewer)) {
                // a Recon Camera on the viewer's side spotted it this turn (TO:AUE p.150)
                addVisibleEntity(vCanSee, entity);
                continue;
            }

            for (Entity spotter : vMyEntities) {

                // If they're off-board, skip it; they can't see anything.
                if (spotter.isOffBoard()) {
                    continue;
                }

                LosEffects los = cachedLos(spotter, entity, losCache);
                // Otherwise, if they can see the entity in question
                if (Compute.canSee(game, spotter, entity, true, los, allECMInfo)) {
                    addVisibleEntity(vCanSee, entity);
                    break;
                }

                // If this unit has ECM, players with units affected by the ECM
                // will need to know about this entity, even if they can't see
                // it. Otherwise, the client can't properly report things
                // like to-hits.
                if ((entity.getECMRange() > 0) && (entity.getPosition() != null) && (spotter.getPosition() != null)) {
                    int ecmRange = entity.getECMRange();
                    Coords pos = entity.getPosition();
                    if (pos.distance(spotter.getPosition()) <= ecmRange) {
                        addVisibleEntity(vCanSee, entity);
                    }
                }
            }
        }

        return vCanSee;
    }

    /**
     * Recursive method to add an <code>Entity</code> and all of its transported units to the list of units visible to a
     * particular player. It is important to ensure that if a unit is in the list of visible units then all of its
     * transported units (and their transported units, and so on) are also considered visible, otherwise it can lead to
     * issues. This method also ensures that no duplicate Entities are added.
     *
     * @param vCanSee A collection of units that can be seen
     * @param e       An Entity that is seen and needs to be added to the collection of seen entities. All of
     */
    private void addVisibleEntity(Vector<Entity> vCanSee, Entity e) {
        if (!vCanSee.contains(e)) {
            vCanSee.add(e);
        }
        for (Entity transported : e.getLoadedUnits()) {
            addVisibleEntity(vCanSee, transported);
        }
    }

    List<ECMInfo> sensorECMInfo() {
        return game.getOptions().booleanOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS)
              ? ComputeECM.computeAllEntitiesECMInfo(game.getEntitiesVector())
              : null;
    }

    private LosEffects cachedLos(Entity spotter, Entity target, Map<UnitTargetPair, LosEffects> losCache) {
        UnitTargetPair pair = new UnitTargetPair(spotter, target);
        LosEffects los = losCache.get(pair);
        if (los == null) {
            los = LosEffects.calculateLOS(game, spotter, target);
            losCache.put(pair, los);
        }
        return los;
    }
}
