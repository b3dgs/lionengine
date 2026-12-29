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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.EventKind;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;

/**
 * Plays Windfall Ridge by touch: the buttons that drive and pause, the bar of the crops, the shot pulled by any finger,
 * and the whole map asked for by two.
 */
final class TouchGameTest
{
    /** Horizontal center of the button that drives to the right. */
    private static final double RIGHT_X = 96.0;
    /** Vertical center of the buttons that drive. */
    private static final double DRIVE_Y = 329.0;
    /** Horizontal center of the pause. */
    private static final double PAUSE_X = 612.0;
    /** Vertical center of the pause. */
    private static final double PAUSE_Y = 44.0;
    /** Horizontal center of the grapes, the second crop. */
    private static final double GRAPES_X = 268.0;
    /** Vertical center of the crops. */
    private static final double CROPS_Y = 344.0;
    /** A place of the field where a finger lands. */
    private static final double FIELD_X = 320.0;
    /** A place of the field where a finger lands. */
    private static final double FIELD_Y = 160.0;

    /** The game. */
    private RidgeRig rig;

    /**
     * Creates the game on a touch screen, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new RidgeRig(null, true);
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Starts a match and waits for the turn of the player.
     *
     * @return The match.
     */
    private Match play()
    {
        final Match match = rig.play().getMatch();
        rig.until(() -> match.getPhase() == Phase.AIM && match.getSeat(match.getCrew()) == Seat.PLAYER);
        return match;
    }

    /**
     * Puts a finger at a place, then plays a frame.
     *
     * @param finger The finger.
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     */
    private void put(int finger, double x, double y)
    {
        rig.getGame().getInput().setPointer(finger, x, y, true);
        rig.frames(1);
    }

    /**
     * Lifts a finger, then plays a frame.
     *
     * @param finger The finger.
     */
    private void lift(int finger)
    {
        rig.getGame().getInput().setPointer(finger, 0.0, 0.0, false);
        rig.frames(1);
    }

    /**
     * The button drives while it is held, by any finger, and never aims.
     */
    @Test
    void testDrive()
    {
        final Match match = play();
        final Cart cart = match.getCart(match.getPlayer());
        final double angle = cart.getAngle();
        final double fuel = cart.getFuel();
        put(3, RIGHT_X, DRIVE_Y);
        rig.frames(10);
        put(3, RIGHT_X - 90.0, DRIVE_Y + 10.0);
        assertTrue(cart.getFuel() < fuel);
        assertEquals(angle, cart.getAngle());
        lift(3);
        assertEquals(Phase.AIM, match.getPhase());
        final double left = cart.getFuel();
        rig.frames(5);
        assertEquals(left, cart.getFuel());
    }

    /**
     * A tap on a crop chooses it and does not shoot, even dragged; a crop there is none of stays.
     */
    @Test
    void testCrop()
    {
        final Match match = play();
        rig.tapAt(GRAPES_X, CROPS_Y);
        assertEquals(Crop.GRAPES, match.getCrop());
        put(0, GRAPES_X - 26.0, CROPS_Y);
        put(0, GRAPES_X - 26.0, CROPS_Y - 100.0);
        lift(0);
        assertEquals(Crop.APPLE, match.getCrop());
        assertEquals(Phase.AIM, match.getPhase());
    }

    /**
     * A finger dragged back pulls the shot: the barrel turns the other way, the length is the power, and the shot goes
     * when the finger is lifted.
     */
    @Test
    void testSling()
    {
        final Match match = play();
        final Cart cart = match.getCart(match.getPlayer());
        put(2, FIELD_X, FIELD_Y);
        put(2, FIELD_X - 36.0, FIELD_Y + 48.0);
        assertEquals(Math.toDegrees(Math.atan2(48.0, 36.0)), cart.getAngle(), 1.0E-6);
        assertEquals(0.5, rig.getGame().getControls().getPull(), 1.0E-9);
        assertFalse(match.isCharging());
        put(2, FIELD_X + 60.0, FIELD_Y + 60.0);
        assertEquals(135.0, cart.getAngle(), 1.0E-6);
        put(2, FIELD_X + 200.0, FIELD_Y + 200.0);
        assertEquals(1.0, rig.getGame().getControls().getPull(), 1.0E-9);
        put(2, FIELD_X + 72.0, FIELD_Y);
        lift(2);
        assertEquals(Phase.FLIGHT, match.getPhase());
        final int fire = Fixtures.find(match, EventKind.FIRE);
        assertEquals(0.6, match.getEvents().getValue(fire), 1.0E-9);
        assertEquals(180.0, cart.getAngle(), 1.0E-6);
    }

