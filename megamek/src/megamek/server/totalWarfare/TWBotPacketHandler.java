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

import jakarta.annotation.Nullable;
import megamek.client.bot.AIType;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.common.Player;
import megamek.common.game.BotHonorReport;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.net.packets.Packet;

/** Handles bot settings registration and relays honor reports from bot players. */
final class TWBotPacketHandler extends AbstractTWRuleHandler {
    TWBotPacketHandler(TWGameManager gameManager) {
        super(gameManager);
    }

    void receiveSettings(@Nullable Player player, Packet packet) throws InvalidPacketDataException {
        if (player == null) {
            return;
        }
        var game = getGame();
        if (game.getBotSettings() == null) {
            game.setBotSettings(new HashMap<>());
        }
        game.getBotSettings().put(player.getName(), (BehaviorSettings) packet.getObject(0));
        // Saved bot types let the server restore the same AI and clients identify bots that accept unit orders.
        if (packet.getObject(1) instanceof AIType aiType) {
            game.recordBotType(player.getName(), aiType);
            gameManager.send(createSettingsPacket());
        }
    }

    void receiveHonorReport(@Nullable Player player, Packet packet) throws InvalidPacketDataException {
        if ((player != null) && player.isBot() && (packet.getObject(0) instanceof BotHonorReport report)) {
            gameManager.send(new Packet(PacketCommand.PRINCESS_DISHONORED, player.getId(), report));
        }
    }

    Packet createSettingsPacket() {
        // The receiver's serialization filter rejects the unmodifiable map returned by getBotTypes().
        return new Packet(PacketCommand.PRINCESS_SETTINGS, getGame().getBotSettings(),
              new HashMap<>(getGame().getBotTypes()));
    }
}
