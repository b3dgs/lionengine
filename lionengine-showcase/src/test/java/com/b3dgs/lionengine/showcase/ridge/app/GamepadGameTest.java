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

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.EventKind;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;

/**
 * Plays Windfall Ridge with a gamepad: a turn, the pause and the rumble of what happens to a crew of the player.
 */
final class GamepadGameTest
{
    /** The game. */
    private RidgeRig rig;

    /**
     * Creates the game, the menu shown, a gamepad plugged in.
     */
    @BeforeEach
    void create()
    {
        rig = new RidgeRig();
        rig.getPad(0).connect();
        rig.frames(1);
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
     * Starts a match with the gamepad and waits for the turn of the player.
     *
     * @return The match.
     */
    private Match play()
    {
        rig.choose(Options.PLAY);
        press(GamepadButton.A);
        final Match match = rig.getPlay().getMatch();
        rig.until(() -> match.getPhase() == Phase.AIM && match.getSeat(match.getCrew()) == Seat.PLAYER);
        return match;
    }

    /**
     * Presses and releases a button of the gamepad.
     *
     * @param button The button.
     */
    private void press(int button)
    {
        rig.getPad(0).press(button);
        rig.frames(1);
        rig.getPad(0).release(button);
        rig.frames(1);
    }

    /**
     * Tells an event to what the player feels.
     *
     * @param match The match.
     * @param kind The kind.
     * @param x The horizontal place, in meters.
     * @param cart The cart.
     */
    private void tell(Match match, EventKind kind, double x, int cart)
    {
        final Cart own = match.getCart(match.getPlayer());
        Fixtures.tell(match, kind, x, own.getY(1.0), 1.0, Crop.APPLE, cart);
        new Shocks(match, new Hands(match), rig.getGame().getControls()).feel(0);
        rig.frames(1);
    }

    /**
     * A turn with the gamepad alone: the stick drives, the cross aims, a bumper chooses, the button charges and fires.
     */
    @Test
    void testTurn()
    {
        final Match match = play();
        final Cart cart = match.getCart(match.getPlayer());
        final double fuel = cart.getFuel();
        rig.getPad(0).axis(GamepadAxis.LEFT_X, 1.0);
        rig.frames(10);
        rig.getPad(0).axis(GamepadAxis.LEFT_X, 0.0);
        rig.frames(1);
        assertTrue(cart.getFuel() < fuel);
        final double angle = cart.getAngle();
        rig.getPad(0).press(GamepadButton.DPAD_UP);
        rig.frames(10);
        rig.getPad(0).release(GamepadButton.DPAD_UP);
        rig.frames(1);
        assertTrue(Math.abs(cart.getAngle() - angle) > 5.0);
        press(GamepadButton.RIGHT_SHOULDER);
        assertEquals(Crop.GRAPES, match.getCrop());
        rig.getPad(0).press(GamepadButton.A);
        rig.frames(30);
        assertTrue(match.isCharging());
        rig.getPad(0).release(GamepadButton.A);
        rig.frames(2);
        assertEquals(Phase.FLIGHT, match.getPhase());
        press(GamepadButton.START);
        assertTrue(rig.getPlay().isPaused());
        assertTrue(rig.isShown("play.resume.pad", 0xFFFFF6E0));
        press(GamepadButton.A);
        assertFalse(rig.getPlay().isPaused());
    }

    /**
     * A blast near a cart of the player rumbles for a short time, one far away does not, and a cart lost rumbles
     * harder; the pause stops it, and nothing rumbles with the option off.
     */
    @Test
    void testRumble()
    {
        final Match match = play();
        final int own = match.getPlayer();
        final double x = match.getCart(own).getX(1.0);
        final int before = rig.getPad(0).getRumbleCount();
        tell(match, EventKind.BLAST, x + 200.0, Events.NO_CART);
        assertEquals(before, rig.getPad(0).getRumbleCount());
        tell(match, EventKind.BLAST, x + Shocks.NEAR - 0.5, Events.NO_CART);
        assertTrue(rig.getPad(0).getRumbleCount() > before);
        final double low = rig.getPad(0).getRumbleLow();
        assertTrue(low > 0.0);
        tell(match, EventKind.LOST, x, own);
        assertTrue(rig.getPad(0).getRumbleLow() > low);

        rig.getGame().getSettings().toggleRumble();
        rig.getGame().applyRumble();
        final int quiet = rig.getPad(0).getRumbleCount();
        tell(match, EventKind.LOST, x, own);
        assertEquals(quiet, rig.getPad(0).getRumbleCount());
    }

    /**
     * A cart of the computer lost, or a blast near it alone, does not shake the player.
     */
    @Test
    void testOthers()
    {
        final Match match = play();
        final int before = rig.getPad(0).getRumbleCount();
        for (int i = 0; i < com.b3dgs.lionengine.showcase.ridge.Tuning.CARTS; i++)
        {
            if (match.getSeat(match.getCart(i).getCrew()) == Seat.COMPUTER)
            {
                tell(match, EventKind.SUNK, match.getCart(i).getX(1.0), i);
            }
        }
        assertEquals(before, rig.getPad(0).getRumbleCount());
    }
}
