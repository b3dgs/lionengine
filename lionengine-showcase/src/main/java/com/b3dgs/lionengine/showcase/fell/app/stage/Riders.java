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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The riders of the far battle: now and then, three of an army come from its camp, cross the front, wheel and go back.
 */
final class Riders
{
    /** Pace, in meters per second. */
    private static final double PACE = 6.0;
    /** Meters they go past the front by. */
    private static final double PAST = 4.0;
    /** Frames of the gallop in a second. */
    private static final double RATE = 9.0;
    /** Number of frames. */
    private static final int FRAMES = 4;
    /** Seconds between two puffs of their dust. */
    private static final double PUFF = 0.3;
    /** Seconds between two charges, the shortest and the longest. */
    private static final double[] REST =
    {
        9.0, 24.0
    };

    /** The riders of each army. */
    private final Sprite[] sprites;
    /** The ground. */
    private final Battlefield field;
    /** What is drawn from the seed. */
    private final RandomSource random;
    /** The traces. */
    private final Traces traces;
    /** Seconds before the next charge. */
    private double wait;
    /** The army of those who ride, or none. */
    private int army = Row.NONE;
    /** Their place, in meters. */
    private double x;
    /** Their velocity, in meters per second. */
    private double velocity;
    /** Where they wheel, in meters. */
    private double turn;
    /** Seconds since their last puff of dust. */
    private double dust;

    /**
     * Creates the riders.
     *
     * @param sprites The riders of each army.
     * @param field The ground.
     * @param random What is drawn from the seed of the match.
     * @param traces The traces.
     */
    Riders(Sprite[] sprites, Battlefield field, RandomSource random, Traces traces)
    {
        super();

        this.sprites = sprites.clone();
        this.field = field;
        this.random = random;
        this.traces = traces;
    }

    /**
     * Sends the riders back to their camps.
     */
    void start()
    {
        army = Row.NONE;
        dust = 0.0;
        wait = random.nextDouble(REST[0], REST[1]) / 2.0;
    }

    /**
     * Advances the riders by a step.
     *
     * @param step The step, in seconds.
     * @param front The front they charge, in meters.
     * @param fighting Whether the armies fight: none goes out otherwise.
     */
    void update(double step, double front, boolean fighting)
    {
        if (isOut())
        {
            ride(step);
        }
        else if (fighting)
        {
            wait -= step;
            if (wait <= 0.0)
            {
                army = random.nextBoolean() ? 0 : 1;
                final int look = Row.getLook(army);
                x = -look * Row.AWAY;
                velocity = look * PACE;
                turn = front + look * PAST;
                wait = random.nextDouble(REST[0], REST[1]);
            }
        }
    }

    /**
     * Makes them ride.
     *
     * @param step The step, in seconds.
     */
    private void ride(double step)
    {
        final int look = Row.getLook(army);
        x += velocity * step;
        dust += step;
        if (dust >= PUFF)
        {
            dust = 0.0;
            traces.add(Trace.PUFF, Battlefield.LANE, x - Math.signum(velocity), 0.0, 0.0);
        }
        if (velocity * look > 0.0 && (x - turn) * look >= 0.0)
        {
            velocity = -velocity;
        }
        else if (x * look < -Row.AWAY)
        {
            army = Row.NONE;
        }
    }

    /**
     * Draws the riders.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param time The time of the battle, in seconds.
     * @param lag The time since the last step, in seconds, {@code 0} or negative.
     */
    void render(CommandBuffer commands, int layer, double time, double lag)
    {
        if (isOut())
        {
            final double place = x + velocity * lag;
            final Sprite sprite = sprites[army];
            sprite.setLayer(layer);
            sprite.setFrame((int) (time * RATE) % FRAMES);
            sprite.setScale(velocity * Row.getLook(army) > 0.0 ? 1.0 : -1.0, 1.0);
            sprite.render(commands, field.getColumn(Battlefield.LANE, place), field.getFoot(Battlefield.LANE));
        }
    }

    /**
     * Tells whether some ride.
     *
     * @return {@code true} while three of them are out.
     */
    boolean isOut()
    {
        return army != Row.NONE;
    }
}
