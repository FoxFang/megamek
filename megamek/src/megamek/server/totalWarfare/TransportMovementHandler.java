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

import megamek.common.Report;
import megamek.common.bays.Bay;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.equipment.*;
import megamek.common.game.GameTurn;
import megamek.common.moves.MountPathHelper;
import megamek.common.moves.MoveStep;
import megamek.common.options.OptionsConstants;
import megamek.common.turns.SpecificEntityTurn;
import megamek.common.units.*;
import megamek.logging.MMLogger;

/** Resolves passenger and cargo steps while the path handler retains control of movement sequencing. */
final class TransportMovementHandler extends AbstractTWRuleHandler {
    private static final MMLogger logger = MMLogger.create(TransportMovementHandler.class);

    TransportMovementHandler(TWGameManager gameManager) {
        super(gameManager);
    }

    void load(Entity entity, MoveStep step, Coords curPos, int curBoardId) {
        Entity loaded = step.resolvePassenger(getGame(), entity, curPos, curBoardId);
        if (loaded == null) {
            logger.error("Could not find an eligible passenger for {} in {}", entity.getShortName(), curPos);
        } else {
            gameManager.loadUnit(entity, loaded, loaded.getTargetBay());
        }
    }

    /** A successful mount ends movement immediately. */
    boolean mount(Entity entity, MoveStep step) {
        Targetable targetToMountInto = step.getTarget(getGame());
        if (targetToMountInto instanceof Entity entityToMountInto) {
            if (!entityToMountInto.canLoad(entity)) {
                // Something is fishy in Denmark.
                logger.error("(Mounted) {} can not load {}",
                             entityToMountInto.getShortName(),
                             entity.getShortName());
            } else {
                // Have the indicated unit load this unit.
                entity.setDone(true);
                gameManager.loadUnit(entityToMountInto, entity, entity.getTargetBay());
                Bay currentBay = entityToMountInto.getBay(entity);
                if ((currentBay != null) && (Compute.d6(2) == 2)) {
                    damageDoor(entity, currentBay);
                }
                // Stop looking.
                gameManager.entityUpdate(entityToMountInto.getId());
                return true;
            }
        }
        return false;
    }

    private void damageDoor(Entity entity, Bay bay) {
        Report report = new Report(9390);
        report.subject = entity.getId();
        report.indent(1);
        report.add(bay.getTransporterType());
        addReport(report);
        bay.destroyDoorNext();
    }

    void pickUp(Entity entity, MoveStep step, EntityMovementType overallMoveType) {
        var carryableObjects = getGame().getGroundObjects(step.getPosition());
        carryableObjects.addAll(getGame().getEntitiesVector(step.getPosition())
                                         .stream()
                                         .filter(entity::canPickupCarryableObject)
                                         .toList());
        Integer cargoPickupIndex;

        // if there's only one object on the ground, let's just get that one and ignore
        // any parameters
        if (carryableObjects.size() == 1) {
            cargoPickupIndex = 0;
        } else {
            cargoPickupIndex = step.getAdditionalData(MoveStep.CARGO_PICKUP_KEY);
        }

        Integer cargoPickupLocation = step.getAdditionalData(MoveStep.CARGO_LOCATION_KEY);

        // there have to be objects on the ground, and we have to be trying to pick up one of them
        if ((!carryableObjects.isEmpty()) && (cargoPickupIndex != null) && (cargoPickupIndex >= 0) && (
                cargoPickupIndex
                < carryableObjects.size())) {

            ICarryable pickupTarget = carryableObjects.get(cargoPickupIndex);
            // FIXME #7640: Update once we can properly specify any transporter an entity has, and properly load into that transporter.
            if (entity.maxGroundObjectTonnage() >= pickupTarget.getTonnage() || ((entity.getTransports()
                                                                                        .size() > (Integer.MAX_VALUE - cargoPickupLocation)) && (entity.getTransports()
                                                                                                                                                       .get(Integer.MAX_VALUE - cargoPickupLocation) instanceof ExternalCargo externalCargo
                                                                                                                                                 && externalCargo.canLoadCarryable(
                    pickupTarget)))) {
                pickupTarget.processPickupStep(step, cargoPickupLocation, gameManager, entity, overallMoveType);
            } else {
                logger.warn(
                        "{} attempted to pick up object but it is too heavy. Carry capacity: {}, object weight: {}",
                        entity.getShortName(),
                        entity.maxGroundObjectTonnage(),
                        pickupTarget.getTonnage());
            }
        } else {
            logger.warn("{} attempted to pick up non existent object at coords {}, index {}",
                        entity.getShortName(),
                        step.getPosition(),
                        cargoPickupIndex);
        }
    }

