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

/**
 * What the tests of the application read of the rules of a match, and what they put in it, that no screen of the game
 * needs (ADR-0456): the mind and the target of a unit, what a side knows, the computer players, a unit or a building
 * added, a unit killed.
 */
public final class MatchProbe
{
    /** Name of the mind of a unit that attacks. */
    public static final String ATTACK = Mind.ATTACK.name();
    /** Name of the mind of a worker that builds. */
    public static final String BUILD = Mind.BUILD.name();
    /** Name of the mind of a worker that gathers. */
    public static final String GATHER = Mind.GATHER.name();
    /** Name of the mind of a unit at rest. */
    public static final String IDLE = Mind.IDLE.name();
    /** Name of the mind of a unit on its way. */
    public static final String MOVE = Mind.MOVE.name();

    /**
     * Returns what a unit is doing.
     *
     * @param match The match.
     * @param unit The unit, alive.
     * @return The name of its mind, such as {@link #IDLE}.
     */
    public static String mindOf(Match match, long unit)
    {
        return match.getMind(unit).name();
    }

    /**
     * Returns the target of a unit.
     *
     * @param match The match.
     * @param unit The unit.
     * @return The target, {@link Board#NONE} if none.
     */
    public static long targetOf(Match match, long unit)
    {
        return match.getBoard().getUnit(unit).getFight().getTarget();
    }

    /**
     * Tells whether a unit fights on its way to a point.
     *
     * @param match The match.
     * @param unit The unit.
     * @return {@code true} during an attack-move.
     */
    public static boolean isAdvancing(Match match, long unit)
    {
        return match.getBoard().getUnit(unit).getFight().isAdvancing();
    }

    /**
     * Returns the tree a worker works at.
     *
     * @param match The match.
     * @param unit The worker.
     * @return The cell of the tree, {@code y * width + x}.
     */
    public static int treeOf(Match match, long unit)
    {
        return match.getBoard().getUnit(unit).getChore().getCell();
    }

    /**
     * Returns the horizontal coordinate of the destination of a unit.
     *
     * @param match The match.
     * @param unit The unit.
     * @return The coordinate, in meters.
     */
    public static double destinationX(Match match, long unit)
    {
        return match.getBoard().getUnit(unit).getDestinationX();
    }

    /**
     * Returns the vertical coordinate of the destination of a unit.
     *
     * @param match The match.
     * @param unit The unit.
     * @return The coordinate, in meters.
     */
    public static double destinationY(Match match, long unit)
    {
        return match.getBoard().getUnit(unit).getDestinationY();
    }

    /**
     * Tells whether a side sees a cell now, by the fog of the match.
     *
     * @param match The match.
     * @param side The side, {@code 1} or {@code 2}.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it sees it.
     */
    public static boolean sees(Match match, int side, int x, int y)
    {
        return match.getSight().sees(side, x, y);
    }

    /**
     * Returns the sight of a kind of unit.
     *
     * @param kind The kind.
     * @return The sight, in cells.
     */
    public static int sightOf(Kind kind)
    {
        return kind.getSight();
    }

    /**
     * Returns the number of trees at the start of a match.
     *
     * @param match The match.
     * @return The count.
     */
    public static int countTreesAtStart(Match match)
    {
        return match.getRealm().getWoods().getCount();
    }

    /**
     * Tells whether a side is played by the computer.
     *
     * @param match The match.
     * @param side The side, {@code 1} or {@code 2}.
     * @return {@code true} if it has a computer player.
     */
    public static boolean hasComputer(Match match, int side)
    {
        return match.getRivals().get(side) != null;
    }

    /**
     * Returns the decisions the computer player of a side took.
     *
     * @param match The match.
     * @param side The side, {@code 1} or {@code 2}.
     * @return The count.
     */
    public static int decisionsOf(Match match, int side)
    {
        return match.getRivals().get(side).getDecisions();
    }

    /**
     * Returns the orders the computer player of a side gave, its soldiers' included.
     *
     * @param match The match.
     * @param side The side, {@code 1} or {@code 2}.
     * @return The count.
     */
    public static int ordersOf(Match match, int side)
    {
        return match.getRivals().get(side).getGiven();
    }

    /**
     * Counts the soldiers of a side alive.
     *
     * @param match The match.
     * @param side The side, {@code 1} or {@code 2}.
     * @return The count.
     */
    public static int countSoldiers(Match match, int side)
    {
        return DemoBattle.countSoldiers(match.getBoard(), side);
    }

    /**
     * Returns the units of the army of a side, as placed.
     *
     * @param battle The battle of the demo.
     * @param side The side, {@code 1} or {@code 2}.
     * @return The count.
     */
    public static int armyOf(DemoBattle battle, int side)
    {
        return battle.getArmy(side);
    }

    /**
     * Adds a unit, at rest; it joins the match at the next step.
     *
     * @param match The match.
     * @param kind Its kind.
     * @param side Its side.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @return Its id.
     */
    public static long addUnit(Match match, Kind kind, int side, double x, double y)
    {
        return match.addUnit(kind, side, x, y);
    }

    /**
     * Adds a complete building, its footprint taken; it joins the match at the next step.
     *
     * @param match The match.
     * @param kind Its kind.
     * @param side Its side.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @return Its id.
     */
    public static long addBuilding(Match match, Kind kind, int side, int x, int y)
    {
        final long id = match.getBoard().addBuilding(kind, side, x, y);
        match.getGround().occupy(x, y, kind.getSize());
        return id;
    }

    /**
     * Joins to a match, outside a step, the objects added, and takes out those removed.
     *
     * @param match The match.
     */
    public static void flush(Match match)
    {
        match.getBoard().flush();
    }

    /**
     * Kills a unit: its body takes its place at the end of the step.
     *
     * @param match The match.
     * @param unit The unit, alive.
     * @param killer The side that slew it.
     */
    public static void kill(Match match, long unit, int killer)
    {
        match.getRealm().getGraves().kill(unit, killer);
    }

    /**
     * Makes a unit forget its fight: no target, no attack, no attacker.
     *
     * @param match The match.
     * @param unit The unit.
     */
    public static void calm(Match match, long unit)
    {
        match.getBoard().getUnit(unit).getFight().reset();
    }

    /**
     * Adds gold to a side.
     *
     * @param match The match.
     * @param side The side, {@code 1} or {@code 2}.
     * @param amount The gold, positive.
     */
    public static void addGold(Match match, int side, int amount)
    {
        match.getSide(side).addGold(amount);
    }

    /**
     * Private constructor: static methods only.
     */
    private MatchProbe()
    {
        super();
    }
}
