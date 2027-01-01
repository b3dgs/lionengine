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
package com.b3dgs.lionengine.showcase.rally.app;

import com.b3dgs.lionengine.input.touch.TouchDrag;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Paddle;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.showcase.rally.Tuning;

/**
 * The human players of a match: gives each paddle, at each step, what its player asks for.
 *
 * <p>
 * Player 1 plays with the mouse and the first gamepad, and with the keyboard too when there is no second human player:
 * the paddle follows the pointer as soon as it moves, and the keys take over when pressed. Played by touch, it goes the
 * way of the finger instead, wherever the finger is. Player 2 plays with the
 * keyboard and the second gamepad. A paddle without a human player gets no input.
 * </p>
 */
final class Players
{
    /** The input. */
    private final Controls controls;
    /** The options of the match. */
    private final Settings settings;
    /** The court, which places the pointer. */
    private final Court court;
    /** {@code true} while the paddle of player 1 follows the mouse. */
    private boolean mouse;
    /** Where the finger leads the paddle of player 1, across the court. */
    private double target;

    /**
     * Creates the players.
     *
     * @param controls The input.
     * @param settings The options of the match.
     * @param court The court, which places the pointer.
     */
    Players(Controls controls, Settings settings, Court court)
    {
        this.controls = controls;
        this.settings = settings;
        this.court = court;
    }

    /**
     * Forgets the mouse until it moves, before a match.
     */
    void reset()
    {
        mouse = false;
    }

    /**
     * Gives the paddles their input for the next step.
     *
     * @param match The match.
     */
    void read(Match match)
    {
        final Paddle first = match.getPaddle(Match.FIRST);
        final Paddle second = match.getPaddle(Match.SECOND);
        first.clear();
        second.clear();
        if (!settings.getMode().isDemo())
        {
            readFirst(first);
        }
        if (settings.getMode() == Settings.Mode.TWO_PLAYERS)
        {
            readSecond(second);
        }
    }

    /**
     * Reads the input of player 1: the mouse, the first gamepad, and the keyboard when it is not the second player's.
     *
     * @param paddle The paddle of player 1.
     */
    private void readFirst(Paddle paddle)
    {
        final MenuInput input = controls.getInput();
        final boolean keyboard = settings.getMode() != Settings.Mode.TWO_PLAYERS;
        final double move = strongest(keyboard ? controls.getMove() : 0.0, controls.getPadMove());
        final TouchDrag drag = controls.getDrag();
        if (input.hasPointerMoved())
        {
            mouse = true;
        }
        if (Double.compare(move, 0.0) != 0)
        {
            mouse = false;
        }
        if (drag.isHeld())
        {
            mouse = false;
            lead(paddle, drag);
        }
        else if (mouse)
        {
            paddle.aim(court.toCourtY(input.getPointerX(), input.getPointerY()));
        }
        else
        {
            paddle.push(move * getKeySpeed());
        }
        final boolean served = input.wasPressed(Controls.CLICK) || input.wasPressed(Controls.PAD_SERVE);
        if (served || keyboard && input.wasPressed(Controls.SERVE))
        {
            paddle.serve();
        }
    }

    /**
     * Leads the paddle of player 1 the way of the finger, along the axis of the paddles in the view.
     *
     * @param paddle The paddle of player 1.
     * @param drag The finger.
     */
    private void lead(Paddle paddle, TouchDrag drag)
    {
        if (drag.wasStarted())
        {
            target = paddle.getY();
        }
        final boolean horizontal = settings.getView() == Settings.View.HORIZONTAL;
        final double way = horizontal ? drag.getMoveY() : drag.getMoveX();
        final double half = paddle.getLength() / 2.0;
        target = Math.clamp(target + way, half, Tuning.WIDTH - half);
        paddle.aim(target);
    }

    /**
     * Reads the input of player 2: the keyboard and the second gamepad.
     *
     * @param paddle The paddle of player 2.
     */
    private void readSecond(Paddle paddle)
    {
        paddle.push(strongest(controls.getMove(), controls.getSecondMove()) * getKeySpeed());
        if (controls.getInput().wasPressed(Controls.SERVE) || controls.wasSecondServe())
        {
            paddle.serve();
        }
    }

    /**
     * Returns the value of the larger magnitude.
     *
     * @param first The first value.
     * @param second The second value.
     * @return The first value unless the second is larger in magnitude.
     */
    private static double strongest(double first, double second)
    {
        return Math.abs(second) > Math.abs(first) ? second : first;
    }

    /**
     * Returns the speed of a paddle moved with the keyboard.
     *
     * @return The speed, in court units per second.
     */
    private double getKeySpeed()
    {
        return Tuning.KEY_SPEED * settings.getSpeed().getFactor();
    }
}
