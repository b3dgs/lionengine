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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A picture painted into a texture, stroke after stroke, and shown three more times as any image.
 *
 * @since 11.0.0
 */
public final class TargetDemo implements Demo
{
    /** Width of the picture, in pixels. */
    private static final int WIDTH = 380;
    /** Height of the picture, in pixels. */
    private static final int HEIGHT = 244;
    /** Left edge of the picture, in pixels. */
    private static final int LEFT = 20;
    /** Top of the picture, in pixels. */
    private static final int TOP = 52;
    /** Width of the frame of the picture, in pixels. */
    private static final double FRAME = 6.0;
    /** Commands of a step. */
    private static final int CAPACITY = 64;
    /** Colors of the brush. */
    private static final int[] COLORS =
    {
        0xFFE0503C, 0xFFF4A83C, 0xFF3CA860, 0xFF3C78E0, 0xFF9050D0, 0xFF202838
    };
    /** Color of the paper. */
    private static final int PAPER = 0xFFF6F0E0;
    /** Color of the wall. */
    private static final int BACK = 0xFF3A4460;
    /** Color of the frame. */
    private static final int WOOD = 0xFF8A5A34;
    /** Width of the brush, in pixels. */
    private static final float BRUSH = 9.0F;
    /** Speed of the brush, in pixels per second. */
    private static final double SPEED = 220.0;
    /** Speed of the brush alone, in radians per second. */
    private static final double TURN = 1.1;
    /** Turns across of the brush alone. */
    private static final double ACROSS = 3.0;
    /** Turns down of the brush alone. */
    private static final double DOWN = 4.1;
    /** Part of the picture the brush alone crosses. */
    private static final double REACH = 0.42;
    /** Seconds without a move of the player before the brush moves alone. */
    private static final double WAIT = 3.0;
    /** Seconds the brush alone keeps a color. */
    private static final double COLOR_TIME = 5.0;
    /** Size of a copy. */
    private static final float SMALL = 0.3F;
    /** Middle of the copies, in pixels. */
    private static final float COPY_X = 522.0F;
    /** Middle of each copy, in pixels. */
    private static final float[] COPY_Y =
    {
        76.0F, 167.0F, 258.0F
    };
    /** Tint of each copy. */
    private static final int[] COPY_TINTS =
    {
        0xFFFFFFFF, 0xFFFFFFFF, 0xFF70A0FF
    };
    /** Turn of the second copy, in degrees per second. */
    private static final double SPIN_SPEED = 40.0;
    /** Degrees of a turn. */
    private static final double FULL = 360.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The texture. */
    private final int picture;
    /** The strokes of the step, in pixels of the picture. */
    private final CommandBuffer strokes = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
    /** Place of the brush in the picture, in pixels. */
    private double x = WIDTH / 2.0;
    /** Place of the brush in the picture, in pixels. */
    private double y = HEIGHT / 2.0;
    /** Angle of the brush alone, in radians. */
    private double angle;
    /** Seconds since the last move of the player. */
    private double idle = WAIT;
    /** Seconds of the color. */
    private double colored;
    /** The color. */
    private int color;
    /** Whether the paper is blank. */
    private boolean blank = true;
    /** Turn of the second copy, in degrees. */
    private double spin;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public TargetDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        picture = kit.getTextures().createTarget(WIDTH, HEIGHT);
        kit.own(() -> kit.getTextures().release(picture));
    }

    /**
     * Returns the strokes to draw at the next frame.
     *
     * @return The number of commands.
     */
    int getStrokes()
    {
        return strokes.size();
    }

    /**
     * Paints from the place of the brush to another.
     *
     * @param toX The new place, in pixels of the picture.
     * @param toY The new place, in pixels of the picture.
     */
    private void paint(double toX, double toY)
    {
        final Shapes pen = kit.getShapes();
        pen.layer(0).color(COLORS[color]).width(BRUSH);
        pen.line(strokes, (float) x, (float) y, (float) toX, (float) toY);
        pen.width(1.0F).fillCircle(strokes, (float) toX, (float) toY, (float) (BRUSH / 2.0));
        x = toX;
        y = toY;
    }

    /**
     * Moves the brush.
     *
     * @param controls What the player does.
     * @param seconds The time of the step, in seconds.
     */
    private void move(DemoControls controls, double seconds)
    {
        idle += seconds;
        if (controls.isPointing())
        {
            final double toX = controls.getPointerX() - LEFT;
            final double toY = controls.getPointerY() - TOP;
            if (idle > seconds)
            {
                x = toX;
                y = toY;
            }
            idle = 0.0;
            paint(toX, toY);
        }
        else if (controls.isMoving())
        {
            idle = 0.0;
            paint(Math.clamp(x + controls.getMoveX() * SPEED * seconds, 0.0, WIDTH),
                  Math.clamp(y - controls.getMoveY() * SPEED * seconds, 0.0, HEIGHT));
        }
        else if (idle >= WAIT)
        {
            moveAlone(seconds);
        }
    }

    /**
     * Moves the brush without the player.
     *
     * @param seconds The time of the step, in seconds.
     */
    private void moveAlone(double seconds)
    {
        angle += TURN * seconds;
        final double toX = WIDTH * (1.0 / 2.0 + REACH * Turn.sin(ACROSS * angle));
        final double toY = HEIGHT * (1.0 / 2.0 + REACH * Turn.sin(DOWN * angle));
        if (Math.hypot(toX - x, toY - y) > SPEED / 2.0)
        {
            x = toX;
            y = toY;
        }
        colored += seconds;
        if (colored >= COLOR_TIME)
        {
            colored = 0.0;
            color = (color + 1) % COLORS.length;
        }
        paint(toX, toY);
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            color = (color + 1) % COLORS.length;
            colored = 0.0;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            strokes.clear();
            blank = true;
        }
        move(controls, seconds);
        spin = (spin + SPIN_SPEED * seconds) % FULL;
        kit.getReport().set(0, "strokes", strokes.size());
    }

    /**
     * Draws the strokes into the texture.
     */
    private void drawStrokes()
    {
        if (blank || !kit.getRenderer().isDrawn(picture))
        {
            strokes.clear();
            kit.fill(strokes, 0, PAPER, 0.0, 0.0, WIDTH, HEIGHT);
            kit.getRenderer().draw(picture, strokes);
            blank = false;
        }
        else if (strokes.size() > 0)
        {
            kit.getRenderer().drawOver(picture, strokes);
        }
        strokes.clear();
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        drawStrokes();
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        kit.fill(commands, 0, WOOD, LEFT - FRAME, TOP - FRAME, WIDTH + 2.0 * FRAME, HEIGHT + 2.0 * FRAME);
        commands.add(picture, 0, 0, WIDTH, HEIGHT).position(LEFT, TOP).layer(1);
        for (int i = 0; i < COPY_Y.length; i++)
        {
            commands.add(picture, 0, 0, WIDTH, HEIGHT)
                    .pivot((float) (WIDTH / 2.0), (float) (HEIGHT / 2.0))
                    .position(COPY_X, COPY_Y[i])
                    .scale(i == 2 ? -SMALL : SMALL, SMALL)
                    .rotation(i == 1 ? (float) spin : 0.0F)
                    .tint(COPY_TINTS[i])
                    .layer(1);
        }
    }
}
