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
 * The battle of the two armies, far behind the duel: three rows of companies, their riders, their arrows and what they
 * leave. It is played from the seed of the match and never ends by itself; the ardour of the two armies, which the
 * scenes give, makes one push, both rest or one flee. It has the colors of the landscape: those of the hour under the
 * light of the weather.
 */
final class Battle
{
    /** The armies, as the names of their pictures end. */
    private static final String[] ARMIES =
    {
        "crimson", "azure"
    };
    /** Ardour of an even fight. */
    private static final double EVEN = 0.5;
    /** Lines the companies of a rank stand off that of their row, from the front: no row is a straight line. */
    private static final int[] SHIFTS =
    {
        0, -1, 1, 0
    };
    /** Columns out of the frame a company is not drawn from. */
    private static final double SIDE = 24.0;
    /** Seconds of the beat of a company after that of the one before. */
    private static final double BEAT = 0.37;

    /** What is drawn from the seed. */
    private final RandomSource random = new RandomSource(0L);
    /** The ground. */
    private final Battlefield field;
    /** The rises. */
    private final Sprite rises;
    /** The companies of each army. */
    private final Sprite[] troops = new Sprite[ARMIES.length];
    /** The rows, from the farthest. */
    private final Row[] rows = new Row[Battlefield.ROWS];
    /** The fallen, the flashes and the dust. */
    private final Traces traces;
    /** The riders. */
    private final Riders riders;
    /** The arrows. */
    private final Arrows arrows;
    /** The noise. */
    private final Clamor clamor = new Clamor();
    /** The ardour of the crimson army. */
    private double crimson = EVEN;
    /** The ardour of the azure army. */
    private double azure = EVEN;
    /** The time, in seconds. */
    private double time;
    /** The last step, in seconds. */
    private double step;

    /**
     * Loads the battle.
     *
     * @param pictures The pictures.
     * @param field The ground.
     */
    Battle(Pictures pictures, Battlefield field)
    {
        super();

        this.field = field;
        rises = pictures.scenery("rises");
        rises.setPivot(rises.getWidth() / 2.0, rises.getHeight());
        final Sprite[] mounted = new Sprite[ARMIES.length];
        for (int i = 0; i < ARMIES.length; i++)
        {
            troops[i] = load(pictures, "company-" + ARMIES[i]);
            mounted[i] = load(pictures, "riders-" + ARMIES[i]);
        }
        final Sprite trace = load(pictures, "traces");
        traces = new Traces(trace, field);
        riders = new Riders(mounted, field, random, traces);
        arrows = new Arrows(trace, field, random);
        for (int i = 0; i < rows.length; i++)
        {
            rows[i] = new Row(i, random, traces);
        }
    }

    /**
     * Loads a sheet whose pictures stand on the ground.
     *
     * @param pictures The pictures.
     * @param name The name of its files.
     * @return The sprite, placed by the middle of its bottom.
     */
    private static Sprite load(Pictures pictures, String name)
    {
        final Sprite sprite = pictures.scenery(name, 1)[0];
        sprite.setPivot(sprite.getWidth() / 2.0, sprite.getHeight());
        return sprite;
    }

    /**
     * Starts the battle of a match: the armies face each other, with the same ardour.
     *
     * @param seed The seed.
     */
    void start(long seed)
    {
        random.reseed(seed);
        crimson = EVEN;
        azure = EVEN;
        clamor.start();
        traces.clear();
        riders.start();
        arrows.start();
        for (final Row row : rows)
        {
            row.start();
        }
        time = 0.0;
        step = 0.0;
    }

