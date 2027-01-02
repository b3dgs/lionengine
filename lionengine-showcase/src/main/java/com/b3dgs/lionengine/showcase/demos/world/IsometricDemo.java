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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;

/**
 * An isometric village with hills, a walker that goes behind the houses, and the shadows of a lamp at night.
 *
 * @since 11.0.0
 */
public final class IsometricDemo implements Demo
{
    /** Left edge of the frame, in pixels of the map. */
    private static final int LEFT = (Town.SIZE * Town.CELL_WIDTH - DemoKit.WIDTH) / 2;
    /** Bottom edge of the frame, in pixels of the map. */
    private static final int BOTTOM = -64;
    /** Lowest line of the map, in pixels of the frame. */
    private static final int GROUND = DemoKit.HEIGHT + BOTTOM;
    /** Color around the map. */
    private static final int BACK = 0xFF384868;
    /** Light of the night. */
    private static final int NIGHT_LIGHT = 0x303868;
    /** Color of the lamp. */
    private static final int LAMP = 0xFFD890;
    /** Radius of the lamp, in pixels. */
    private static final float RADIUS = 190.0F;
    /** Intensity of the lamp. */
    private static final float INTENSITY = 1.6F;
    /** Height of a building, in pixels. */
    private static final int THING_HEIGHT = 60;
    /** Width of a walker, in pixels. */
    private static final int WALKER_WIDTH = 10;
    /** Height of a walker, in pixels. */
    private static final int WALKER_HEIGHT = 14;
    /** Images of a walk. */
    private static final int FRAMES = 4;
    /** Images of a walk in a second. */
    private static final double PACE = 7.0;
    /** Speed of the walker, in cells per second. */
    private static final double SPEED = 1.8;
    /** First column and row of the walker. */
    private static final int START = 5;
    /** Middle of a cell. */
    private static final double HALF = 0.5;
    /** Turn of the lamp alone, in radians per second. */
    private static final double TURN = 0.6;
    /** Reach of the lamp alone, in pixels. */
    private static final double REACH = 110.0;
    /** Seed of the walks. */
    private static final long SEED = 5L;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The map. */
    private final Town town;
    /** The images of the walker. */
    private final SpriteSheet walker;
    /** The mark of the cell. */
    private final Image mark;
    /** The pointer. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** The walk. */
    private final Route route;
    /** The random walks. */
    private final RandomSource random = new RandomSource(SEED);
    /** The cell pointed at. */
    private int cell = TileLayout.NONE;
    /** Whether it is night. */
    private boolean night;
    /** Time, in seconds. */
    private double time;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public IsometricDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final SpriteSheet ground = kit.loadSheet("isometric-ground", Town.CELL_WIDTH, Town.CELL_HEIGHT + Town.EARTH);
        final SpriteSheet things = kit.loadSheet("isometric-things", Town.CELL_WIDTH, THING_HEIGHT);
        town = new Town(kit.getSheets(), ground.getId(), things.getId());
        kit.own(town::close);
        walker = kit.loadSheet("crowd-walkers", WALKER_WIDTH, WALKER_HEIGHT);
        mark = kit.loadImage("isometric-mark");
        route = new Route(town, GridMoves.FOUR, START, START, SPEED);
    }

    /**
     * Returns the map.
     *
     * @return The map.
     */
    Town getTown()
    {
        return town;
    }

    /**
     * Changes what stands on the cell pointed at, if the walker is not there.
     */
    private void build()
    {
        if (cell != TileLayout.NONE)
        {
            final int tx = town.getLayout().getColumn(cell);
            final int ty = town.getLayout().getRow(cell);
            final boolean left = tx == route.getFromX() && ty == route.getFromY();
            final boolean reached = tx == route.getToX() && ty == route.getToY();
            if (!left && !reached)
            {
                town.change(tx, ty);
                route.getPath().clear();
            }
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        time += seconds;
        hand.update(controls, seconds);
        if (hand.isIdle())
        {
            hand.place(DemoKit.WIDTH / 2.0 + 2.0 * REACH * Turn.cos(time * TURN),
                       DemoKit.HEIGHT / 2.0 + REACH / 2.0 * Turn.sin(time * TURN * 2.0));
        }
        cell = town.getCellAt(hand.getX() + LEFT, DemoKit.HEIGHT - hand.getY() + BOTTOM);
        if (controls.wasPressed(DemoControls.FIRST) || controls.wasPointed())
        {
            hand.hold();
            build();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            night = !night;
        }
        if (route.isArrived())
        {
            route.go(random.nextInt(Town.SIZE), random.nextInt(Town.SIZE));
        }
        route.update(seconds);
        kit.getReport().set(0, "light", night ? "night" : "day");
    }

    /**
     * Draws the walker.
     *
     * @param commands The commands of the frame.
     */
    private void renderWalker(CommandBuffer commands)
    {
        final IsometricLayout layout = town.getLayout();
        final double gx = route.mix(route.getFromX(), route.getToX()) + HALF;
        final double gy = route.mix(route.getFromY(), route.getToY()) + HALF;
        final double rise = route.mix(town.getPixels(route.getFromX(), route.getFromY()),
                                      town.getPixels(route.getToX(), route.getToY()));
        final double feet = layout.toPixelY(gx, gy);
        final int side = route.getToX() - route.getFromX() < 0 || route.getToY() - route.getFromY() > 0 ? FRAMES : 0;
        final int frame = route.isArrived() ? 0 : (int) (time * PACE) % FRAMES;
        walker.draw(commands, side + frame)
              .position((float) (layout.toPixelX(gx, gy) - LEFT - WALKER_WIDTH / 2.0),
                        (float) (GROUND - feet - rise - WALKER_HEIGHT))
              .layer(town.getLayerAt(feet));
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        town.render(commands, LEFT, BOTTOM);
        renderWalker(commands);
        if (night)
        {
            commands.lighting(town.getTopLayer(), NIGHT_LIGHT);
            commands.light((float) hand.getX(), (float) hand.getY(), RADIUS, LAMP, INTENSITY).lightSize(2.0F);
            town.getShadows().render(commands, LEFT, BOTTOM, DemoKit.WIDTH, DemoKit.HEIGHT, 0);
        }
        if (cell != TileLayout.NONE)
        {
            final int tx = town.getLayout().getColumn(cell);
            final int ty = town.getLayout().getRow(cell);
            final int line = town.getLayout().getCellBottom(tx, ty) + Town.CELL_HEIGHT + town.getPixels(tx, ty);
            mark.draw(commands)
                .position((float) ((double) town.getLayout().getCellLeft(tx, ty) - LEFT),
                          (float) ((double) GROUND - line))
                .layer(town.getTopLayer() + 1);
        }
    }
}
