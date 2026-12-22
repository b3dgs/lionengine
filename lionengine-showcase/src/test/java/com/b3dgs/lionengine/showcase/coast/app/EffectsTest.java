/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Race;

/**
 * Tests the particles around the roadster of Copper Coast: the dust of the verge, the flames of a turbo and the sparks
 * of a contact (REQ-DOC-001, ADR-0455, ADR-0211).
 */
final class EffectsTest
{
    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    EffectsTest()
    {
        super();
    }

    /**
     * Starts the game.
     */
    @BeforeEach
    void start()
    {
        rig = new CoastRig(true);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Returns the effects of the game, without a particle.
     *
     * @return The effects.
     */
    private Effects effects()
    {
        final Effects effects = rig.getGame().getAssets().getEffects();
        effects.reset();
        return effects;
    }

    /**
     * Creates a run already going.
     *
     * @return The run.
     */
    private static Race race()
    {
        final Race race = new Race();
        race.startCruise();
        return race;
    }

    /**
     * Updates the effects several times over the same step of a run.
     *
     * @param effects The effects.
     * @param race The run.
     * @param steps The number of steps.
     */
    private static void update(Effects effects, Race race, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            effects.update(race, Drives.STEP);
        }
    }

    /**
     * Nothing is emitted on the road without a turbo, nor by a roadster standing.
     */
    @Test
    void testNothing()
    {
        final Effects effects = effects();
        final Race race = race();
        update(effects, race, 20);
        assertEquals(0, effects.getCount());

        Drives.hold(race, 0.0, true, run -> run.getSpeed() > 30.0);
        update(effects, race, 20);
        assertEquals(0, effects.getCount());
    }

    /**
     * The verge raises dust, drawn at the wheels on the layer of the roadster, and not once the roadster stands.
     */
    @Test
    void testDust()
    {
        final Effects effects = effects();
        final Race race = race();
        Drives.hold(race, 1.0, true, run -> run.isOffRoad() && run.getSpeed() > 12.0);
        assertEquals(0, race.getEvents() & (Race.EVENT_CRASH | Race.EVENT_BUMP));

        update(effects, race, 10);
        assertTrue(effects.getCount() > 0);
        final Game game = rig.getGame();
        game.getCommands().clear();
        effects.render(game.getCommands(), 300.0, 1.0);
        final List<RenderCommand> dust = rig.getDrawn();
        assertFalse(dust.isEmpty());
        assertTrue(dust.stream().allMatch(command -> command.getLayer() == RoadView.CAR_LAYER));
        assertTrue(dust.stream().allMatch(command -> Math.abs(command.getX() - Game.WIDTH / 2.0) < Game.WIDTH / 4.0));

        effects.reset();
        assertEquals(0, effects.getCount());
        Drives.hold(race, 0.0, false, run -> run.getSpeed() <= 0.0);
        assertTrue(race.isOffRoad());
        update(effects, race, 10);
        assertEquals(0, effects.getCount());
    }

    /**
     * A turbo throws flames as long as it lasts, which then die.
     */
    @Test
    void testFlames()
    {
        final Effects effects = effects();
        final Race race = race();
        race.update(0.0, true, false, true, Drives.STEP);
        assertTrue(race.isTurbo());
        update(effects, race, 10);
        assertTrue(effects.getCount() > 0);

        Drives.hold(race, 0.0, true, run -> !run.isTurbo());
        update(effects, race, 60);
        assertEquals(0, effects.getCount());
    }

    /**
     * A contact with a vehicle throws a burst of sparks at once.
     */
    @Test
    void testBump()
    {
        final Effects effects = effects();
        final Race race = race();
        Drives.chase(race, 0.0, Drives.on(Race.EVENT_BUMP));
        update(effects, race, 1);

        assertTrue(effects.getCount() > 10);
    }

    /**
     * A roadside object hit throws a burst of sparks at once.
     */
    @Test
    void testCrash()
    {
        final Effects effects = effects();
        final Race race = race();
        Drives.hold(race, 1.0, true, Drives.on(Race.EVENT_CRASH));
        update(effects, race, 1);

        assertTrue(effects.getCount() > 10);
    }
}
