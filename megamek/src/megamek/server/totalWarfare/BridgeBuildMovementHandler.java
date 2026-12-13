/*
 * Copyright (C) 2024-2026 The MegaMek Team. All Rights Reserved.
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
import megamek.common.board.BridgeConstruction;
import megamek.common.board.Coords;
import megamek.common.moves.MoveStep;
import megamek.common.options.OptionsConstants;
import megamek.common.units.ConvInfantry;
import megamek.common.units.Infantry;
import megamek.logging.MMLogger;

/** Applies engineer bridge construction commands in movement step order. */
final class BridgeBuildMovementHandler extends AbstractTWRuleHandler {
    private static final MMLogger logger = MMLogger.create(MovePathHandler.class);

    BridgeBuildMovementHandler(TWGameManager gameManager) {
        super(gameManager);
    }

    /**
     * Begins a bridge build for a Bridge-Building Engineer platoon: spends the bridge building budget, locks the
     * platoon into the build for its duration and reports the started work. The step was already validated when the
     * move path was compiled. TO:AUE p.152.
     *
     * @param infantry the platoon starting the build
     * @param step     the BUILD_BRIDGE step carrying the site, orientation and bridge type
     */
    void processBuildBridgeStep(Infantry infantry,
                                        MoveStep step) {
        if (!(infantry instanceof ConvInfantry convInfantry)) {
            logger.warn("[BuildBridge] BUILD_BRIDGE step ignored for {}: not a conventional infantry platoon",
                        infantry.getShortName());
            return;
        }
        if (step.getBridgeTargetCoords() == null) {
            logger.warn("[BuildBridge] BUILD_BRIDGE step ignored for {}: no target hex in the step data",
                        convInfantry.getShortName());
            return;
        }
        // Another platoon may have started/paused a bridge in this hex since the path was plotted; an in-progress
        // bridge places no terrain, so reject a second build in the same hex here.
        if (ConvInfantry.isBridgeTargetClaimed(getGame(),
                                               convInfantry.getBoardId(),
                                               step.getBridgeTargetCoords(),
                                               convInfantry)) {
            logger.warn("[BuildBridge] BUILD_BRIDGE step ignored for {}: another platoon already has a bridge in "
                        + "progress at {}",
                        convInfantry.getShortName(),
                        step.getBridgeTargetCoords());
            return;
        }
        // A gap in an existing bridge (a destroyed section) is repaired rather than freshly built when the unofficial
        // bridge-repair option is on; the work is identical but the finished section matches the surviving span's deck.
        boolean repairAllowed = getGame().getOptions()
                                         .booleanOption(OptionsConstants.UNOFFICIAL_BRIDGE_REPAIR_ENGINEERS);
        boolean isRepair = repairAllowed
                           && BridgeConstruction.isBridgeRepairSite(getGame().getBoard(convInfantry.getBoardId()),
                                                                    step.getBridgeTargetCoords(),
                                                                    step.getBridgeExits());
        logger.info("[BuildBridge] {} begins a bridge {}: target {}, exits bitmask {}, type {} (1=light, 2=medium)",
                    convInfantry.getShortName(),
                    isRepair ? "repair" : "build",
                    step.getBridgeTargetCoords(),
                    step.getBridgeExits(),
                    step.getBridgeType());
        // Building a bridge is the platoon's sole action, so any other ground posture (dug in / hitting the deck) ends
        convInfantry.clearGroundPostures();
        if (isRepair) {
            convInfantry.startBridgeRepair(step.getBridgeTargetCoords(), step.getBridgeExits(), step.getBridgeType());
        } else {
            convInfantry.startBridgeBuild(step.getBridgeTargetCoords(), step.getBridgeExits(), step.getBridgeType());
        }
        convInfantry.spendBridgeBuildPoints(step.getBridgeType());
        // Free facing change toward the construction site: the platoon works facing its bridge
        if (convInfantry.getPosition() != null) {
            int facingToBridge = convInfantry.getPosition().direction(step.getBridgeTargetCoords());
            convInfantry.setFacing(facingToBridge);
            convInfantry.setSecondaryFacing(facingToBridge);
        }
        Report report = bridgeReport(isRepair ? 4288 : 4274, convInfantry);
        report.add(step.getBridgeTargetCoords().getBoardNum());
        report.add(convInfantry.getBridgeBuildRequiredTurns());
        addReport(report);
    }

