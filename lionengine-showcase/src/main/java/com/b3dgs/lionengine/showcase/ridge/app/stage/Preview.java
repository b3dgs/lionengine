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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.ridge.Ballistics;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;

/**
 * The first dots of the arc of the shot a person aims, with the wind of the turn: the start of the flight only, so that
 * the far end is still to be judged.
 *
 * <p>
 * The power is the one held, by the charge or by a finger, and else the one of the last shot, so that the dots follow
 * the barrel before the charge too.
 * </p>
 */
final class Preview
{
    /** Time of the flight shown, in steps. */
    private static final int REACH = 40;
    /** Steps between two dots. */
    private static final int GAP = 4;
    /** Dots drawn large. */
    private static final int LARGE = 3;
    /** Cell of a large dot. */
    private static final int DOT = 12;
    /** Half a cell, in pixels. */
    private static final double HALF = 12.0;
    /** Power shown before the first shot. */
    private static final double START = 0.6;
    /** Least opacity of a dot. */
    private static final double FAINT = 0.25;

    /** The dots. */
    private final SpriteSheet marks;
    /** {@code true} when the dots are wanted. */
    private boolean wanted;
    /** Power held by a finger, {@code 0} without. */
    private double pull;
    /** Power shown. */
    private double power = START;
    /** Dots of the arc. */
    private int count;
    /** The prediction, of the match. */
    private Ballistics arc;

    /**
     * Creates the preview.
     *
     * @param marks The sheet of the dots.
     */
    Preview(SpriteSheet marks)
    {
        super();

        this.marks = marks;
    }

    /**
     * Shows a match that starts, without dots until they are wanted.
     */
    void start()
    {
        wanted = false;
        pull = 0.0;
        power = START;
        count = 0;
    }

    /**
     * Tells whether the dots are wanted and what a finger holds.
     *
     * @param shown {@code true} for the dots.
     * @param held The power held by a finger, {@code 0} without.
     */
    void set(boolean shown, double held)
    {
        wanted = shown;
        pull = held;
    }

    /**
     * Predicts the shot the cart that plays would do now.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     */
    void update(Match match, double stepSeconds)
    {
        count = 0;
        final boolean aiming = match.getPhase() == Phase.AIM && match.getSeat(match.getCrew()) == Seat.PLAYER;
        if (aiming && match.isCharging())
        {
            power = match.getPower();
        }
        else if (pull > 0.0)
        {
            power = pull;
        }
        if (wanted && aiming)
        {
            arc = match.getBallistics();
            final int cart = match.getPlayer();
            arc.trace(stepSeconds, cart, match.getCrop(), match.getCart(cart).getAngle(), power);
            count = Math.min(REACH, arc.getPointCount()) / GAP;
        }
    }

    /**
     * Draws the dots, at the size of the frame.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     */
    void render(CommandBuffer commands, Lens lens)
    {
        for (int i = 1; i < count; i++)
        {
            final double x = lens.toFrameX(arc.getPointX(i * GAP));
            final double y = lens.toFrameY(arc.getPointY(i * GAP));
            final double light = 1.0 - (1.0 - FAINT) * i * GAP / REACH;
            marks.draw(commands, i <= LARGE ? DOT : DOT + 1)
                 .position((float) (x - HALF), (float) (y - HALF))
                 .alpha((float) light)
                 .layer(StageLayers.MARKS);
        }
    }

    /**
     * Returns the count of the dots, for the tests.
     *
     * @return The count.
     */
    int getCount()
    {
        return Math.max(0, count - 1);
    }
}
