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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Mine;
import com.b3dgs.lionengine.showcase.bog.Sight;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What a side sees of the world, and what of it is under a point (real-time-strategy.md, "Selection and orders" and
 * "Fog"; ADR-0286): read by the selection, the orders, the minimap and the drawing.
 */
final class Picking
{
    /** Distance of a click to the middle of the body of a unit that picks it, in meters. */
    static final double PICK_RADIUS = 0.45;
    /** Height of the middle of the body of a unit above its feet, in meters. */
    static final double BODY = 0.5;
    /** Height of the roof of a building above its footprint, in meters. */
    static final double ROOF = 1.0;
    /** Height of a mine above its footprint, in meters. */
    static final double MOUND = 0.5;

    /**
     * Returns the object the player sees under a point of the world: the unit nearest it within {@value #PICK_RADIUS} m
     * of the middle of its body, else the building or the mine drawn there (real-time-strategy.md, "Fog").
     *
     * @param match The match.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The object, {@link Board#NONE} if none.
     */
    static long pick(Match match, double x, double y)
    {
        final long found = pickUnit(match, x, y, PICK_RADIUS, false);
        return found == Board.NONE ? pickBuilding(match, x, y) : found;
    }

    /**
     * Tells whether a side sees an object of the world (real-time-strategy.md, "Fog"; ADR-0286): its own units and
     * buildings, a unit of another side on a cell it sees, a building of another side it knows, a mine on an explored
     * cell, a shot or a body on a cell it sees.
     *
     * @param match The match.
     * @param side The side that looks.
     * @param id The object, alive.
     * @return {@code true} if seen.
     */
    static boolean isSeen(Match match, int side, long id)
    {
        final Board board = match.getBoard();
        final Sight sight = match.getSight();
        final boolean seen;
        if (board.isUnit(id))
        {
            final Transformable position = board.getPosition(id);
            final boolean own = board.getUnit(id).getSide() == side;
            seen = isShown(board, id) && (own || sight.sees(side, position.getX(), position.getY()));
        }
        else if (board.isBuilding(id))
        {
            seen = isShown(board, id) && sight.knows(side, board.getBuilding(id));
        }
        else if (board.isMine(id))
        {
            final Mine mine = board.getMine(id);
            seen = sight.isExplored(side, mine.getCellX() + 1, mine.getCellY() + 1);
        }
        else
        {
            final Transformable position = board.getPosition(id);
            seen = sight.sees(side, position.getX(), position.getY());
        }
        return seen;
    }

    /**
     * Returns the own unit of the player shown nearest a point of the world within a distance, from the middle of its
     * body.
     *
     * @param match The match.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param radius The distance, in meters.
     * @return The unit, {@link Board#NONE} if none.
     */
    static long pickOwn(Match match, double x, double y, double radius)
    {
        return pickUnit(match, x, y, radius, true);
    }

    /**
     * Returns the unit the player sees nearest a point of the world within a distance, from the middle of its body.
     *
     * @param match The match.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param radius The distance, in meters.
     * @param own {@code true} for its own units only.
     * @return The unit, {@link Board#NONE} if none.
     */
    private static long pickUnit(Match match, double x, double y, double radius, boolean own)
    {
        final int side = match.getPlayer();
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        long found = Board.NONE;
        double nearest = radius;
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Transformable position = board.getPosition(id);
            final double distance = Math.hypot(x - position.getX(), y - position.getY() - BODY);
            if (distance <= nearest && (!own || board.getUnit(id).getSide() == side) && isSeen(match, side, id))
            {
                found = id;
                nearest = distance;
            }
        }
        return found;
    }

    /**
     * Returns the building or the mine the player sees at a point of the world.
     *
     * @param match The match.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The building or the mine, {@link Board#NONE} if none.
     */
    private static long pickBuilding(Match match, double x, double y)
    {
        final int side = match.getPlayer();
        final Board board = match.getBoard();
        long found = Board.NONE;
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount() && found == Board.NONE; i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            final boolean on = isOn(x, y, building.getCellX(), building.getCellY(), building.getKind().getSize(), ROOF);
            if (on && isSeen(match, side, buildings.getId(i)))
            {
                found = buildings.getId(i);
            }
        }
        final Query mines = board.getMines();
        for (int i = 0; i < mines.getCount() && found == Board.NONE; i++)
        {
            final Mine mine = board.getMine(mines.getId(i));
            if (isOn(x, y, mine.getCellX(), mine.getCellY(), Mine.SIZE, MOUND) && isSeen(match, side, mines.getId(i)))
            {
                found = mines.getId(i);
            }
        }
        return found;
    }

    /**
     * Tells whether an object of the world is shown, so that it can be selected: a unit not inside a mine, a building
     * whose site started and that was not removed, a mine.
     *
     * @param board The objects.
     * @param id The object, alive.
     * @return {@code true} if shown.
     */
    static boolean isShown(Board board, long id)
    {
        final boolean shown;
        if (board.isUnit(id))
        {
            shown = !board.getUnit(id).getChore().isHidden();
        }
        else if (board.isBuilding(id))
        {
            final int stage = board.getBuilding(id).getStage();
            shown = stage == Building.SITE || stage == Building.COMPLETE;
        }
        else
        {
            shown = true;
        }
        return shown;
    }

    /**
     * Tells whether a point is on what is drawn over a footprint.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param left The column of the bottom-left cell of the footprint.
     * @param bottom The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @param above The height drawn above the footprint, in meters.
     * @return {@code true} if on it.
     */
    private static boolean isOn(double x, double y, int left, int bottom, int size, double above)
    {
        final boolean across = x >= left && x < left + size;
        return across && y >= bottom && y < bottom + size + above;
    }

    /**
     * Private constructor.
     */
    private Picking()
    {
        throw new UnsupportedOperationException();
    }
}
