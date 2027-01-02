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
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.tilemap.HexagonalLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * A map of hexagons and a piece that takes the cheapest way to the cell pointed at.
 *
 * @since 11.0.0
 */
public final class HexagonsDemo implements Demo
{
    /** Columns of the map. */
    private static final int COLUMNS = 17;
    /** Rows of the map. */
    private static final int ROWS = 9;
    /** Width of a cell, in pixels. */
    private static final int CELL_WIDTH = 36;
    /** Height of a cell, in pixels. */
    private static final int CELL_HEIGHT = 40;
    /** Vertical side of a cell, in pixels. */
    private static final int SIDE = 20;
    /** Tile of the grass. */
    private static final int GRASS = 0;
    /** Tile of the forest. */
    private static final int FOREST = 1;
    /** Tile of the water. */
    private static final int WATER = 2;
    /** Tile of the deep water. */
    private static final int DEEP = 3;
    /** Tile of the rock. */
    private static final int ROCK = 4;
    /** Tile of the way. */
    private static final int WAY = 5;
    /** Tile of the mark. */
    private static final int MARK = 6;
    /** Part of the cells under water. */
    private static final double WATERS = 0.22;
    /** Part of the cells in a forest, over the waters. */
    private static final double FORESTS = 0.5;
    /** Part of the cells of rock, over the forests. */
    private static final double ROCKS = 0.58;
    /** Cost of a forest, a cell of grass being {@code 1}. */
    private static final double FOREST_COST = 3.0;
    /** Speed of the piece, in cells per second. */
    private static final double SPEED = 3.5;
    /** Bottom edge of the frame, in pixels of the map. */
    private static final int BOTTOM = DemoKit.BOTTOM - DemoKit.HEIGHT - 4;
    /** Left edge of the frame, in pixels of the map. */
    private static final int LEFT = -5;
    /** From the middle of a cell to the foot of the piece, in pixels. */
    private static final double FOOT = 8.0;
    /** Color around the map. */
    private static final int BACK = 0xFF243048;
    /** Seed of the lands. */
    private static final long SEED = 11L;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The land. */
    private final TileMap land;
    /** The way and the mark. */
    private final TileMap marks;
    /** The places of the cells. */
    private final HexagonalLayout layout =
        new HexagonalLayout(COLUMNS, ROWS, CELL_WIDTH, CELL_HEIGHT, SIDE, TileStagger.ODD_ROWS);
    /** The drawing of the land. */
    private final TileLayoutView landView;
    /** The drawing of the marks. */
    private final TileLayoutView marksView;
    /** The piece. */
    private final Image piece;
    /** The pointer. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** The random lands. */
    private final RandomSource random = new RandomSource(SEED);
    /** The walk. */
    private final Route route;
    /** The goal. */
    private int goal = TileLayout.NONE;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public HexagonsDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final SpriteSheet sheet = kit.loadSheet("hexagons-land", CELL_WIDTH, CELL_HEIGHT);
        land = new TileMap(kit.getSheets(), sheet.getId(), COLUMNS, ROWS);
        kit.own(land::close);
        marks = new TileMap(kit.getSheets(), sheet.getId(), COLUMNS, ROWS);
        kit.own(marks::close);
        marks.setLayer(1);
        landView = new TileLayoutView(land, layout);
        marksView = new TileLayoutView(marks, layout);
        piece = kit.loadImage("hexagons-piece");
        route = new Route(new Land(land), GridMoves.HEXAGON_ODD_ROWS, COLUMNS / 2, ROWS / 2, SPEED);
        renew();
    }

    /**
     * Returns the walk.
     *
     * @return The walk.
     */
    Route getRoute()
    {
        return route;
    }

    /**
     * Draws a new land around the piece.
     */
    private void renew()
    {
        for (int cell = 0; cell < COLUMNS * ROWS; cell++)
        {
            final int tx = cell % COLUMNS;
            final int ty = cell / COLUMNS;
            final double chance = random.nextDouble();
            final int tile;
            if (Math.abs(tx - route.getToX()) <= 1 && Math.abs(ty - route.getToY()) <= 1)
            {
                tile = GRASS;
            }
            else if (chance < WATERS)
            {
                tile = WATER;
            }
            else if (chance < FORESTS)
            {
                tile = FOREST;
            }
            else
            {
                tile = chance < ROCKS ? ROCK : GRASS;
            }
            land.set(tx, ty, tile);
        }
        route.getPath().clear();
        goal = TileLayout.NONE;
    }

    /**
     * Floods or dries the cell pointed at, if the piece is not there.
     */
    private void flood()
    {
        final int tx = layout.getColumn(goal);
        final int ty = layout.getRow(goal);
        if (tx != route.getToX() || ty != route.getToY())
        {
            land.set(tx, ty, land.get(tx, ty) == DEEP ? GRASS : DEEP);
            route.go(tx, ty);
        }
    }

    /**
     * Chooses the goal.
     */
    private void choose()
    {
        if (hand.isIdle())
        {
            if (route.isArrived())
            {
                final int next = random.nextInt(COLUMNS * ROWS);
                goal = route.go(next % COLUMNS, next / COLUMNS) ? next : TileLayout.NONE;
            }
        }
        else
        {
            final int pointed = layout.getCellAt(hand.getX() + LEFT, DemoKit.HEIGHT - hand.getY() + BOTTOM);
            if (pointed != TileLayout.NONE && pointed != goal)
            {
                goal = pointed;
                route.go(layout.getColumn(goal), layout.getRow(goal));
            }
        }
    }

    /**
     * Marks the way and the goal.
     */
    private void mark()
    {
        for (int cell = 0; cell < COLUMNS * ROWS; cell++)
        {
            marks.clear(cell % COLUMNS, cell / COLUMNS);
        }
        for (int i = route.getIndex(); i < route.getPath().getLength(); i++)
        {
            marks.set(route.getPath().getX(i), route.getPath().getY(i), WAY);
        }
        if (goal != TileLayout.NONE)
        {
            marks.set(layout.getColumn(goal), layout.getRow(goal), MARK);
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            renew();
        }
        hand.update(controls, seconds);
        choose();
        if (controls.wasPressed(DemoControls.SECOND) && goal != TileLayout.NONE)
        {
            hand.hold();
            flood();
        }
        route.update(seconds);
        mark();
        final Report report = kit.getReport();
        report.set(0, "cells", Math.max(0, route.getPath().getLength() - 1));
        report.set(1, "cost", Math.round(route.getPath().getCost()));
    }

    /**
     * Returns the middle of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The place, in pixels of the frame.
     */
    private double getCenterX(int tx, int ty)
    {
        return layout.getCellLeft(tx, ty) + CELL_WIDTH / 2.0 - LEFT;
    }

    /**
     * Returns the middle of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The place, in pixels of the frame, down.
     */
    private double getCenterY(int tx, int ty)
    {
        return DemoKit.HEIGHT + BOTTOM - (layout.getCellBottom(tx, ty) + CELL_HEIGHT / 2.0);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        landView.render(commands, LEFT, BOTTOM, DemoKit.WIDTH, DemoKit.HEIGHT);
        marksView.render(commands, LEFT, BOTTOM, DemoKit.WIDTH, DemoKit.HEIGHT);
        final int fromX = route.getFromX();
        final int fromY = route.getFromY();
        final double x = route.mix(getCenterX(fromX, fromY), getCenterX(route.getToX(), route.getToY()));
        final double y = route.mix(getCenterY(fromX, fromY), getCenterY(route.getToX(), route.getToY()));
        piece.draw(commands)
             .position((float) (x - piece.getWidth() / 2.0), (float) (y + FOOT - piece.getHeight()))
             .layer(2);
    }

    /**
     * What a cell costs.
     *
     * @param land The land.
     */
    private record Land(TileMap land) implements CostGrid
    {
        @Override
        public int getWidth()
        {
            return land.getWidth();
        }

        @Override
        public int getHeight()
        {
            return land.getHeight();
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            final int tile = land.get(x, y);
            return tile == GRASS || tile == FOREST;
        }

        @Override
        public double getCost(int x, int y)
        {
            return land.get(x, y) == FOREST ? FOREST_COST : 1.0;
        }
    }
}
