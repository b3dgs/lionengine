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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.coast.Course;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the display of a run of Copper Coast: the score, the clock, the speed, the turbo charges, the progress and the
 * veil of a pause (REQ-DOC-001, ADR-0455).
 */
final class HudTest
{
    /** Cell of a turbo charge held. */
    private static final int CHARGE = 0;
    /** Cell of a turbo charge spent. */
    private static final int SPENT = 1;
    /** Cell of the mark of the roadster. */
    private static final int CAR = 2;
    /** Cell of the mark of a checkpoint. */
    private static final int CHECK = 3;
    /** Cell of the mark of the goal. */
    private static final int GOAL = 4;

    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    HudTest()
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
     * Creates a run with its clock going.
     *
     * @return The run.
     */
    private static Race race()
    {
        final Race race = new Race();
        race.start(Difficulty.NORMAL);
        Drives.hold(race, 0.0, false, run -> run.getPhase() == Phase.RACING);
        return race;
    }

    /**
     * Draws the display alone.
     *
     * @param race The run.
     * @param paused {@code true} for a paused run.
     */
    private void render(Race race, boolean paused)
    {
        rig.getGame().getCommands().clear();
        new Hud(rig.getGame()).render(race, paused, false, Drives.STEP);
    }

    /**
     * Returns the rectangles filled on the layer of the display.
     *
     * @return The commands of the white image.
     */
    private List<RenderCommand> getFills()
    {
        final int white = rig.getGame().getAssets().getWhite().getTexture();
        return rig.getDrawn(Hud.LAYER).stream().filter(command -> command.getTexture() == white).toList();
    }

    /**
     * The display shows its labels, the score, the seconds of the clock rounded up and the speed in kilometers per
     * hour.
     */
    @Test
    void testNumbers()
    {
        final Race race = race();
        Drives.pilot(race, run -> run.getSpeed() > 60.0);
        render(race, false);

        assertTrue(rig.isShown("hud.score", Palette.SAND));
        assertTrue(rig.isShown("hud.time", Palette.SAND));
        assertTrue(rig.isShown("hud.speed", Palette.SAND));
        assertTrue(race.getScore() > 100);
        assertFalse(rig.find(Integer.toString(race.getScore()), Palette.WHITE).isEmpty());
        final String clock = Integer.toString((int) Math.ceil(race.getClock()));
        assertFalse(rig.find(clock, Palette.WHITE).isEmpty());
        assertFalse(rig.find(clock, Lettering.SHADOW).isEmpty(), "A text has its shadow");
        final String speed = Long.toString(Math.round(race.getSpeed() * Tuning.KMH));
        final List<RenderCommand> speeds = rig.find(speed, Palette.WHITE);
        assertTrue(speeds.stream().anyMatch(glyph -> glyph.getX() > Game.WIDTH / 2.0F));
    }

    /**
     * There is one icon by turbo charge, a spent one after a turbo, whose speed is drawn in another color.
     */
    @Test
    void testCharges()
    {
        final Race race = race();
        render(race, false);
        assertEquals(Tuning.START_CHARGES, rig.getIcons(CHARGE).size());
        assertTrue(rig.getIcons(SPENT).isEmpty());
        assertTrue(rig.find("0", Palette.COPPER).isEmpty());

        race.update(0.0, false, false, true, Drives.STEP);
        assertTrue(race.isTurbo());
        render(race, false);
        assertEquals(Tuning.START_CHARGES - 1, rig.getIcons(CHARGE).size());
        assertEquals(1, rig.getIcons(SPENT).size());
        assertFalse(rig.find("0", Palette.COPPER).isEmpty());
        assertTrue(rig.getIcons(CHARGE).getLast().getX() < rig.getIcons(SPENT).getFirst().getX());
    }

