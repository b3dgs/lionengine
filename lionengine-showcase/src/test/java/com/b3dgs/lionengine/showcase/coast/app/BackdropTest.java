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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests what lies behind the road of Copper Coast: the layers of each stretch, the turn in a bend and the pitch on a
 * slope (REQ-DOC-001, ADR-0455).
 */
final class BackdropTest
{
    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    BackdropTest()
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
     * Draws the backdrop alone.
     *
     * @param backdrop The backdrop.
     * @param stage The stretch.
     */
    private void render(Backdrop backdrop, int stage)
    {
        rig.getGame().getCommands().clear();
        backdrop.render(rig.getGame().getCommands(), stage, 1.0);
    }

    /**
     * Each stretch draws its own sky, clouds and far scenery, each on its layer, across the frame.
     *
     * @param stage The stretch.
     */
    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 2 })
    void testLayers(int stage)
    {
        final Assets assets = rig.getGame().getAssets();
        render(new Backdrop(assets), stage);

        final int[] textures =
        {
            assets.getSky(stage).getTexture(), assets.getClouds(stage).getTexture(), assets.getFar(stage).getTexture()
        };
        final int[] layers = { Backdrop.SKY_LAYER, Backdrop.CLOUDS_LAYER, Backdrop.FAR_LAYER };
        for (int i = 0; i < layers.length; i++)
        {
            final int texture = textures[i];
            final List<RenderCommand> drawn = rig.getDrawn(layers[i]);
            assertFalse(drawn.isEmpty());
            assertTrue(drawn.stream().allMatch(command -> command.getTexture() == texture));
            assertTrue(drawn.getFirst().getX() <= 0.0F);
        }
        final RenderCommand far = rig.getDrawn(Backdrop.FAR_LAYER).getFirst();
        assertEquals(Projector.HORIZON, far.getY() + far.getSourceHeight(), "The scenery stands on the horizon");
        assertEquals(rig.getDrawn().size(),
                     IntStream.of(layers).map(layer -> rig.getDrawn(layer).size()).sum());
    }

    /**
     * A bend turns the backdrop by the angle the roadster turns, the way of the bend, and the far scenery moves by it;
     * the straight road leaves it.
     */
    @Test
    void testTurn()
    {
        final Race race = new Race();
        race.startCruise();
        final Backdrop backdrop = new Backdrop(rig.getGame().getAssets());
        Drives.hold(race, 0.0, true, run -> run.getSpeed() > 20.0);
        backdrop.update(race, Drives.STEP);
        assertEquals(0.0, backdrop.getScroll());

        Drives.pilot(race, run -> getBend(run) > 0.02);
        backdrop.update(race, Drives.STEP);
        final double turn = getBend(race) * race.getSpeed() * Drives.STEP * Projector.FOCAL
                            / (Tuning.SEGMENT * Tuning.SEGMENT);
        assertEquals(turn, backdrop.getScroll(), 1.0e-9);

        render(backdrop, 0);
        final float before = rig.getDrawn(Backdrop.FAR_LAYER).getFirst().getX();
        for (int i = 0; i < 30; i++)
        {
            backdrop.update(race, Drives.STEP);
        }
        render(backdrop, 0);
        final RenderCommand far = rig.getDrawn(Backdrop.FAR_LAYER).getFirst();
        assertEquals(30.0 * turn, Math.floorMod(Math.round(before - far.getX()), far.getSourceWidth()), 1.5);

        Drives.pilot(race, run -> getBend(run) < -0.02);
        final double scroll = backdrop.getScroll();
        backdrop.update(race, Drives.STEP);
        assertTrue(backdrop.getScroll() < scroll);
    }

    /**
     * Returns the bend the roadster drives in.
     *
     * @param race The run.
     * @return The bend of its segment.
     */
    private static double getBend(Race race)
    {
        return race.getCourse().getBend(race.getCourse().getSegment(race.getZ()));
    }

    /**
     * Returns the slope the roadster drives on.
     *
     * @param race The run.
     * @return The height its segment gains.
     */
    private static double getSlope(Race race)
    {
        final int segment = race.getCourse().getSegment(race.getZ());
        return race.getCourse().getHeight(segment + 1) - race.getCourse().getHeight(segment);
    }

    /**
     * A climb moves the backdrop up and a descent down, a small part of the frame at most; a new run puts it back.
     */
    @Test
    void testPitch()
    {
        final Race race = new Race();
        race.startCruise();
        final Backdrop backdrop = new Backdrop(rig.getGame().getAssets());
        final double[] shifts = new double[2];
        Drives.pilot(race, run ->
        {
            final double before = backdrop.getShift();
            backdrop.update(run, Drives.STEP);
            final double shift = backdrop.getShift();
            shifts[0] = Math.min(shifts[0], shift);
            shifts[1] = Math.max(shifts[1], shift);
            assertTrue(before < 0.0 || shift >= 0.0 || getSlope(run) > 0.0, "Up on a climb only");
            assertTrue(before > 0.0 || shift <= 0.0 || getSlope(run) < 0.0, "Down on a descent only");
            return run.getStage() == 1 && run.getZ() > run.getCourse().getLine(1) + 1500.0;
        });

        assertTrue(shifts[0] < -1.0);
        assertTrue(shifts[1] > 1.0);
        assertTrue(Math.max(-shifts[0], shifts[1]) < Game.HEIGHT / 10.0);
        assertNotEquals(0.0, backdrop.getScroll());

        backdrop.reset();
        assertEquals(0.0, backdrop.getShift());
        assertEquals(0.0, backdrop.getScroll());
        render(backdrop, 0);
        assertEquals(0.0F, rig.getDrawn(Backdrop.FAR_LAYER).getFirst().getX());
    }

    /**
     * The clouds drift by themselves, the roadster standing on the start line.
     */
    @Test
    void testDrift()
    {
        final Race race = new Race();
        race.startCruise();
        final Backdrop backdrop = new Backdrop(rig.getGame().getAssets());
        render(backdrop, 0);
        final RenderCommand clouds = rig.getDrawn(Backdrop.CLOUDS_LAYER).getFirst();
        final int near = clouds.getLineTable().getStart(0);

        backdrop.update(race, 0.5);
        render(backdrop, 0);

        assertNotEquals(near, rig.getDrawn(Backdrop.CLOUDS_LAYER).getFirst().getLineTable().getStart(0));
        assertEquals(0.0, backdrop.getScroll());
    }
}
