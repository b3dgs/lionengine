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

import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The deaths of the units and the falls of the buildings (ADR-0272, "Combat" and "End of a match"; ADR-0286).
 *
 * <p>
 * A unit at {@code 0} health dies: it leaves the world at the end of the step and a body takes its place
 * ({@link Body}), the event of its death at its feet; a worker inside a mine leaves it. A building or a site at
 * {@code 0} health falls: it is removed as a site destroyed is ({@link Sites#destroy(long)}, its cells free again,
 * its training queue lost, nothing given back), and a rubble of its footprint is laid in the {@code ground} layer, the
 * tiles from {@value #SMALL_RUBBLE} for a footprint of 2 by 2 cells and from {@value #LARGE_RUBBLE} for 3 by 3, by
 * rows from the top. The statistics of the sides are counted.
 * </p>
 */
final class Graves
{
    /** First tile of the rubble of a footprint of 2 by 2 cells, after the two stumps. */
    static final int SMALL_RUBBLE = Woods.STUMP + Woods.STUMPS;
    /** Cells of the rubble of a footprint of 2 by 2. */
    static final int SMALL = 2;
    /** First tile of the rubble of a footprint of 3 by 3 cells. */
    static final int LARGE_RUBBLE = SMALL_RUBBLE + SMALL * SMALL;
    /** The middle of a footprint. */
    private static final double HALF = 0.5;

    /** The objects. */
    private final Board board;
    /** The sides, side 1 first. */
    private final Side[] sides;
    /** The events of the step. */
    private final Events events;
    /** The sites. */
    private final Sites sites;
    /** The ground layer of the map. */
    private final TileMap ground;

    /**
     * Returns the graves of a match.
     *
     * @param board The objects.
     * @param sides The sides, side 1 first.
     * @param events The events of the step.
     * @param sites The sites.
     * @param ground The ground layer of the map, where the rubble is laid.
     * @return The graves.
     */
    static Graves create(Board board, Side[] sides, Events events, Sites sites, TileMap ground)
    {
        return new Graves(board, sides, events, sites, ground);
    }

    /**
     * Creates the graves of a match.
     *
     * @param board The objects.
     * @param sides The sides, side 1 first.
     * @param events The events of the step.
     * @param sites The sites.
     * @param ground The ground layer of the map, where the rubble is laid.
     */
    Graves(Board board, Side[] sides, Events events, Sites sites, TileMap ground)
    {
        this.board = board;
        this.sides = sides;
        this.events = events;
        this.sites = sites;
        this.ground = ground;
    }

    /**
     * Kills a unit: its body takes its place at the end of the step.
     *
     * @param id The unit, not dead yet.
     * @param killer The side that slew it, {@code 0} for none (a side defeated).
     */
    void kill(long id, int killer)
    {
        final Unit unit = board.getUnit(id);
        if (unit.getHealth() > 0)
        {
            unit.hurt(unit.getHealth());
        }
        final Chore chore = unit.getChore();
        if (chore.isHidden() && board.isMine(chore.getTarget()))
        {
            board.getMine(chore.getTarget()).enter(false);
        }
        final Transformable position = board.getPosition(id);
        board.addBody(unit, position.getX(), position.getY());
        board.remove(id);
        sides[unit.getSide() - 1].tally(Side.LOST);
        if (killer > 0)
        {
            sides[killer - 1].tally(Side.SLAIN);
        }
        final int kind = unit.getKind().getFaction() == Faction.GOBLINS ? Events.GOBLIN_DEATH : Events.SKELETON_DEATH;
        events.add(kind, unit.getSide(), position.getX(), position.getY());
    }

    /**
     * Brings a building or a site down: removed, its cells free again, its rubble laid.
     *
     * @param id The building, standing.
     */
    void fall(long id)
    {
        final Building building = board.getBuilding(id);
        final int across = building.getKind().getSize();
        final int left = building.getCellX();
        final int bottom = building.getCellY();
        sides[building.getSide() - 1].tally(Side.RAZED);
        sites.destroy(id);
        final int first = across == SMALL ? SMALL_RUBBLE : LARGE_RUBBLE;
        for (int row = 0; row < across; row++)
        {
            for (int column = 0; column < across; column++)
            {
                ground.set(left + column, bottom + row, first + (across - 1 - row) * across + column);
            }
        }
        final double half = across * HALF;
        events.add(Events.FALLEN, building.getSide(), left + half, bottom + half);
    }
}