    /** A missing cargo item aborts the path. */
    boolean drop(Entity entity, MoveStep step, boolean isLastStep) {
        Integer cargoLocation = step.getAdditionalData(MoveStep.CARGO_LOCATION_KEY);
        ICarryable cargo = null;

        // if we're not supplied a specific location, then the assumption is we only have one piece of cargo,
        // and we're going to just drop that one
        if (cargoLocation == null) {
            cargo = entity.getDistinctCarriedObjects().getFirst();
        } else if (entity.getCarriedObject(cargoLocation) != null) {
            cargo = entity.getCarriedObject(cargoLocation);
        } else if ((cargoLocation >= 0) && (Integer.MAX_VALUE - cargoLocation < entity.getTransports()
                                                                                      .size())) {
            // FIXME #7640: Update once we can properly specify any transporter an entity has, and properly load into that transporter.
            Transporter transporter = entity.getTransports().get(Integer.MAX_VALUE - cargoLocation);
            if (transporter instanceof ExternalCargo externalCargo) {
                cargo = externalCargo.getCarryables().stream().findFirst().orElse(null);
            }
        }
        if (cargo == null) {
            logger.error("No cargo to drop at location {}", cargoLocation);
            return false;
        }

        cargo = CarriedUnitRelinker.currentInstanceOf(getGame(), cargo);
        entity.dropCarriedObject(cargo, isLastStep);
        boolean cargoUnloaded = true;
        if (cargo instanceof Entity carriedEntity) {
            cargoUnloaded = gameManager.unloadUnit(entity,
                  carriedEntity,
                  step.getPosition(),
                  step.getFacing(),
                  step.getElevation());
            if (cargoUnloaded) {
                logger.info("{} dropped {} at {}",
                      entity.getShortName(),
                      carriedEntity.getShortName(),
                      step.getPosition().toFriendlyString());
            } else {
                logger.error("{} could not drop {} at {}: none of its transporters holds that unit",
                      entity.getShortName(),
                      carriedEntity.getShortName(),
                      step.getPosition().toFriendlyString());
            }
        }


        boolean cargoDestroyed = false;

        if (cargoUnloaded && !isLastStep) {
            cargoDestroyed = gameManager.damageCargo(step.isFlying() || step.isJumping(), entity, cargo);
        }

        // note that this should not be moved into the "!isLastStep" block above as cargo may be either
        // unloaded peacefully or dumped on the move
        if (cargoUnloaded && !cargoDestroyed) {
            if (cargo instanceof ObjectiveMarker objectiveMarker) {
                // only one objective fits in a hex
                new ObjectiveCarryHandler(gameManager)
                      .placeDroppedObjective(entity, step.getPosition(), objectiveMarker);
            } else if (cargo instanceof GroundObject) {
                getGame().placeGroundObject(step.getPosition(), cargo);
            }

            Report report = new Report(2514);
            report.subject = entity.getId();
            report.add(entity.getDisplayName());
            report.add(cargo.generalName());
            report.add(step.getPosition().toFriendlyString());
            addReport(report);

            // a drop changes board state. Send an update for the overall ground object
            // list.
            if (cargo instanceof GroundObject) {
                gameManager.sendGroundObjectUpdate();
            } else if (cargo instanceof Entity) {
                gameManager.send(gameManager.getPacketHelper().createTurnListPacket());
            }
        }
        return true;
    }

    /** Returns whether another unloading turn was inserted for this carrier. */
    boolean unload(Entity entity, MoveStep step, Coords curPos, int curFacing) {
        boolean dropshipStillUnloading = false;
        Report report;
        Targetable unloaded = step.getTarget(getGame());
        Bay currentBay = (unloaded instanceof Entity ulEntity) ? entity.getBay(ulEntity) : null;
        Coords unloadPos = curPos;
        int unloadFacing = curFacing;

        // If the step has a targetPosition, use that
        if (step.getTargetPosition() != null) {
            unloadPos = step.getTargetPosition();
            // A unit dismounting a Small Craft or DropShip chooses its facing (TW p.91); otherwise it faces
            // away from the carrier
            unloadFacing = MountPathHelper.dismountFacing(curPos, unloadPos,
                  step.getAdditionalData(MoveStep.UNLOAD_FACING_KEY));
        }

        if (!gameManager.unloadUnit(entity, unloaded, unloadPos, unloadFacing, step.getElevation())) {
            logger.error("Server was told to unload {} from {} into {}",
                         unloaded.getDisplayName(),
                         entity.getDisplayName(),
                         curPos.getBoardNum());
        } else {
            // Report unloading; anyone who can see the carrier should see the new unit too.
            report = new Report(2514);
            report.subject = unloaded.getId();
            report.add(entity.getDisplayName());
            report.add(unloaded.generalName());
            report.add(unloadPos.toFriendlyString());
            addReport(report);

            // Report glider wings landing safely (IO p.85)
            if ((entity instanceof VTOL) && (unloaded instanceof Infantry)) {
                Infantry infantry = (Infantry) unloaded;
                if (infantry.hasAbility(OptionsConstants.MD_PL_GLIDER)) {
                    report = new Report(2521);
                    report.subject = unloaded.getId();
                    report.indent(1);
                    report.addDesc(infantry);
                    addReport(report);
                }
            }
        }

        // some additional stuff to take care of for small
        // craft/DropShip unloading
        if ((entity instanceof SmallCraft) && (unloaded instanceof Entity)) {
            if ((currentBay != null) && (!(unloaded.isInfantry())) && (Compute.d6(2) == 2)) {
                damageDoor(entity, currentBay);
            }
            // now apply any damage to bay doors
            entity.resetBayDoors();
            gameManager.entityUpdate(entity.getId());
            // ok now add another turn for the transport so it can
            // continue to unload units
            if (!entity.getUnitsUnloadableFromBays().isEmpty()) {
                dropshipStillUnloading = true;
                GameTurn newTurn = new SpecificEntityTurn(entity.getOwner().getId(), entity.getId());
                // Need to set the new turn's multiTurn state
                newTurn.setMultiTurn(true);
                getGame().insertNextTurn(newTurn);
            }
            // ok add another turn for the unloaded entity so that it can move
            if (!(unloaded instanceof Infantry)) {
                GameTurn newTurn = new SpecificEntityTurn(((Entity) unloaded).getOwner().getId(),
                                                          unloaded.getId());
                // Need to set the new turn's multiTurn state
                newTurn.setMultiTurn(true);
                getGame().insertNextTurn(newTurn);
            }
            // brief everybody on the turn update
            gameManager.send(gameManager.getPacketHelper().createTurnListPacket());
        }
        return dropshipStillUnloading;
    }
}
