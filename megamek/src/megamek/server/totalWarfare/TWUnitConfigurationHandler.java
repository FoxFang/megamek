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

import jakarta.annotation.Nullable;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.ReportMessages;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.enums.ChargeLevel;
import megamek.common.enums.VariableRangeTargetingMode;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.MiscType;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.TrainAmmoSharing;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.net.packets.Packet;
import megamek.common.units.ActiveHeatSinkController;
import megamek.common.units.AutomaticEjectionRules;
import megamek.common.units.DirectionalTorsoMountRules;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.logging.MMLogger;
import megamek.server.ServerHelper;

/** Applies configuration commands to the server's authoritative copy of a unit. */
final class TWUnitConfigurationHandler extends AbstractTWRuleHandler {
    private static final MMLogger LOGGER = MMLogger.create(TWUnitConfigurationHandler.class);
    private static final MMLogger EQUIP_OFF_LOGGER = MMLogger.create(Mounted.EQUIP_OFF_DIAGNOSTIC_LOGGER);

    TWUnitConfigurationHandler(TWGameManager gameManager) {
        super(gameManager);
    }

    /**
     * receive and process an entity mode change packet
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntityModeChange(Packet packet, int connectionId) throws InvalidPacketDataException {
        int entityId = packet.getIntValue(0);
        int equipId = packet.getIntValue(1);
        int mode = packet.getIntValue(2);
        Entity entity = findOwnedEntity(entityId, connectionId);
        if (entity == null) {
            return;
        }

        Mounted<?> mounted = entity.getEquipment(equipId);

        if (mounted == null) {
            return;
        }

        EquipmentType equipmentType = mounted.getType();
        if (equipmentType == null) {
            EQUIP_OFF_LOGGER.debug("[EquipOff] {}: ignored mode change for equipment {} - its type cannot be resolved",
                  entity.getShortName(), equipId);
            return;
        }

        if (ServerHelper.isEcmDeactivationBlockedByStealth(entity, mounted, mode)) {
            String message = entity.getShortName() + ": " + mounted.getName()
                  + " cannot be deactivated while the stealth armor system is engaged or engaging";
            EQUIP_OFF_LOGGER.debug("[EquipOff] {}: rejected mode change - stealth armor is on or switching on",
                  entity.getShortName());
            gameManager.sendServerChat(connectionId, message);
            return;
        }

        if (ServerHelper.isStealthActivationBlockedByEcmShutdown(entity, mounted, mode)) {
            String message = entity.getShortName() + ": " + mounted.getName()
                  + " cannot be engaged while the ECM suite is deactivated or deactivating";
            EQUIP_OFF_LOGGER.debug("[EquipOff] {}: rejected mode change - no ECM suite will be operating next round",
                  entity.getShortName());
            gameManager.sendServerChat(connectionId, message);
            return;
        }

        if (ServerHelper.isSecondEcmSuiteActivation(entity, mounted, mode)) {
            String message = entity.getShortName() + ": " + mounted.getName()
                  + " cannot be used while another ECM suite is in use - a unit may use only one at a time"
                  + " (TM p.213)";
            EQUIP_OFF_LOGGER.debug("[EquipOff] {}: rejected mode change - another ECM suite is already in use",
                  entity.getShortName());
            gameManager.sendServerChat(connectionId, message);
            return;
        }

        try {
            if ((equipmentType instanceof MiscType miscType) && miscType.isBoobyTrap() && mode != 0
                  && entity.hasBoobyTrap()) {
                gameManager.sendServerChat("There is no turning back now...");
                entity.setBoobyTrapInitiated(true);
                mounted.setMode(mode);
                mounted.setModeSwitchable(false);
                gameManager.entityUpdate(entity.getId());
            }

            // Check for BA dumping body mounted missile launchers
            if ((entity instanceof BattleArmor) &&
                  (!mounted.isMissing()) &&
                  mounted.isBodyMounted() &&
                  (equipmentType instanceof WeaponType weaponType) &&
                  weaponType.hasFlag(WeaponType.F_MISSILE) &&
                  (mounted.getLinked() != null) &&
                  (mounted.getLinked().getUsableShotsLeft() > 0) &&
                  (mode <= 0)) {
                mounted.setPendingDump(mode == -1);
                // a mode change for ammo means dumping or hot loading
            } else if ((equipmentType instanceof AmmoType) &&
                  !equipmentType.hasInstantModeSwitch() &&
                  (mode < 0 || mode == 0 && mounted.isPendingDump())) {
                mounted.setPendingDump(mode == -1);
            } else if ((equipmentType instanceof WeaponType) && mounted.isDWPMounted() && (mode <= 0)) {
                mounted.setPendingDump(mode == -1);
            } else {
                if (mounted.setMode(mode)) {
                    EQUIP_OFF_LOGGER.debug("[EquipOff] {}: {} mode change to index {} received - "
                                + "current mode now '{}', pending mode '{}'",
                          entity.getShortName(), mounted.getName(), mode, mounted.curMode().getName(),
                          mounted.pendingMode().getName());
                } else {
                    String message = entity.getShortName() +
                          ": " +
                          mounted.getName() +
                          ": " +
                          entity.getLocationName(mounted.getLocation()) +
                          " trying to compensate";
                    LOGGER.error(message);
                    gameManager.sendServerChat(message);
                    entity.setGameOptions();

                    if (!mounted.setMode(mode)) {
                        message = entity.getShortName() +
                              ": " +
                              mounted.getName() +
                              ": " +
                              entity.getLocationName(mounted.getLocation()) +
                              " unable to compensate";
                        LOGGER.error(message);
                        gameManager.sendServerChat(message);
                    }
                }
            }

        } catch (Exception exception) {
            LOGGER.error("", exception);
        }
    }

    /**
     * receive and process an entity charge change packet
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntityChargeChange(Packet packet, int connectionId) throws InvalidPacketDataException {
        int entityId = packet.getIntValue(0);
        int equipId = packet.getIntValue(1);
        int chargeInt = packet.getIntValue(2);
        Entity entity = findOwnedEntity(entityId, connectionId);
        if (entity == null) {
            return;
        }

        Mounted<?> mounted = entity.getEquipment(equipId);

        if (mounted == null) {
            return;
        }

        EquipmentType equipmentType = mounted.getType();
        if (equipmentType == null) {
            EQUIP_OFF_LOGGER.debug("[EquipOff] {}: ignored charge change for equipment {} - its type cannot be "
                        + "resolved",
                  entity.getShortName(), equipId);
            return;
        }

        if (!equipmentType.hasFlag(WeaponType.F_BOMBAST_LASER)) {
            return;
        }

        if (chargeInt == 1) {
            mounted.setChargeState(ChargeLevel.CHARGING);
        } else if (chargeInt == 0) {
            mounted.setChargeState(ChargeLevel.CHARGE_NONE);
        }
    }

    /**
     * Receive and process an Entity Sensor Change Packet
     *
     * @param c         the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntitySensorChange(Packet c, int connectionId) throws InvalidPacketDataException {
        int entityId = c.getIntValue(0);
        int sensorId = c.getIntValue(1);
        Entity e = getGame().getEntity(entityId);
        if (e != null) {
            e.setNextSensor(e.getSensors().elementAt(sensorId));
        }
    }

    /**
     * Receive and process an Entity Heat Sinks Change Packet
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntitySinksChange(Packet packet, int connectionId) throws InvalidPacketDataException {
        int entityId = packet.getIntValue(0);
        int numSinks = packet.getIntValue(1);
        Entity entity = getGame().getEntity(entityId);
        if ((entity instanceof ActiveHeatSinkController heatSinkController) && (connectionId == entity.getOwnerId())) {
            heatSinkController.setActiveSinksNextRound(numSinks);
        }
    }

    /**
     * receive and process an entity nova network mode change packet
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntityNovaNetworkModeChange(Packet packet, int connectionId) throws InvalidPacketDataException {
        try {
            int entityId = packet.getIntValue(0);
            String networkID = packet.getStringValue(1);
            Entity entity = findOwnedEntity(entityId, connectionId);
            if (entity == null) {
                return;
            }
            // FIXME: Greg: This can result in setting the network to link to hostile units. However, it should be
            //  caught by both the isMemberOfNetwork test from the c3 module as well as by the clients possible input.
            entity.setNewRoundNovaNetworkString(networkID);
            // Trigger entity update to refresh BV display in lobby
            gameManager.entityUpdate(entityId);
        } catch (Exception ex) {
            LOGGER.error("", ex);
        }
    }

    /**
     * Turns one unit's automatic ejection on or off at its owner's request.
     * <p>
     * The server decides on its own copy of the unit whether a crew is thrown clear, so a change made only on the
     * client would be ignored when the moment came. Only the owner may make it, and only BattleMeks and aerospace
     * units carry the setting at all.
     *
     * @param packet    the packet holding the unit id and the new setting
     * @param connectionId the connection the packet arrived on
     */
    void receiveEntityEjectionSettingChange(Packet packet, int connectionId) {
        try {
            int entityId = packet.getIntValue(0);
            boolean shouldEject = (Boolean) packet.getObject(1);
            Entity entity = findOwnedEntity(entityId, connectionId);
            if (entity == null) {
                LOGGER.warn("Dropping an ejection setting change for unit id {}: the sender does not own it",
                      entityId);
                return;
            }

            if (!AutomaticEjectionRules.setAutomaticEjection(entity, shouldEject)) {
                LOGGER.warn("Dropping an ejection setting change for {}: it has no ejection system",
                      entity.getDisplayName());
                return;
            }

            // INFO, not DEBUG: this changes whether a crew lives or dies, and a playtest has to be able to
            // confirm the setting reached the server without attaching a debugger.
            LOGGER.info("[EnvironmentalSealing] {}: automatic ejection set to {} by its owner",
                  entity.getDisplayName(), shouldEject);
            gameManager.entityUpdate(entityId);
        } catch (Exception exception) {
            LOGGER.error("Error processing an automatic ejection setting change", exception);
        }
    }

