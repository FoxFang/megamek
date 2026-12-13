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

import megamek.common.Player;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;

/** Sends the current game state to a joining player in the order expected by the client. */
final class TWCurrentInfoSender extends AbstractTWRuleHandler {
    TWCurrentInfoSender(TWGameManager gameManager) {
        super(gameManager);
    }

    void sendCurrentInfo(int connectionId) {
        var packetHelper = gameManager.getPacketHelper();
        gameManager.send(connectionId, packetHelper.createGameSettingsPacket());
        gameManager.send(connectionId, packetHelper.createPlanetaryConditionsPacket());

        Player player = getGame().getPlayer(connectionId);
        if (player == null) {
            return;
        }

        gameManager.send(connectionId, new Packet(PacketCommand.SENDING_MINEFIELDS, player.getMinefields()));

        if (getGame().getPhase().isLounge()) {
            gameManager.send(connectionId, gameManager.createMapSettingsPacket());
            gameManager.send(gameManager.createMapSizesPacket());
            // Send Entities *after* the Lounge Phase Change
            gameManager.send(connectionId, packetHelper.createPhaseChangePacket());
            // The lounge-built board (if any) must arrive after the phase change, so the joining client
            // already knows it is in the lounge when the board event fires (keeps the minimap closed)
            gameManager.lobbyBoardHandler().sendBoardToNewConnection(connectionId);
            sendEntities(connectionId, player);
        } else {
            gameManager.send(connectionId, packetHelper.createCurrentRoundNumberPacket());
            gameManager.send(connectionId, packetHelper.createBoardsPacket());
            gameManager.send(connectionId, gameManager.createAllReportsPacket(player));

            // Send entities *before* other phase changes.
            sendEntities(connectionId, player);

            gameManager.setPlayerDone(player, getGame().getEntitiesOwnedBy(player) <= 0);
            gameManager.send(connectionId, packetHelper.createPhaseChangePacket());
        }

        // LOUNGE triggers a Game.reset() on the client, which wipes out
        // the PlanetaryCondition, so resend
        if (getGame().getPhase().isLounge()) {
            gameManager.send(connectionId, packetHelper.createPlanetaryConditionsPacket());
        }

        if (getGame().getPhase().isFiring() ||
              getGame().getPhase().isTargeting() ||
              getGame().getPhase().isOffboard() ||
              getGame().getPhase().isPhysical()) {
            // can't go above, need board to have been sent
            gameManager.send(connectionId, packetHelper.createAttackPacket(getGame().getActionsVector(), false));
            gameManager.send(connectionId, packetHelper.createAttackPacket(getGame().getChargesVector(), true));
            gameManager.send(connectionId, packetHelper.createAttackPacket(getGame().getRamsVector(), true));
            gameManager.send(connectionId, packetHelper.createAttackPacket(getGame().getTeleMissileAttacksVector(), true));
        }

        // a player joining a scenario mid-way through a pre-game player-turn phase has no turn in an
        // order built before they connected; give them one now, and tell everyone the order changed.
        // The broadcast reaches the joiner too, so the per-connection copy below is skipped for them
        boolean turnOrderAlreadySent = new LateJoinTurnHandler(gameManager).giveTurnIfPhaseHasPassedThemBy(player);
        if (turnOrderAlreadySent) {
            gameManager.send(packetHelper.createTurnListPacket());
        }

        if (getGame().getPhase().usesTurns() && getGame().hasMoreTurns()) {
            if (!turnOrderAlreadySent) {
                gameManager.send(connectionId, packetHelper.createTurnListPacket());
            }
            gameManager.send(connectionId, packetHelper.createTurnIndexPacket(connectionId));
        } else if (!getGame().getPhase().isLounge() && !getGame().getPhase().isStartingScenario()) {
            gameManager.endCurrentPhase();
        }

        gameManager.send(connectionId, gameManager.createArtilleryPacket(player));
        gameManager.send(connectionId, gameManager.createFlarePacket());
        for (int boardId : getGame().getBoardIds()) {
            gameManager.send(connectionId, gameManager.createSpecialHexDisplayPacket(connectionId, boardId));
        }
        gameManager.send(connectionId, new TWBotPacketHandler(gameManager).createSettingsPacket());
        new ScanNotePrivacyHandler(gameManager).sendGroundObjectsTo(connectionId);
    }

    private void sendEntities(int connectionId, Player player) {
        Packet entities = gameManager.doBlind()
              ? gameManager.createFilteredFullEntitiesPacket(player, null)
              : gameManager.createFullEntitiesPacket();
        gameManager.send(connectionId, entities);
    }
}
