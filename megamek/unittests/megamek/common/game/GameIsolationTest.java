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
package megamek.common.game;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import megamek.common.MMRandom;
import megamek.common.compute.Compute;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.Sensor;
import megamek.common.options.OptionsConstants;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import org.junit.jupiter.api.Test;

class GameIsolationTest {
    private Game createGame(String system, long seed) {
        Game game = new Game();
        game.initializeRulesManager(system);
        game.setRandomSeed(seed);
        return game;
    }

    private List<Number> sample(Game game, CountDownLatch ready) {
        return game.callInContext(() -> {
            ready.countDown();
            try {
                assertTrue(ready.await(10, TimeUnit.SECONDS));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new AssertionError(ex);
            }
            List<Number> draws = new ArrayList<>();
            Sensor sensor = new Sensor(Sensor.TYPE_NOVA);
            for (int i = 0; i < 100; i++) {
                assertSame(game.getRulesManager(), Game.rules());
                draws.add(sensor.getRangeByBracket());
                draws.add(Compute.d6(2));
                draws.add(Compute.d6(3, 2));
                draws.add(Compute.randomInt(97));
                draws.add(Compute.randomIntInclusive(100));
                draws.add(Compute.randomFloat());
                List<Integer> order = new ArrayList<>(List.of(1, 2, 3, 4));
                Compute.shuffle(order);
                draws.addAll(order);
            }
            return draws;
        });
    }

    @Test
    void parallelGamesReplaySerialRulesAndRolls() throws Exception {
        Game core = createGame(OptionsConstants.RULES_CORE, 31);
        Game tw = createGame(OptionsConstants.RULES_TW, 92);
        CountDownLatch ready = new CountDownLatch(2);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> sample(core, ready));
            var b = workers.submit(() -> sample(tw, ready));
            List<Number> first = a.get(30, TimeUnit.SECONDS);
            List<Number> second = b.get(30, TimeUnit.SECONDS);
            assertEquals(15, first.getFirst());
            assertEquals(9, second.getFirst());
            assertEquals(sample(createGame(OptionsConstants.RULES_CORE, 31), ready), first);
            assertEquals(sample(createGame(OptionsConstants.RULES_TW, 92), ready), second);
            assertNotEquals(first, sample(createGame(OptionsConstants.RULES_CORE, 92), ready));
        }
    }

    @Test
    void nestedFailureRestoresOuterStreamAndReleasesWorker() throws Exception {
        Game outer = createGame(OptionsConstants.RULES_CORE, 8);
        Game inner = createGame(OptionsConstants.RULES_TW, 13);
        MMRandom reference = MMRandom.seeded(8);
        try (var worker = Executors.newSingleThreadExecutor()) {
            worker.submit(() -> outer.runInContext(() -> {
                assertEquals(reference.d6(2).getIntValue(), Compute.d6(2));
                assertThrows(IllegalStateException.class, () -> inner.runInContext(() -> {
                    assertInstanceOf(TWRulesManager.class, Game.rules());
                    Compute.setRNG(MMRandom.seeded(72));
                    Compute.d6();
                    throw new IllegalStateException();
                }));
                assertInstanceOf(CoreRulesManager.class, Game.rules());
                outer.applyRandomOptions();
                assertEquals(reference.d6(2).getIntValue(), Compute.d6(2));
            })).get(15, TimeUnit.SECONDS);
            assertNull(worker.submit(Game::currentGame).get(15, TimeUnit.SECONDS));
        }
    }

    @Test
    void independentWalkOnOptionsAndCatalogValues() {
        EquipmentType.initializeTypes();
        AmmoType alternate = EquipmentType.allTypes().stream().filter(AmmoType.class::isInstance)
              .map(AmmoType.class::cast)
              .filter(ammo -> ammo.getBaseAmmo() != null && ammo.getAmmoType() == AmmoType.AmmoTypeEnum.AC
                    && ammo.getMunitionType().contains(AmmoType.Munitions.M_CASELESS))
              .findFirst().orElseThrow();
        double catalog = alternate.getBaseBV();
        Game first = createGame(OptionsConstants.RULES_TW, 1);
        Game second = createGame(OptionsConstants.RULES_TW, 1);
        first.getRulesManager().getRulesGame().setWalkOnDeployment(true);
        assertFalse(second.getRulesManager().getRulesGame().isWalkOnDeployment());
        second.initializeRulesManager(OptionsConstants.RULES_CORE);
        BipedMek owner = new BipedMek();
        owner.setGame(first);
        double base = alternate.getBaseAmmo().getBaseBV();
        second.runInContext(() -> {
            assertEquals(base, alternate.getBV(null));
            assertEquals(2 * base, alternate.getBV(owner));
        });
        assertEquals(catalog, alternate.getBaseBV());
        assertTrue(first.getRulesManager().getRulesGame().isWalkOnDeployment());
    }

    @Test
    void explicitGameWinsOverAmbientRulesEvenBeforeItsFirstTurn() {
        Game outer = createGame(OptionsConstants.RULES_TW, 15);
        Game other = new Game();
        other.getOptions().getOption(OptionsConstants.RULES_SYSTEM).setValue(OptionsConstants.RULES_CORE);
        outer.runInContext(() -> {
            assertInstanceOf(CoreRulesManager.class, Game.rulesFor(other));
            assertInstanceOf(TWRulesManager.class, Game.rules());
        });
    }
}