    /**
     * Receive and process a Variable Range Targeting mode change packet (BMM pg. 86). Sets the pending mode on the
     * entity, which will be applied at the start of the next round.
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet
     */
    void receiveEntityVariableRangeModeChange(Packet packet, int connectionId) {
        try {
            int entityId = packet.getIntValue(0);
            VariableRangeTargetingMode mode = (VariableRangeTargetingMode) packet.getObject(1);
            Entity entity = findOwnedEntity(entityId, connectionId);
            if (entity == null) {
                return;
            }

            if (!entity.hasVariableRangeTargeting()) {
                return;
            }

            entity.setPendingVariableRangeTargetingMode(mode);
            gameManager.entityUpdate(entityId);
        } catch (Exception ex) {
            LOGGER.error("Error processing Variable Range Targeting mode change", ex);
        }
    }

    /**
     * receive and process an entity mounted facing change packet
     *
     * @param c         the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntityMountedFacingChange(Packet c, int connectionId) throws InvalidPacketDataException {
        int entityId = c.getIntValue(0);
        int equipId = c.getIntValue(1);
        int facing = c.getIntValue(2);
        Entity e = findOwnedEntity(entityId, connectionId);
        if (e == null) {
            return;
        }
        Mounted<?> m = e.getEquipment(equipId);

        if (m == null) {
            return;
        }
        // A Directional Torso Mount (BMM p.83) stores its facing separately and validates legal facings by mount type.
        if (m.hasDirectionalTorsoMount() && (e instanceof Mek directionalMek)) {
            DirectionalTorsoMountRules.applyMountFacing(directionalMek, equipId, facing);
        } else {
            m.setFacing(facing);
        }
        // Tell the clients. Without this the facing changed only on the server and on the client that sent it,
        // so nobody else saw the turret move and the sender's own board kept the old facing until some other
        // update happened to redraw the unit.
        gameManager.entityUpdate(entityId);
    }

    /**
     * receive and process an entity called shot change packet
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntityCalledShotChange(Packet packet, int connectionId) throws InvalidPacketDataException {
        int entityId = packet.getIntValue(0);
        int equipId = packet.getIntValue(1);
        int calledShot = packet.getIntValue(2);
        Entity entity = findOwnedEntity(entityId, connectionId);
        if (entity == null) {
            return;
        }
        Mounted<?> mounted = entity.getEquipment(equipId);

        if (mounted == null) {
            return;
        }
        mounted.getCalledShot().setCall(calledShot);
    }

    /**
     * receive and process an entity system mode change packet
     *
     * @param c         the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntitySystemModeChange(Packet c, int connectionId) throws InvalidPacketDataException {
        int entityId = c.getIntValue(0);
        int equipId = c.getIntValue(1);
        int mode = c.getIntValue(2);
        Entity e = findOwnedEntity(entityId, connectionId);
        if (e == null) {
            return;
        }
        if ((e instanceof Mek) && (equipId == Mek.SYSTEM_COCKPIT)) {
            ((Mek) e).setCockpitStatus(mode);
        }
    }

    /**
     * Receive a packet that contains an Entity ammo change
     *
     * @param packet    the packet to be processed
     * @param connectionId the id for connection that received the packet.
     */
    void receiveEntityAmmoChange(Packet packet, int connectionId) throws InvalidPacketDataException {
        int entityId = packet.getIntValue(0);
        int weaponId = packet.getIntValue(1);
        int ammoId = packet.getIntValue(2);
        int ammoCarrierId = packet.getIntValue(3);
        int reason = packet.getIntValue(4);
        Entity shooter = getGame().getEntity(entityId);

        // Did we receive a request for a valid Entity?
        if (shooter == null) {
            LOGGER.error("Could not find entity# {}", entityId);
            return;
        }
        Player player = getGame().getPlayer(connectionId);
        if ((player != null) && (shooter.getOwner() != player)) {
            LOGGER.error("Player {} does not own the entity {}", player.getName(), shooter.getDisplayName());
            return;
        }

        // The ammo may be carried by a directly connected trailer rather than by the firing unit itself. Resolve
        // the bin against its own carrier, but never trust the client about which unit that is allowed to be.
        Entity ammoCarrier = (ammoCarrierId == entityId) ? shooter : getGame().getEntity(ammoCarrierId);
        if (ammoCarrier == null) {
            LOGGER.error("Could not find ammo carrier# {}", ammoCarrierId);
            return;
        }
        if (!TrainAmmoSharing.canShareAmmoWith(shooter, ammoCarrier)) {
            LOGGER.error("Entity {} may not draw ammo from {}",
                  shooter.getDisplayName(),
                  ammoCarrier.getDisplayName());
            return;
        }

        // Make sure that the entity has the given equipment. Both indices come from the client, so resolve them
        // through the type-checked accessors rather than casting whatever equipment sits at that index.
        WeaponMounted weaponMounted = shooter.getWeapon(weaponId);
        AmmoMounted selectedAmmo = ammoCarrier.getAmmo(ammoId);
        AmmoMounted oldAmmo = (weaponMounted == null) ? null : weaponMounted.getLinkedAmmo();
        if (selectedAmmo == null) {
            LOGGER.error("Entity {} does not have ammo #{}", ammoCarrier.getDisplayName(), ammoId);
            return;
        }
        if (weaponMounted == null) {
            LOGGER.error("Entity {} does not have weapon #{}", shooter.getDisplayName(), weaponId);
            return;
        }
        if (weaponMounted.getType().getAmmoType() == AmmoType.AmmoTypeEnum.NA) {
            LOGGER.error("Item #{} of entity {} is a {} and does not use ammo.",
                  weaponId,
                  shooter.getDisplayName(),
                  weaponMounted.getName());
            return;
        }
        if (weaponMounted.getType().hasFlag(WeaponType.F_ONE_SHOT) && !weaponMounted.getType()
              .hasFlag(WeaponType.F_DOUBLE_ONE_SHOT)) {
            LOGGER.error("Item #{} of entity {} is a {} and cannot use external ammo.",
                  weaponId,
                  shooter.getDisplayName(),
                  weaponMounted.getName());
            return;
        }

        // Load the weapon.
        shooter.loadWeapon(weaponMounted, selectedAmmo);

        // Report the change, if reason is provided and it's not already being used.
        if (reason != 0 && oldAmmo != selectedAmmo) {
            Report ammoChangeReport = new Report(1500);
            ammoChangeReport.subject = entityId;
            ammoChangeReport.addDesc(shooter);
            ammoChangeReport.add(selectedAmmo.getShortName());
            ammoChangeReport.add(ReportMessages.getString(String.valueOf(reason)));
            addReport(ammoChangeReport);
        }
    }

    private @Nullable Entity findOwnedEntity(int entityId, int connectionId) {
        Entity entity = getGame().getEntity(entityId);
        return (entity != null && entity.getOwner() == getGame().getPlayer(connectionId)) ? entity : null;
    }
}
