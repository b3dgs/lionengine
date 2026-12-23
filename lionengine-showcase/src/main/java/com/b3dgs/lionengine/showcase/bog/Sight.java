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
package com.b3dgs.lionengine.showcase.bog;

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What each side sees and has explored (real-time-strategy.md, "Fog"; ADR-0286), every {@value #PERIOD} steps (slot
 * {@value #SLOT}): the cells whose center is within the sight of one of its units (from its feet) or of its complete
 * buildings (from the nearest point of the footprint), {@value #SITE_SIGHT} cells for a site; a worker inside a mine
 * sees nothing. A cell seen is explored for the rest of the match. A building of another side on a cell seen is seen
 * by the side and stays drawn for it under the veil.
 *
 * <p>
 * The fog decides what the rules let a side target: with {@link Fog#OFF} everything is seen; with
 * {@link Fog#EXPLORED} a side sees what it has explored; with {@link Fog#FULL} only what it sees now. The view draws
 * the shroud and the veil from the cells and their revision.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sight implements GameSystem
{
    /** Slot of the system: after the economy, before the end of the match. */
    static final int SLOT = 4700;
    /** Steps between two updates. */
    public static final int PERIOD = 6;
    /** Sight of a site, in cells. */
    static final int SITE_SIGHT = 2;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The objects. */
    private final Board board;
    /** The option of the fog. */
    private final Fog fog;
    /** The cells each side sees, by side then {@code y * size + x}. */
    private final boolean[][] visible;
    /** The cells each side has explored. */
    private final boolean[][] explored;
    /** The count of the updates of each side. */
    private final int[] revisions = new int[Side.COUNT];
    /** The count of the changes of the explored cells of each side. */
    private final int[] discoveries = new int[Side.COUNT];
    /** The side of the map, in cells. */
    private final int size;
    /** Steps since the last update. */
    private int steps;

    /**
     * Returns the sight of a match, nothing seen yet.
     *
     * @param board The objects.
     * @param fog The option of the fog.
     * @return The sight.
     */
    static Sight create(Board board, Fog fog)
    {
        return new Sight(board, Level.SIZE, fog);
    }

    /**
     * Creates the sight of a match.
     *
     * @param board The objects.
     * @param size The side of the map, in cells.
     * @param fog The option of the fog.
     */
    Sight(Board board, int size, Fog fog)
    {
        this.board = board;
        this.size = size;
        this.fog = fog;
        visible = new boolean[Side.COUNT][size * size];
        explored = new boolean[Side.COUNT][size * size];
    }

    /**
     * Returns the option of the fog.
     *
     * @return The option.
     */
    public Fog getFog()
    {
        return fog;
    }

    /**
     * Computes what each side sees now.
     */
    void look()
    {
        for (int side = 1; side <= Side.COUNT; side++)
        {
            final boolean[] seen = visible[side - 1];
            Arrays.fill(seen, false);
            lookFromUnits(side, seen);
            lookFromBuildings(side, seen);
            final boolean[] known = explored[side - 1];
            boolean found = false;
            for (int cell = 0; cell < seen.length; cell++)
            {
                found |= seen[cell] && !known[cell];
                known[cell] |= seen[cell];
            }
            discoveries[side - 1] += found ? 1 : 0;
            revisions[side - 1]++;
            markBuildings(side, seen);
        }
    }

    /**
     * Marks the cells the units of a side see.
     *
     * @param side The side.
     * @param seen The cells seen.
     */
    private void lookFromUnits(int side, boolean[] seen)
    {
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            if (unit.getSide() == side && !unit.isDead() && !unit.getChore().isHidden())
            {
                final Transformable position = board.getPosition(id);
                final double x = position.getX();
                final double y = position.getY();
                disc(seen, x, y, x, y, unit.getKind().getSight());
            }
        }
    }

    /**
     * Marks the cells the buildings of a side see: its complete buildings with their sight, its sites with
     * {@value #SITE_SIGHT} cells.
     *
     * @param side The side.
     * @param seen The cells seen.
     */
    private void lookFromBuildings(int side, boolean[] seen)
    {
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            if (building.getSide() == side && building.isStanding())
            {
                final int reach = building.isComplete() ? building.getKind().getSight() : SITE_SIGHT;
                final int left = building.getCellX();
                final int bottom = building.getCellY();
                final int right = left + building.getKind().getSize();
                final int top = bottom + building.getKind().getSize();
                disc(seen, left, bottom, right, top, reach);
            }
        }
    }

    /**
     * Marks the cells whose center is within a radius of a rectangle.
     *
     * @param seen The cells seen.
     * @param left The left of the rectangle, in meters.
     * @param bottom The bottom of the rectangle, in meters.
     * @param right The right of the rectangle, in meters.
     * @param top The top of the rectangle, in meters.
     * @param radius The radius, in cells.
     */
    private void disc(boolean[] seen, double left, double bottom, double right, double top, int radius)
    {
        final int fromX = Math.max(0, (int) Math.floor(left - radius));
        final int toX = Math.min(size - 1, (int) Math.floor(right + radius));
        final int fromY = Math.max(0, (int) Math.floor(bottom - radius));
        final int toY = Math.min(size - 1, (int) Math.floor(top + radius));
        final double square = (double) radius * radius;
        for (int y = fromY; y <= toY; y++)
        {
            final double dy = Math.max(0.0, Math.max(bottom - (y + HALF), y + HALF - top));
            for (int x = fromX; x <= toX; x++)
            {
                final double dx = Math.max(0.0, Math.max(left - (x + HALF), x + HALF - right));
                if (dx * dx + dy * dy <= square)
                {
                    seen[y * size + x] = true;
                }
            }
        }
    }

    /**
     * Marks the standing buildings of the other sides on the cells a side sees as seen by it.
     *
     * @param side The side.
     * @param seen The cells it sees.
     */
    private void markBuildings(int side, boolean[] seen)
    {
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            if (building.getSide() != side && building.isStanding() && covers(seen, building))
            {
                building.see(side);
            }
        }
    }

    /**
     * Tells whether a footprint has a cell in a set.
     *
     * @param cells The set of cells.
     * @param building The building.
     * @return {@code true} if one of its cells is in the set.
     */
    private boolean covers(boolean[] cells, Building building)
    {
        final int across = building.getKind().getSize();
        boolean found = false;
        for (int y = building.getCellY(); y < building.getCellY() + across && !found; y++)
        {
            for (int x = building.getCellX(); x < building.getCellX() + across && !found; x++)
            {
                found = isInside(x, y) && cells[y * size + x];
            }
        }
        return found;
    }

    /**
     * Tells whether a cell is inside the map.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if inside.
     */
    private boolean isInside(int x, int y)
    {
        return x >= 0 && y >= 0 && x < size && y < size;
    }

    /**
     * Tells whether a side sees a cell now, by the fog: always with {@link Fog#OFF}, once explored with
     * {@link Fog#EXPLORED}, while one of its units or buildings sees it with {@link Fog#FULL}.
     *
     * @param side The side.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if seen; {@code false} outside the map.
     */
    public boolean sees(int side, int x, int y)
    {
        final boolean seen;
        if (!isInside(x, y))
        {
            seen = false;
        }
        else if (fog == Fog.OFF)
        {
            seen = true;
        }
        else
        {
            seen = fog == Fog.EXPLORED ? explored[side - 1][y * size + x] : visible[side - 1][y * size + x];
        }
        return seen;
    }

    /**
     * Tells whether a side sees a point now.
     *
     * @param side The side.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return {@code true} if seen.
     */
    public boolean sees(int side, double x, double y)
    {
        return sees(side, (int) Math.floor(x), (int) Math.floor(y));
    }

    /**
     * Tells whether a side has explored a cell: always with {@link Fog#OFF}.
     *
     * @param side The side.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if explored; {@code false} outside the map.
     */
    public boolean isExplored(int side, int x, int y)
    {
        return isInside(x, y) && (fog == Fog.OFF || explored[side - 1][y * size + x]);
    }

    /**
     * Tells whether a side has explored every cell of a square.
     *
     * @param side The side.
     * @param x The column of the bottom-left cell.
     * @param y The row of the bottom-left cell.
     * @param across The side of the square, in cells.
     * @return {@code true} if every cell is explored.
     */
    public boolean isExplored(int side, int x, int y, int across)
    {
        boolean known = true;
        for (int row = y; row < y + across && known; row++)
        {
            for (int column = x; column < x + across && known; column++)
            {
                known = isExplored(side, column, row);
            }
        }
        return known;
    }

    /**
     * Tells whether a side knows a building: its own, or one of another side it has seen (any cell of it explored
     * with {@link Fog#EXPLORED}, everything with {@link Fog#OFF}).
     *
     * @param side The side.
     * @param building The building, standing.
     * @return {@code true} if known.
     */
    public boolean knows(int side, Building building)
    {
        final boolean known;
        if (fog == Fog.OFF || building.getSide() == side)
        {
            known = true;
        }
        else if (fog == Fog.EXPLORED)
        {
            known = covers(explored[side - 1], building);
        }
        else
        {
            known = building.isSeenBy(side);
        }
        return known;
    }

    /**
     * Tells whether a side sees a cell now, whatever the fog: the cells of its sight discs.
     *
     * @param side The side.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if one of its units or buildings sees it.
     */
    public boolean isVisible(int side, int x, int y)
    {
        return isInside(x, y) && visible[side - 1][y * size + x];
    }

    /**
     * Returns the count of the updates of a side, for the view.
     *
     * @param side The side.
     * @return The count.
     */
    public int getRevision(int side)
    {
        return revisions[side - 1];
    }

    /**
     * Returns the count of the updates of a side that explored new cells, for the field of its trees.
     *
     * @param side The side.
     * @return The count.
     */
    int getDiscoveries(int side)
    {
        return discoveries[side - 1];
    }

    @Override
    public void update(double stepSeconds)
    {
        steps++;
        if (steps >= PERIOD)
        {
            steps = 0;
            look();
        }
    }

    /**
     * Tells whether a side has explored the middle of a mine.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @param mine The mine.
     * @return {@code true} if explored.
     */
    public boolean isExplored(int side, Mine mine)
    {
        return isExplored(side, mine.getCellX() + 1, mine.getCellY() + 1);
    }
}
