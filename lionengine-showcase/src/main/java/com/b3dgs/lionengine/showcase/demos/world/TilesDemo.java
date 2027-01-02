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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Islands drawn and dug by hand, whose shores join by themselves.
 *
 * @since 11.0.0
 */
public final class TilesDemo implements Demo
{
    /** Size of a tile, in pixels. */
    private static final int TILE = 16;
    /** Width of the map, in tiles. */
    private static final int WIDTH = DemoKit.WIDTH / TILE;
    /** Height of the map, in tiles. */
    private static final int HEIGHT = 18;
    /** Number of islands of a new map. */
    private static final int ISLANDS = 7;
    /** Smallest radius of an island, in tiles. */
    private static final double SMALLEST = 1.5;
    /** Differences of radius, in tiles. */
    private static final double SPREAD = 3.0;
    /** Cells of the brush, across and down. */
    private static final int BRUSH = 2;
    /** Color of the mark of the brush. */
    private static final int MARK = 0xFFFFFFFF;
    /** Speed of the brush alone, in radians per second. */
    private static final double TURN = 0.5;
    /** Turns across of the brush alone. */
    private static final double ACROSS = 1.7;
    /** Turns down of the brush alone. */
    private static final double DOWN = 2.9;
    /** Part of the view the brush alone crosses. */
    private static final double REACH = 0.44;
    /** Seconds the brush alone builds, then digs. */
    private static final double PERIOD = 5.0;
    /** Seed of the maps. */
    private static final long SEED = 7L;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The sea. */
    private final Image sea;
    /** The land. */
    private final TileMap map;
    /** The brush. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** The random islands. */
    private final RandomSource random = new RandomSource(SEED);
    /** Number of tiles changed since the map is there. */
    private long changes;
    /** Whether the brush digs. */
    private boolean digging;
    /** Time of the brush alone, in seconds. */
    private double alone;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public TilesDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        sea = kit.loadImage("tiles-sea");
        final SpriteSheet sheet = kit.loadSheet("tiles-island", TILE, TILE);
        map = new TileMap(kit.getSheets(), sheet.getId(), WIDTH, HEIGHT);
        kit.own(map::close);
        map.getTileset().setAutoTileRules(IslandRules.create());
        map.setLayer(1);
        map.addTileChangedListener((tx, ty, oldTile, newTile) -> changes++);
        renew();
    }

    /**
     * Returns the land.
     *
     * @return The map.
     */
    TileMap getMap()
    {
        return map;
    }

    /**
     * Draws new islands.
     */
    private void renew()
    {
        for (int cell = 0; cell < WIDTH * HEIGHT; cell++)
        {
            map.clear(cell % WIDTH, cell / WIDTH);
        }
        for (int i = 0; i < ISLANDS; i++)
        {
            final double x = random.nextDouble() * WIDTH;
            final double y = random.nextDouble() * HEIGHT;
            final double radius = SMALLEST + SPREAD * random.nextDouble();
            for (int cell = 0; cell < WIDTH * HEIGHT; cell++)
            {
                final int row = cell / WIDTH;
                if (Math.hypot(cell % WIDTH - x, row - y) < radius)
                {
                    map.set(cell % WIDTH, cell / WIDTH, IslandRules.INSIDE);
                }
            }
        }
        map.autoTile();
        changes = 0;
    }

    /**
     * Returns the column of the brush.
     *
     * @return The column.
     */
    private int getColumn()
    {
        return Math.clamp((int) (hand.getX() / TILE), 0, WIDTH - BRUSH);
    }

    /**
     * Returns the row of the brush.
     *
     * @return The row, from the bottom.
     */
    private int getRow()
    {
        return Math.clamp((int) ((DemoKit.BOTTOM - hand.getY()) / TILE), 0, HEIGHT - BRUSH);
    }

    /**
     * Builds or digs under the brush.
     */
    private void paint()
    {
        for (int i = 0; i < BRUSH * BRUSH; i++)
        {
            final int tx = getColumn() + i % BRUSH;
            final int ty = getRow() + i / BRUSH;
            if (digging && !map.isEmpty(tx, ty))
            {
                map.destroy(tx, ty);
            }
            else if (!digging && map.isEmpty(tx, ty))
            {
                map.place(tx, ty, IslandRules.INSIDE);
            }
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            digging = !digging;
            hand.hold();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            renew();
        }
        hand.update(controls, seconds);
        if (hand.isIdle())
        {
            final double before = alone;
            alone += seconds;
            hand.place(DemoKit.WIDTH * (1.0 / 2.0 + REACH * Turn.sin(ACROSS * TURN * alone)),
                       (DemoKit.TOP + DemoKit.BOTTOM) / 2.0 + DemoKit.HEIGHT * REACH * Turn.sin(DOWN * TURN * alone));
            digging = (int) (before / PERIOD) == (int) (alone / PERIOD) ? digging : !digging;
        }
        if (hand.isIdle() || controls.isPointing() || controls.isMoving())
        {
            paint();
        }
        final Report report = kit.getReport();
        report.set(0, "tool", digging ? "dig" : "build");
        report.set(1, "changes", changes);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        sea.draw(commands);
        map.render(commands, 0, DemoKit.BOTTOM - DemoKit.HEIGHT, DemoKit.WIDTH, DemoKit.HEIGHT);
        final int size = BRUSH * TILE;
        final int left = getColumn() * TILE;
        final int top = DemoKit.BOTTOM - (getRow() + BRUSH) * TILE;
        final Shapes pen = kit.getShapes();
        pen.layer(2).color(MARK).rectangle(commands, (float) left, (float) top, (float) size, (float) size);
    }
}
