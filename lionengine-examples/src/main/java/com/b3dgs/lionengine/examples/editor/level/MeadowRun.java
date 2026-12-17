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
package com.b3dgs.lionengine.examples.editor.level;

import java.util.List;

import com.b3dgs.lionengine.editor.PlaytestRun;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A run of the runner on a level: a box of {@value #WIDTH} by {@value #HEIGHT} meters starting at the point
 * {@value #START}, running at {@value #SPEED} m/s, jumping at {@value #JUMP_SPEED} m/s under a gravity of
 * {@value #GRAVITY} m/s², blocked by every tile of the tile layers; it falls in a gap below the level and exits in the
 * rectangle {@value #EXIT}. One step is {@code 1/rate} s, the update rate of the hook. The level is drawn as gray
 * tiles, the exit green and the runner red, Y up.
 */
final class MeadowRun implements PlaytestRun
{
    /** The speed of a run, in m/s. */
    static final double SPEED = 4.0;
    /** The speed of a jump, in m/s. */
    static final double JUMP_SPEED = 10.0;
    /** The gravity, in m/s². */
    static final double GRAVITY = 30.0;
    /** The width of the runner, in meters. */
    static final double WIDTH = 0.5;
    /** The height of the runner, in meters. */
    static final double HEIGHT = 0.8;
    /** The shape of the start. */
    static final String START = "start";
    /** The shape of the exit. */
    static final String EXIT = "exit";
    /** The state of a run in progress. */
    static final String RUNNING = "RUNNING";
    /** The state of a runner fallen in a gap. */
    static final String FELL = "FELL";
    /** The state of a runner at the exit. */
    static final String EXITED = "EXITED";
    /** The index of the left of a rectangle. */
    private static final int LEFT = 0;
    /** The index of the bottom of a rectangle. */
    private static final int BOTTOM = 1;
    /** The index of the width of a rectangle. */
    private static final int SIDE = 2;
    /** The index of the height of a rectangle. */
    private static final int TALL = 3;
    /** Half of a tile, to the middle of a cell. */
    private static final double HALF = 0.5;
    /** Below the level by this many meters, the runner fell. */
    private static final double FALL = 1.0;
    /** The gap kept between the runner and a tile it touches, in meters. */
    private static final double SKIN = 1.0E-6;
    /** Color of a tile. */
    private static final int TILE = 0xFF808080;
    /** Color of the exit. */
    private static final int GREEN = 0xFF40C040;
    /** Color of the runner. */
    private static final int RED = 0xFFE04040;

    /** The duration of a step, in seconds. */
    private final double step;
    /** The level. */
    private final Level level;
    /** The backend the frames are drawn on. */
    private final RenderBackend backend;
    /** The exit rectangle: x, y, width, height. */
    private final double[] exit;
    /** The white pixel drawn scaled and tinted. */
    private final int pixel;
    /** The commands of a frame. */
    private final CommandBuffer commands;
    /** The pixels of a meter in the frame. */
    private final float scale;
    /** The middle of the feet. */
    private double x;
    /** The feet. */
    private double y;
    /** The vertical speed, in m/s. */
    private double vy;
    /** Whether the runner stands on a tile. */
    private boolean grounded;
    /** Whether the runner jumped in the last step. */
    private boolean jumped;
    /** The state. */
    private String state = RUNNING;

    /**
     * Starts a run.
     *
     * @param level The level.
     * @param backend The backend the frames are drawn on.
     * @param rate The update rate of the game, in steps per second.
     */
    MeadowRun(Level level, RenderBackend backend, int rate)
    {
        step = 1.0 / rate;
        this.level = level;
        this.backend = backend;
        final List<Double> start = find(START).coordinates();
        x = start.get(0).doubleValue();
        y = start.get(1).doubleValue();
        final List<Double> rectangle = find(EXIT).coordinates();
        exit = new double[]
        {
            rectangle.get(LEFT).doubleValue(),
            rectangle.get(BOTTOM).doubleValue(),
            rectangle.get(SIDE).doubleValue(),
            rectangle.get(TALL).doubleValue()
        };
        pixel = backend.getTextureStore().create(1, 1, new int[]
        {
            0xFFFFFFFF
        });
        commands = new CommandBuffer(PlaytestExample.WIDTH, PlaytestExample.HEIGHT, level.width() * level.height() * 2);
        scale = (float) (PlaytestExample.WIDTH / (level.width() * level.tileSize()));
        grounded = isSolid(x, y - SKIN * 2);
    }

    /**
     * Finds a shape of the level.
     *
     * @param name The name of the shape.
     * @return The shape.
     * @throws IllegalArgumentException If the level has no such shape.
     */
    private LevelShape find(String name)
    {
        for (final LevelLayer layer : level.layers())
        {
            if (layer instanceof final ObjectLayer objects)
            {
                for (final LevelShape shape : objects.shapes())
                {
                    if (shape.name().equals(name))
                    {
                        return shape;
                    }
                }
            }
        }
        throw new IllegalArgumentException("Level without the shape " + name);
    }

    /**
     * Tells whether a point is in a tile.
     *
     * @param px The horizontal position, in meters.
     * @param py The vertical position, in meters.
     * @return {@code true} if a tile layer has a tile there.
     */
    private boolean isSolid(double px, double py)
    {
        final int tx = (int) Math.floor(px / level.tileSize());
        final int ty = (int) Math.floor(py / level.tileSize());
        boolean solid = false;
        if (tx >= 0 && ty >= 0 && tx < level.width() && ty < level.height())
        {
            for (final LevelLayer layer : level.layers())
            {
                solid |= layer instanceof final TileLayer tiles && tiles.getTile(tx, ty) != TileMap.EMPTY;
            }
        }
        return solid;
    }

    /**
     * Tells whether the box of the runner at a position overlaps a tile.
     *
     * @param px The middle of the feet.
     * @param py The feet.
     * @return {@code true} if a corner or the middle of a side is in a tile.
     */
    private boolean overlaps(double px, double py)
    {
        final double left = px - WIDTH / 2.0;
        final double right = px + WIDTH / 2.0;
        final double top = py + HEIGHT;
        final double middle = py + HEIGHT / 2.0;
        final boolean bottom = isSolid(left, py) || isSolid(right, py) || isSolid(px, py);
        final boolean upper = isSolid(left, top) || isSolid(right, top) || isSolid(px, top);
        return bottom || upper || isSolid(left, middle) || isSolid(right, middle);
    }

    @Override
    public void step(ActionFrame input)
    {
        jumped = false;
        if (!RUNNING.equals(state))
        {
            return;
        }
        double vx = 0.0;
        if (input.isDown(MeadowRunner.RUN_RIGHT_ACTION))
        {
            vx += SPEED;
        }
        if (input.isDown(MeadowRunner.RUN_LEFT_ACTION))
        {
            vx -= SPEED;
        }
        if (grounded && input.wasPressed(MeadowRunner.JUMP_ACTION))
        {
            vy = JUMP_SPEED;
            jumped = true;
        }
        vy -= GRAVITY * step;
        final double nx = x + vx * step;
        if (!overlaps(nx, y))
        {
            x = nx;
        }
        final double ny = y + vy * step;
        if (overlaps(x, ny))
        {
            if (vy < 0.0)
            {
                y = Math.floor(ny / level.tileSize() + 1.0) * level.tileSize() + SKIN;
            }
            vy = 0.0;
        }
        else
        {
            y = ny;
        }
        grounded = vy <= 0.0 && overlaps(x, y - SKIN * 2);
        updateState();
    }

    /**
     * Updates the state from the position.
     */
    private void updateState()
    {
        if (y < -FALL)
        {
            state = FELL;
        }
        else if (isIn(x, exit[LEFT], exit[SIDE]) && isIn(y, exit[BOTTOM], exit[TALL]))
        {
            state = EXITED;
        }
    }

    /**
     * Tells whether a value is in a span.
     *
     * @param value The value.
     * @param start The start of the span.
     * @param length The length of the span.
     * @return {@code true} if the value is in {@code [start, start + length]}.
     */
    private static boolean isIn(double value, double start, double length)
    {
        return value >= start && value <= start + length;
    }

    @Override
    public Object getValue(String probe)
    {
        return switch (probe)
        {
            case MeadowRunner.X -> Double.valueOf(x);
            case MeadowRunner.Y -> Double.valueOf(y);
            case MeadowRunner.GROUNDED -> Boolean.valueOf(grounded);
            case MeadowRunner.STATE -> state;
            case MeadowRunner.JUMPED -> Boolean.valueOf(jumped);
            default -> throw new IllegalArgumentException("Not a probe: " + probe);
        };
    }

    @Override
    public boolean isEnded()
    {
        return !RUNNING.equals(state);
    }

    @Override
    public void draw()
    {
        commands.clear();
        final double tile = level.tileSize();
        for (int ty = 0; ty < level.height(); ty++)
        {
            for (int tx = 0; tx < level.width(); tx++)
            {
                if (isSolid((tx + HALF) * tile, (ty + HALF) * tile))
                {
                    rectangle(tx * tile, ty * tile, tile, tile, TILE);
                }
            }
        }
        rectangle(exit[LEFT], exit[BOTTOM], exit[SIDE], exit[TALL], GREEN);
        rectangle(x - WIDTH / 2.0, y, WIDTH, HEIGHT, RED);
        backend.present(commands);
    }

    /**
     * Adds a rectangle of the level to the frame.
     *
     * @param left The left, in meters.
     * @param bottom The bottom, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @param color The color.
     */
    private void rectangle(double left, double bottom, double width, double height, int color)
    {
        final float top = (float) (PlaytestExample.HEIGHT - (bottom + height) * scale);
        commands.add(pixel, 0, 0, 1, 1)
                .position((float) (left * scale), top)
                .scale((float) (width * scale), (float) (height * scale))
                .tint(color);
    }

    @Override
    public void close()
    {
        backend.getTextureStore().release(pixel);
    }
}
