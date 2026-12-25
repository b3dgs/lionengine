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
 * The arrows of the far battle: now and then, a volley of an army goes over the ranks. Their tips burn at night.
 */
final class Arrows
{
    /** Arrows of a volley. */
    static final int COUNT = 9;

    /** The first frame of an arrow in the picture of the traces. */
    private static final int FIRST = 4;
    /** Number of its frames, from the climb to the fall. */
    private static final int FRAMES = 5;
    /** Seconds of a flight. */
    private static final double FLIGHT = 1.7;
    /** Seconds between the first arrow and the last one. */
    private static final double SPREAD = 0.5;
    /** Lines of the top of the way of an arrow above the ground. */
    private static final double TOP = 40.0;
    /** Lines an arrow leaves the ground from. */
    private static final double HAND = 8.0;
    /** Meters from the archers to the front. */
    private static final double BEHIND = 9.0;
    /** Meters of a flight. */
    private static final double RANGE = 13.0;
    /** Meters the archers stand from the middle of their line, at most. */
    private static final double WIDE = 2.2;
    /** Seconds between two volleys, the shortest and the longest. */
    private static final double[] REST =
    {
        4.0, 11.0
    };

    /** The pictures. */
    private final Sprite sprite;
    /** The ground. */
    private final Battlefield field;
    /** What is drawn from the seed. */
    private final RandomSource random;
    /** Where each arrow leaves, in meters. */
    private final double[] xs = new double[COUNT];
    /** Seconds each arrow leaves after the first one. */
    private final double[] lates = new double[COUNT];
    /** The army of the archers. */
    private int army;
    /** The row the volley flies over. */
    private int row;
    /** Seconds since the volley left. */
    private double age;
    /** Seconds before the next volley. */
    private double wait;

    /**
     * Creates the arrows.
     *
     * @param sprite The pictures of the traces.
     * @param field The ground.
     * @param random What is drawn from the seed of the match.
     */
    Arrows(Sprite sprite, Battlefield field, RandomSource random)
    {
        super();

        this.sprite = sprite;
        this.field = field;
        this.random = random;
    }

    /**
     * Clears the sky.
     */
    void start()
    {
        age = FLIGHT + SPREAD;
        wait = random.nextDouble(REST[0], REST[1]);
    }

    /**
     * Advances the arrows by a step.
     *
     * @param step The step, in seconds.
     * @param rows The rows of the battle.
     * @param fighting Whether the armies fight: none shoots otherwise.
     */
    void update(double step, Row[] rows, boolean fighting)
    {
        age += step;
        if (fighting)
        {
            wait -= step;
        }
        if (wait <= 0.0)
        {
            army = random.nextBoolean() ? 0 : 1;
            row = Math.min(rows.length - 1, (int) (random.nextDouble() * rows.length));
            for (int i = 0; i < COUNT; i++)
            {
                xs[i] = rows[row].getFront() - Row.getLook(army) * (BEHIND + random.nextDouble(-WIDE, WIDE));
                lates[i] = random.nextDouble() * SPREAD;
            }
            age = 0.0;
            wait = FLIGHT + SPREAD + random.nextDouble(REST[0], REST[1]);
        }
    }

    /**
     * Draws the arrows.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param lag The time since the last step, in seconds, {@code 0} or negative.
     */
    void render(CommandBuffer commands, int layer, double lag)
    {
        if (age < FLIGHT + SPREAD)
        {
            final int look = Row.getLook(army);
            sprite.setLayer(layer);
            sprite.setAlpha(1.0);
            sprite.setScale(look, 1.0);
            for (int i = 0; i < COUNT; i++)
            {
                final double part = (age + lag - lates[i]) / FLIGHT;
                if (part > 0.0 && part < 1.0)
                {
                    final double rise = HAND * (1.0 - part) + 2.0 * 2.0 * TOP * part * (1.0 - part);
                    sprite.setFrame(FIRST + (int) (part * FRAMES));
                    sprite.render(commands,
                                  field.getColumn(row, xs[i] + look * RANGE * part),
                                  field.getFoot(row) - Math.rint(rise));
                }
            }
            sprite.setScale(1.0, 1.0);
        }
    }
}