    /**
     * A drag too short cancels, a second finger too, and a finger on the pause or on the small map never aims.
     */
    @Test
    void testCancel()
    {
        final Match match = play();
        put(0, FIELD_X, FIELD_Y);
        put(0, FIELD_X - 60.0, FIELD_Y + 60.0);
        put(0, FIELD_X - 10.0, FIELD_Y + 10.0);
        assertEquals(0.0, rig.getGame().getControls().getPull());
        lift(0);
        rig.frames(5);
        assertEquals(Phase.AIM, match.getPhase());
        put(0, FIELD_X, FIELD_Y);
        put(0, FIELD_X - 60.0, FIELD_Y + 60.0);
        put(1, FIELD_X + 60.0, FIELD_Y);
        lift(1);
        lift(0);
        assertEquals(Phase.AIM, match.getPhase());
        put(0, 560.0, 300.0);
        put(0, 400.0, 200.0);
        assertEquals(0.0, rig.getGame().getControls().getPull());
        lift(0);
        assertEquals(Phase.AIM, match.getPhase());
    }

    /**
     * Two fingers brought together show the whole map until they are moved apart.
     */
    @Test
    void testPinch()
    {
        play();
        put(0, FIELD_X - 80.0, FIELD_Y);
        put(1, FIELD_X + 80.0, FIELD_Y);
        put(1, FIELD_X + 40.0, FIELD_Y);
        put(1, FIELD_X, FIELD_Y);
        assertTrue(rig.getGame().getControls().isOverview());
        lift(1);
        lift(0);
        assertTrue(rig.getGame().getControls().isOverview());
        put(0, FIELD_X - 20.0, FIELD_Y);
        put(1, FIELD_X + 20.0, FIELD_Y);
        put(1, FIELD_X + 80.0, FIELD_Y);
        assertFalse(rig.getGame().getControls().isOverview());
    }

    /**
     * The button pauses and tells the gestures, a touch resumes, the back key leaves, and the buttons go with a gamepad.
     */
    @Test
    void testPause()
    {
        play();
        rig.tapAt(PAUSE_X, PAUSE_Y);
        assertTrue(rig.getPlay().isPaused());
        assertTrue(rig.isShown("help.touch.shot", 0xFFFFF6E0));
        assertTrue(rig.isShown("play.resume.touch", 0xFFFFF6E0));
        rig.tapAt(FIELD_X, FIELD_Y);
        assertFalse(rig.getPlay().isPaused());
        final InputState input = rig.getGame().getInput();
        assertTrue(input.getTouchAreas().isEnabled());
        rig.getPad(0).connect();
        rig.frames(2);
        assertFalse(input.getTouchAreas().isEnabled());
        rig.tap(Key.BACK);
        rig.tap(Key.BACK);
        assertTrue(rig.isShown("menu.help.touch", Palette.GOLD));
    }

    /**
     * A tap starts another match once this one is over, and the first finger, which is also the button of a mouse,
     * charges nothing.
     */
    @Test
    void testAgain()
    {
        rig.getGame().getSettings().cycleMode(-1);
        final PlayScene scene = rig.play();
        rig.until(scene::isAgainOffered);
        assertTrue(rig.isShown("play.again.touch", Palette.CREAM));
        rig.tapAt(FIELD_X, FIELD_Y);
        assertFalse(scene.isAgainOffered());
        rig.tap(Key.BACK);
        rig.tap(Key.BACK);
        rig.getGame().getSettings().cycleMode(1);
        final Match match = play();
        rig.getGame().getInput().press(PointerButton.LEFT);
        rig.frames(10);
        assertFalse(match.isCharging());
    }
}
