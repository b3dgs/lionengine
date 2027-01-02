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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Tween;
import com.b3dgs.lionengine.TweenSequence;
import com.b3dgs.lionengine.TweenSequenceBuilder;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * The demo of the tweens: every easing with its curve and a ball that follows it, and a sequence that moves, turns and
 * sizes one image on several tracks.
 *
 * @since 11.0.0
 */
public final class TweensDemo implements Demo
{
    /** The number of columns. */
    private static final int COLUMNS = 4;
    /** The left of the cells, in pixels. */
    private static final double LEFT = 14.0;
    /** The top of the cells, in pixels. */
    private static final double TOP = 42.0;
    /** The distance between two columns, in pixels. */
    private static final double COLUMN = 154.0;
    /** The distance between two rows, in pixels. */
    private static final double ROW = 90.0;
    /** The width of a cell, in pixels. */
    private static final double WIDTH = 148.0;
    /** The height of a cell, in pixels. */
    private static final double CELL_HEIGHT = 84.0;
    /** The space between the side of a cell and its curve, in pixels. */
    private static final double SIDE = 12.0;
    /** The place of the start of a curve under the top of its cell, in pixels. */
    private static final double BASE = 72.0;
    /** The height of a curve, in pixels. */
    private static final double RISE = 42.0;
    /** The place of the ball on the right of its curve, in pixels. */
    private static final double BALL_X = 134.0;
    /** The width of a curve, in pixels. */
    private static final double CURVE = 104.0;
    /** The number of lines of a curve. */
    private static final int LINES = 24;
    /** The place of a name under the top of its cell, in pixels. */
    private static final double NAME = 5.0;
    /** The time of a move, in seconds. */
    private static final double SECONDS = 1.6;
    /** The time between two moves, in seconds. */
    private static final double REST_TIME = 0.5;
    /** The slow speed. */
    private static final double SLOW_SPEED = 0.25;
    /** The color of the background. */
    private static final int BACK = 0xFF141A30;
    /** The color of a cell. */
    private static final int CELL = 0xFF202A4A;
    /** The color of a curve. */
    private static final int LINE = 0xFF6C88D0;
    /** The color of a ball. */
    private static final int BALL = 0xFFFFC83C;
    /** The color of a name. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The radius of a mark on a curve, in pixels. */
    private static final float MARK = 3.0F;
    /** The radius of a ball, in pixels. */
    private static final float RADIUS = 6.0F;
    /** The steps of the sequence, in seconds. */
    private static final double STEP = 0.7;
    /** How far the image of the sequence goes, in pixels. */
    private static final double FAR = 44.0;
    /** A whole turn, in degrees. */
    private static final double TURN = 360.0;
    /** The parts of a speed in the report. */
    private static final double PERCENT = 100.0;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The easings. */
    private final Easing[] easings = Easing.values();
    /** The names of the easings. */
    private final String[] names = new String[easings.length];
    /** The balls, one by easing. */
    private final Tween[] balls = new Tween[easings.length];
    /** The time of the curves. */
    private final Tween time = new Tween(0.0, 1.0, SECONDS, Easing.LINEAR);
    /** The points of the curves, by easing. */
    private final double[][] curves = new double[easings.length][LINES + 1];
    /** The sequence. */
    private final TweenSequence sequence;
    /** The track of the height of the image, in pixels. */
    private final int height;
    /** The track of its angle, in degrees. */
    private final int angle;
    /** The track of its scale. */
    private final int size;
    /** The image of the sequence. */
    private final Image star;
    /** The time since the end of the moves, in seconds. */
    private double rest;
    /** {@code true} when slow. */
    private boolean slow;