    /**
     * A checkpoint without a turbo fired gives a charge more than at the start, shown too.
     */
    @Test
    void testMoreCharges()
    {
        final Race race = race();
        Drives.pilot(race, Drives.on(Race.EVENT_CHECKPOINT));
        render(race, false);

        assertEquals(Tuning.START_CHARGES + 1, race.getCharges());
        assertEquals(race.getCharges(), rig.getIcons(CHARGE).size());
        assertTrue(rig.getIcons(SPENT).isEmpty());
    }

    /**
     * The mark of the roadster goes from the start of the bar toward the checkpoints and the goal, in their order.
     */
    @Test
    void testProgress()
    {
        final Race race = race();
        render(race, false);
        final float start = rig.getIcons(CAR).getFirst().getX();
        final List<RenderCommand> checks = rig.getIcons(CHECK);
        final float goal = rig.getIcons(GOAL).getFirst().getX();
        assertEquals(Course.STAGES - 1, checks.size());
        assertTrue(start < checks.get(0).getX());
        assertTrue(checks.get(0).getX() < checks.get(1).getX());
        assertTrue(checks.get(1).getX() < goal);
        assertEquals(1, getFills().size(), "Nothing driven yet: the track only");

        Drives.pilot(race, Drives.on(Race.EVENT_CHECKPOINT));
        render(race, false);
        assertEquals(checks.get(0).getX(), rig.getIcons(CAR).getFirst().getX(), 1.0F);
        assertEquals(2, getFills().size());
    }

    /**
     * Played by touch, the speed leaves the corner to the pause button.
     */
    @Test
    void testTouch()
    {
        final Race race = race();
        render(race, false);
        final String unit = rig.getGame().getStrings().get("hud.speed");
        final float plain = rig.find(unit, Palette.SAND).getFirst().getX();

        rig.getGame().enableTouch();
        render(race, false);

        assertTrue(rig.find(unit, Palette.SAND).getFirst().getX() < plain);
    }

    /**
     * A pause darkens the whole frame under the display.
     */
    @Test
    void testVeil()
    {
        final Race race = race();
        render(race, true);

        final RenderCommand veil = rig.getDrawn(Hud.LAYER).getFirst();
        final Image white = rig.getGame().getAssets().getWhite();
        assertEquals(white.getTexture(), veil.getTexture());
        assertEquals((float) Game.WIDTH, veil.getScaleX() * white.getWidth(), 0.01F);
        assertEquals((float) Game.HEIGHT, veil.getScaleY() * white.getHeight(), 0.01F);
        assertTrue(veil.getAlpha() > 0.0F && veil.getAlpha() < 1.0F);
        assertTrue(rig.isShown("hud.paused", Palette.WHITE));
    }

    /**
     * The clock blinks in red in its last seconds, with the real time, and not before.
     */
    @Test
    void testLowClock()
    {
        final Race race = race();
        final Hud hud = new Hud(rig.getGame());
        assertEquals(0, countRed(hud, race));

        Drives.hold(race, 0.0, false, run -> run.getClock() < 3.0);
        final int red = countRed(hud, race);
        assertTrue(red > 0 && red < 60, "Frames in red: " + red);
    }

    /**
     * Draws a second of frames of the same state and counts those with the clock in red.
     *
     * @param hud The display.
     * @param race The run.
     * @return The number of frames.
     */
    private int countRed(Hud hud, Race race)
    {
        final String clock = Integer.toString((int) Math.ceil(race.getClock()));
        int red = 0;
        for (int i = 0; i < 60; i++)
        {
            rig.getGame().getCommands().clear();
            hud.render(race, false, false, Drives.STEP);
            red += rig.find(clock, Notices.RED).size();
        }
        return red;
    }

    /**
     * A new run forgets the messages of the last one.
     */
    @Test
    void testReset()
    {
        final Race race = race();
        final Hud hud = new Hud(rig.getGame());
        hud.reset();
        Drives.pilot(race, Drives.on(Race.EVENT_CHECKPOINT));
        hud.update(race, Drives.STEP);
        assertTrue(hud.getNotices().isCheckpointShown());

        hud.reset();

        assertFalse(hud.getNotices().isCheckpointShown());
    }
}