    /**
     * Sets the ardour of the armies, until the next call. An army that becomes proud cheers.
     *
     * @param left The ardour of the crimson army, in {@code [0, 1]}.
     * @param right The ardour of the azure army, in {@code [0, 1]}.
     */
    void setMood(double left, double right)
    {
        if (left >= Row.PROUD && crimson < Row.PROUD)
        {
            clamor.raise(Stage.CRY_CRIMSON, Clamor.SHORT);
        }
        if (right >= Row.PROUD && azure < Row.PROUD)
        {
            clamor.raise(Stage.CRY_AZURE, Clamor.SHORT);
        }
        crimson = left;
        azure = right;
    }

    /**
     * Advances the battle by a step.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        step = seconds;
        time += seconds;
        traces.update(seconds);
        int clashes = 0;
        int fights = 0;
        double front = 0.0;
        for (final Row row : rows)
        {
            row.update(seconds, crimson, azure);
            clashes += row.isClashing() ? 1 : 0;
            fights += row.isFighting() ? 1 : 0;
            front += row.getFront() / rows.length;
        }
        final boolean out = riders.isOut();
        riders.update(seconds, front, clashes > 0);
        arrows.update(seconds, rows, clashes > 0);
        clamor.update(seconds, clashes, fights - clashes, Math.max(crimson, azure));
        final int winner = rows[rows.length - 1].getWinner();
        if (!out && riders.isOut())
        {
            clamor.raise(Stage.CRY_CHARGE, Clamor.SHORT);
        }
        else if (winner != Row.NONE)
        {
            clamor.raise(winner == 0 ? Stage.CRY_CRIMSON : Stage.CRY_AZURE, Clamor.LONG);
        }
    }

    /**
     * Draws the battle, between the forest and the mist.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(CommandBuffer commands, int layer, double alpha)
    {
        final double lag = (alpha - 1.0) * step;
        rises.setLayer(layer);
        rises.render(commands, field.getColumn(0, 0.0), field.getFoot(0));
        for (int i = 0; i < rows.length; i++)
        {
            if (i == rows.length - 1)
            {
                riders.render(commands, layer, time, lag);
                traces.renderOthers(commands, layer, Battlefield.LANE);
            }
            traces.renderFallen(commands, layer, i);
            for (int army = 0; army < ARMIES.length; army++)
            {
                render(commands, layer, i, army, lag);
            }
            traces.renderOthers(commands, layer, i);
        }
        arrows.render(commands, layer, lag);
    }

    /**
     * Draws the companies of an army in a row, those of the rear first.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param row The row.
     * @param army The army.
     * @param lag The time since the last step, in seconds, {@code 0} or negative.
     */
    private void render(CommandBuffer commands, int layer, int row, int army, double lag)
    {
        final Sprite sprite = troops[army];
        sprite.setLayer(layer);
        for (int i = Row.COMPANY_COUNT - 1; i >= 0; i--)
        {
            final Company company = rows[row].getCompany(army, i);
            final double x = company.getX(lag);
            final double column = field.getColumn(row, x);
            if (column > -SIDE && column < StageCamera.WIDTH + SIDE)
            {
                // The companies of the rises have their own pictures, smaller and paler.
                final int picture = (row == 0 ? 0 : 2) + company.getKind();
                sprite.setFrame(picture * Pose.FRAMES + company.getPose().getFrame(time + (i + row) * BEAT));
                sprite.setScale(company.isFleeing() ? -1.0 : 1.0, 1.0);
                sprite.render(commands, column, field.getLine(row, x) + SHIFTS[i]);
            }
        }
    }

    /**
     * Returns the noise.
     *
     * @return The noise.
     */
    Clamor getClamor()
    {
        return clamor;
    }

    /**
     * Returns a row, for the tests.
     *
     * @param index Its number, from the farthest.
     * @return The row.
     */
    Row getRow(int index)
    {
        return rows[index];
    }

    /**
     * Returns the riders, for the tests.
     *
     * @return The riders.
     */
    Riders getRiders()
    {
        return riders;
    }

    /**
     * Returns the traces, for the tests.
     *
     * @return The traces.
     */
    Traces getTraces()
    {
        return traces;
    }
}