    /**
     * Cancels an in-progress bridge build and begins dismantling it. Dismantling takes as many turns as were spent
     * building; the spent budget is refunded only once dismantling finishes, in the END phase. TO:AUE p.152.
     *
     * @param infantry the platoon cancelling its build
     */
    void processCancelBridgeStep(Infantry infantry) {
        if (!(infantry instanceof ConvInfantry convInfantry)) {
            logger.warn("[BuildBridge] CANCEL_BRIDGE step ignored for {}: not a conventional infantry platoon",
                        infantry.getShortName());
            return;
        }
        if (!convInfantry.isBuildingBridge()) {
            logger.warn("[BuildBridge] CANCEL_BRIDGE step ignored for {}: not currently building a bridge",
                        convInfantry.getShortName());
            return;
        }
        Coords target = convInfantry.getBridgeTargetCoords();
        convInfantry.startBridgeDismantle();
        logger.info("[BuildBridge] {} cancels its bridge build at {}: dismantling will take {} turn(s)",
                    convInfantry.getShortName(),
                    target,
                    convInfantry.getBridgeDismantleRequiredTurns());
        Report report = bridgeReport(4281, convInfantry);
        report.add(target == null ? "?" : target.getBoardNum());
        report.add(convInfantry.getBridgeDismantleRequiredTurns());
        addReport(report);
    }

    /**
     * Resumes building, from either a paused build or a dismantling: the platoon resumes from the structure still
     * standing (dismantling) or the held progress (paused). TO:AUE p.152.
     *
     * @param infantry the platoon resuming its build
     */
    void processResumeBridgeStep(Infantry infantry) {
        if (!(infantry instanceof ConvInfantry convInfantry)) {
            logger.warn("[BuildBridge] RESUME_BRIDGE step ignored for {}: not a conventional infantry platoon",
                        infantry.getShortName());
            return;
        }
        if (!convInfantry.isDismantlingBridge() && !convInfantry.isBridgePaused()) {
            logger.warn("[BuildBridge] RESUME_BRIDGE step ignored for {}: not currently dismantling or paused",
                        convInfantry.getShortName());
            return;
        }
        Coords target = convInfantry.getBridgeTargetCoords();
        convInfantry.resumeBridgeBuild();
        logger.info("[BuildBridge] {} resumes its bridge build at {}: {} of {} turns built",
                    convInfantry.getShortName(),
                    target,
                    convInfantry.getBridgeBuildTurns(),
                    convInfantry.getBridgeBuildRequiredTurns());
        Report report = bridgeReport(4284, convInfantry);
        report.add(convInfantry.getBridgeBuildTurns());
        report.add(convInfantry.getBridgeBuildRequiredTurns());
        addReport(report);
    }

    /**
     * Pauses an active bridge build: the platoon holds its progress and is freed to act normally until it returns to
     * resume. TO:AUE p.152.
     *
     * @param infantry the platoon pausing its build
     */
    void processPauseBridgeStep(Infantry infantry) {
        if (!(infantry instanceof ConvInfantry convInfantry)) {
            logger.warn("[BuildBridge] PAUSE_BRIDGE step ignored for {}: not a conventional infantry platoon",
                        infantry.getShortName());
            return;
        }
        if (!convInfantry.isBuildingBridge()) {
            logger.warn("[BuildBridge] PAUSE_BRIDGE step ignored for {}: not currently building a bridge",
                        convInfantry.getShortName());
            return;
        }
        Coords target = convInfantry.getBridgeTargetCoords();
        convInfantry.pauseBridgeBuild();
        logger.info("[BuildBridge] {} pauses its bridge build at {}: {} of {} turns held",
                    convInfantry.getShortName(),
                    target,
                    convInfantry.getBridgeBuildTurns(),
                    convInfantry.getBridgeBuildRequiredTurns());
        Report report = bridgeReport(4286, convInfantry);
        report.add(convInfantry.getBridgeBuildTurns());
        report.add(convInfantry.getBridgeBuildRequiredTurns());
        addReport(report);
    }

    /**
     * Abandons any bridge work in progress: the partial structure is lost immediately and the spent budget is not
     * refunded. TO:AUE p.152.
     *
     * @param infantry the platoon abandoning its bridge
     */
    void processAbandonBridgeStep(Infantry infantry) {
        if (!(infantry instanceof ConvInfantry convInfantry)) {
            logger.warn("[BuildBridge] ABANDON_BRIDGE step ignored for {}: not a conventional infantry platoon",
                        infantry.getShortName());
            return;
        }
        if (!convInfantry.hasBridgeInProgress()) {
            logger.warn("[BuildBridge] ABANDON_BRIDGE step ignored for {}: no bridge work in progress",
                        convInfantry.getShortName());
            return;
        }
        Coords target = convInfantry.getBridgeTargetCoords();
        convInfantry.abandonBridge();
        logger.info("[BuildBridge] {} abandons its bridge at {}; progress lost, points forfeit",
                    convInfantry.getShortName(),
                    target);
        Report report = bridgeReport(4287, convInfantry);
        report.add(target == null ? "?" : target.getBoardNum());
        addReport(report);
    }

    private static Report bridgeReport(int messageId, ConvInfantry infantry) {
        Report report = new Report(messageId);
        report.subject = infantry.getId();
        report.addDesc(infantry);
        return report;
    }
}