    /**
     * Creates the demo.
     *
     * @param kit What the demo is given.
     */
    public TweensDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        for (int i = 0; i < easings.length; i++)
        {
            names[i] = easings[i].name().replace('_', ' ');
            balls[i] = new Tween(0.0, 1.0, SECONDS, easings[i]);
            for (int point = 0; point <= LINES; point++)
            {
                curves[i][point] = easings[i].apply((double) point / LINES);
            }
        }
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(-FAR);
        height = builder.track(0.0);
        angle = builder.track(0.0);
        size = builder.track(1.0);
        sequence = builder.to(FAR, STEP, Easing.QUAD_IN_OUT)
                          .with(angle, TURN, STEP, Easing.QUAD_IN_OUT)
                          .to(height, 1.0, STEP, Easing.QUAD_OUT)
                          .to(height, 0.0, STEP, Easing.BOUNCE_OUT)
                          .to(size, 2.0, STEP, Easing.BACK_OUT)
                          .hold(REST_TIME)
                          .to(size, 1.0, STEP, Easing.SMOOTHSTEP)
                          .to(-FAR, STEP, Easing.QUAD_IN_OUT)
                          .with(angle, 0.0, STEP, Easing.QUAD_IN_OUT)
                          .loop()
                          .build();
        star = kit.loadImage("replay-star");
    }

    /**
     * Starts every move again.
     */
    private void restart()
    {
        rest = 0.0;
        time.restart(0.0, 1.0, SECONDS, Easing.LINEAR);
        for (int i = 0; i < easings.length; i++)
        {
            balls[i].restart(0.0, 1.0, SECONDS, easings[i]);
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.SECOND))
        {
            slow = !slow;
        }
        final double step = slow ? SLOW_SPEED * seconds : seconds;
        time.update(step);
        for (final Tween ball : balls)
        {
            ball.update(step);
        }
        sequence.update(step);
        if (time.isFinished())
        {
            rest += step;
        }
        if (rest >= REST_TIME)
        {
            restart();
        }
        if (controls.wasPressed(DemoControls.FIRST))
        {
            restart();
            sequence.restart();
        }
        final Report report = kit.getReport();
        report.set(0, "percent", Math.round(PERCENT * (slow ? SLOW_SPEED : 1.0)));
    }

    /**
     * Returns the left of a cell.
     *
     * @param cell The cell.
     * @return The left, in pixels.
     */
    private static double getX(int cell)
    {
        return LEFT + cell % COLUMNS * COLUMN;
    }

    /**
     * Returns the top of a cell.
     *
     * @param cell The cell.
     * @return The top, in pixels.
     */
    private static double getY(int cell)
    {
        final int row = cell / COLUMNS;
        return TOP + row * ROW;
    }

    /**
     * Draws an easing.
     *
     * @param commands The commands of the frame.
     * @param index The easing.
     */
    private void renderEasing(CommandBuffer commands, int index)
    {
        final double x = getX(index) + SIDE;
        final double base = getY(index) + BASE;
        final Shapes pen = kit.getShapes();
        pen.layer(2).color(LINE);
        for (int i = 0; i < LINES; i++)
        {
            pen.line(commands,
                     (float) (x + CURVE * i / LINES),
                     (float) (base - RISE * curves[index][i]),
                     (float) (x + CURVE * (i + 1) / LINES),
                     (float) (base - RISE * curves[index][i + 1]));
        }
        final float y = (float) (base - RISE * balls[index].getValue());
        pen.layer(2 + 1).color(BALL);
        pen.fillCircle(commands, (float) (x + CURVE * time.getValue()), y, MARK);
        pen.fillCircle(commands, (float) (getX(index) + BALL_X), y, RADIUS);
    }

    /**
     * Draws the image that the sequence moves.
     *
     * @param commands The commands of the frame.
     */
    private void renderSequence(CommandBuffer commands)
    {
        final double x = getX(easings.length) + WIDTH / 2.0 + sequence.getValue();
        final double y = getY(easings.length) + BASE - SIDE - sequence.getValue(height) * RISE / 2.0;
        final double scale = sequence.getValue(size);
        star.draw(commands)
            .position((float) (x - star.getWidth() * scale / 2.0), (float) (y - star.getHeight() * scale / 2.0))
            .scale((float) scale, (float) scale)
            .pivot((float) (star.getWidth() / 2.0), (float) (star.getHeight() / 2.0))
            .rotation((float) sequence.getValue(angle))
            .layer(2);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        for (int i = 0; i <= easings.length; i++)
        {
            kit.fill(commands, 1, CELL, getX(i), getY(i), WIDTH, CELL_HEIGHT);
            final String name = i < names.length ? names[i] : kit.getGame().getStrings().get("tweens.sequence");
            kit.getGame().getText().drawCentered(name, getX(i) + WIDTH / 2.0, getY(i) + NAME, 1, TEXT);
        }
        for (int i = 0; i < easings.length; i++)
        {
            renderEasing(commands, i);
        }
        renderSequence(commands);
    }
}
