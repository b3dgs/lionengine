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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.List;

/**
 * What the move tool holds: a decoration, or a whole ground with what stands on it.
 */
final class GroundHold
{
    /** What the maps teach. */
    private final GroundSet set;
    /** The map as it is. */
    private final GroundMap map;
    /** The decoration, {@code null} for a ground. */
    private final GroundThings.Placed thing;
    /** The ground, {@code null} for a decoration. */
    private final GroundPart part;
    /** The map without it. */
    private final GroundMap rest;
    /** The grounds without it, {@code null} for a ground. */
    private final GroundStand stand;
    /** Its cells. */
    private final List<GroundThing.Cell> cells;

    /**
     * Hold a decoration.
     * 
     * @param board The ground of the level.
     * @param thing The decoration.
     */
    private GroundHold(GroundBoard board, GroundThings.Placed thing)
    {
        super();
        set = board.getSet();
        map = board.getMap();
        this.thing = thing;
        part = null;
        rest = board.getStand().remove(thing);
        stand = new GroundStand(set, rest);
        cells = thing.thing().move(thing.x(), thing.y());
    }

    /**
     * Hold a ground.
     * 
     * @param board The ground of the level.
     * @param part The ground.
     */
    private GroundHold(GroundBoard board, GroundPart part)
    {
        super();
        set = board.getSet();
        map = board.getMap();
        thing = null;
        this.part = part;
        rest = part.getRest();
        stand = null;
        cells = part.getCells();
    }

    /**
     * Find what is at a cell.
     * 
     * @param board The ground of the level.
     * @param x The column.
     * @param y The row.
     * @param ground {@code true} for the ground even under a decoration.
     * @return The decoration, else the ground; {@code null} for none.
     */
    static GroundHold find(GroundBoard board, int x, int y, boolean ground)
    {
        final GroundThings.Placed thing = ground ? null : board.getStand().find(x, y);
        GroundHold held = null;
        if (thing != null)
        {
            held = new GroundHold(board, thing);
        }
        else if (board.getMap().isIn(x, y))
        {
            final GroundPart part = new GroundParts(board.getSet(), board.getMap(), board.getStand()).get(x, y);
            held = part == null ? null : new GroundHold(board, part);
        }
        return held;
    }

    /**
     * Get its cells where it is.
     * 
     * @return The cells.
     */
    List<GroundThing.Cell> getCells()
    {
        return cells;
    }

    /**
     * Get the map without it.
     * 
     * @return The map.
     */
    GroundMap getRest()
    {
        return rest;
    }

    /**
     * Tell whether it is a whole ground.
     * 
     * @return {@code true} for a ground, {@code false} for a decoration.
     */
    boolean isGround()
    {
        return part != null;
    }

    /**
     * Tell whether it may leave its place.
     * 
     * @return {@code false} for a ground joined to another one.
     */
    boolean isApart()
    {
        return part == null || part.isApart();
    }

    /**
     * Get it at another place: a decoration takes the nearest place where it stands.
     * 
     * @param right The columns to the right.
     * @param up The rows up.
     * @return It there, without a map when it does not fit.
     */
    Spot move(int right, int up)
    {
        Spot spot = null;
        if (right == 0 && up == 0)
        {
            spot = new Spot(cells, map);
        }
        else if (part != null)
        {
            spot = new Spot(List.copyOf(part.move(right, up).values()), part.put(right, up));
        }
        else
        {
            spot = stand.put(thing.thing(), thing.x() + right, thing.y() + up);
        }
        return spot == null ? new Spot(thing.thing().move(thing.x() + right, thing.y() + up), null) : spot;
    }
}
