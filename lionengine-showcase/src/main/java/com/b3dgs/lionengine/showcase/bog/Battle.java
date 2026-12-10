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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;

/**
 * The battle of a demo (ADR-0314): two large armies facing each other in the middle of a random map, sent against each
 * other at once.
 *
 * <p>
 * Each side keeps its town hall and its workers, and gets a barracks and {@value #FARMS} farms complete, each placed
 * the nearest to its town hall with {@value #GAP} free cells between them and a free cell around it. Each army is worth
 * the same value in gold and wood, drawn from {@value #VALUE} to {@value #VALUE} plus {@value #VALUE_STEP} times
 * {@value #VALUES} minus one, {@value #CLOSE_SHARE} % of it in close combat units, the rest in distant ones: from
 * {@value #LEAST} to {@value #MOST} units a side. An army stands in rows of {@value #ROW} units {@value #SPACE} m
 * apart, close combat in front, its front {@value #FRONT} m from the middle of the map toward its town hall, each unit
 * on the free cell nearest its place, one unit a cell, shaken up to {@value #SHAKE} m; then each army is sent by an
 * attack-move to the front of the other. Everything is drawn from the seed of the match, so a seed always gives the
 * same battle.
 * </p>
 *
 * <p>
 * Every {@value #PRESS} s, the soldiers of each side at rest are sent by an attack-move to the middle of the soldiers
 * of the other side, so that the battle goes on until one army is wiped out; the computer players of the demo keep
 * their economy, their defense and their attacks. The battle is over {@value #AFTER} s after the last soldier of a
 * side fell, or after {@value #LONGEST} s: the demo then starts the next one. No allocation by step but the orders.
 * </p>
 */
final class Battle
{
    /** Least units of an army. */
    static final int LEAST = 30;
    /** Most units of an army. */
    static final int MOST = 40;
    /** Least value of an army, in gold and wood. */
    static final int VALUE = 3100;
    /** Values an army is drawn among. */
    static final int VALUES = 19;
    /** Step between two values of an army, in gold and wood. */
    static final int VALUE_STEP = 10;
    /** Share of the value of an army in close combat units, in percent. */
    static final int CLOSE_SHARE = 60;
    /** Distance of the front of each army from the middle of the map, in meters. */
    static final double FRONT = 7.0;
    /** Units in a row of an army. */
    static final int ROW = 10;
    /** Space between two units of an army, in meters. */
    static final double SPACE = 1.0;
    /** Largest shake of a position, in meters. */
    static final double SHAKE = 0.2;
    /** Farms of a side. */
    static final int FARMS = 2;
    /** Free cells between the town hall and a building placed. */
    static final int GAP = 2;
    /** Longest battle, in seconds. */
    static final double LONGEST = 180.0;
    /** Time from the fall of the last soldier of a side to the end of the battle, in seconds. */
    static final double AFTER = 4.0;
    /** Time between two attack-moves of the soldiers at rest, in seconds. */
    static final double PRESS = 3.0;
    /** Most soldiers of a side sent by an attack-move. */
    private static final int CAPACITY = 256;
    /** Values kept for each side in the fronts: its front, then its direction. */
    private static final int STRIDE = 4;
    /** Rank of the horizontal coordinate of the direction of a side in the fronts. */
    private static final int DIRECTION_X = 2;
    /** Rank of the vertical coordinate of the direction of a side in the fronts. */
    private static final int DIRECTION_Y = 3;
    /** Rings of cells searched around a place. */
    private static final int RINGS = 12;
    /** Distance of the buildings searched around a town hall, in cells. */
    private static final int REACH = 10;
    /** Size of the map, in cells. */
    private static final int SIZE = Level.SIZE;
    /** The middle of the map, in meters. */
    private static final double MIDDLE = SIZE / 2.0;
    /** The middle of a cell. */
    private static final double HALF = 0.5;
    /** Percent. */
    private static final double PERCENT = 100.0;
    /** No soldier fell yet. */
    private static final double STANDING = -1.0;

    /** The random source of the battle, seeded by the match. */
    private final RandomSource random = new RandomSource(0L);
    /** The cells holding a unit placed. */
    private final boolean[] taken = new boolean[SIZE * SIZE];
    /** The front of the army of each side, {@code x, y} by side, then the direction toward its town hall. */
    private final double[] fronts = new double[Side.COUNT * STRIDE];
    /** Units of the army of each side, as placed. */
    private final int[] armies = new int[Side.COUNT];
    /** The soldiers of an attack-move. */
    private final long[] chosen = new long[CAPACITY];
    /** Time of the battle, in seconds. */
    private double time;
    /** Time left before the next attack-move of the soldiers at rest, in seconds. */
    private double wait;
    /** Time since the last soldier of a side fell, {@link #STANDING} while both stand. */
    private double fallen = STANDING;

    /**
     * Creates a battle, not set up.
     */
    Battle()
    {
        super();
    }

    /**
     * Returns the army of a faction worth a value: close combat units first.
     *
     * @param faction The faction.
     * @param value The value, in gold and wood.
     * @return The kinds of its units.
     */
    static Kind[] army(Faction faction, int value)
    {
        final Kind melee = faction.getMelee();
        final Kind distant = faction.getDistant();
        final double close = value * CLOSE_SHARE / PERCENT;
        final int closeCount = (int) Math.round(close / (melee.getGold() + melee.getWood()));
        final int farCount = (int) Math.round((value - close) / (distant.getGold() + distant.getWood()));
        final Kind[] army = new Kind[closeCount + farCount];
        for (int i = 0; i < army.length; i++)
        {
            army[i] = i < closeCount ? melee : distant;
        }
        return army;
    }

    /**
     * Sets the battle up in a match just created: the buildings, the armies and their attack-moves, given to be applied
     * at the next step.
     *
     * @param match The match, its town halls and workers placed.
     * @param seed The seed of the match.
     */
    void setup(Match match, long seed)
    {
        random.reseed(seed);
        time = 0.0;
        wait = PRESS;
        fallen = STANDING;
        Arrays.fill(taken, false);
        final int value = VALUE + VALUE_STEP * random.nextInt(VALUES);
        for (int side = 1; side <= Side.COUNT; side++)
        {
            final Faction faction = match.getSide(side).getFaction();
            build(match, faction.getBarracks(), side);
            for (int farm = 0; farm < FARMS; farm++)
            {
                build(match, faction.getFarm(), side);
            }
            aim(match.getLevel(), side);
        }
        final long[] first = place(match, army(match.getSide(1).getFaction(), value), 1);
        final long[] second = place(match, army(match.getSide(2).getFaction(), value), 2);
        armies[0] = first.length;
        armies[1] = second.length;
        match.getBoard().flush();
        match.give(new Order(OrderType.ATTACK_MOVE, 1, first, getFrontX(2), getFrontY(2)));
        match.give(new Order(OrderType.ATTACK_MOVE, 2, second, getFrontX(1), getFrontY(1)));
    }

    /**
     * Places a building of a side complete: the footprint nearest its town hall that can be built, {@value #GAP} free
     * cells away from the town hall and with a free cell all around; none if none.
     *
     * @param match The match.
     * @param kind The building.
     * @param side The side.
     */
    private static void build(Match match, Kind kind, int side)
    {
        final Level level = match.getLevel();
        final int hall = match.getSide(side).getFaction().getHall().getSize();
        final int startX = level.getStartX(side);
        final int startY = level.getStartY(side);
        final double middle = (hall - kind.getSize()) / 2.0;
        int bestX = 0;
        int bestY = 0;
        double best = Double.MAX_VALUE;
        for (int y = startY - REACH; y <= startY + REACH; y++)
        {
            for (int x = startX - REACH; x <= startX + REACH; x++)
            {
                final double distance = Math.hypot(x - startX - middle, y - startY - middle);
                final boolean apart = isApart(x, y, kind.getSize(), startX, startY, hall);
                if (distance < best && apart && canBuild(match, kind, side, x, y))
                {
                    best = distance;
                    bestX = x;
                    bestY = y;
                }
            }
        }
        if (best < Double.MAX_VALUE)
        {
            match.getBoard().addBuilding(kind, side, bestX, bestY);
            match.getGround().occupy(bestX, bestY, kind.getSize(), true);
        }
    }

    /**
     * Tells whether a footprint stands {@value #GAP} cells or more away from the town hall.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint, in cells.
     * @param hallX The column of the bottom-left cell of the town hall.
     * @param hallY The row of the bottom-left cell of the town hall.
     * @param hall The side of the town hall, in cells.
     * @return {@code true} if apart.
     */
    private static boolean isApart(int x, int y, int size, int hallX, int hallY, int hall)
    {
        final boolean apartX = x >= hallX + hall + GAP || x + size + GAP <= hallX;
        final boolean apartY = y >= hallY + hall + GAP || y + size + GAP <= hallY;
        return apartX || apartY;
    }

    /**
     * Tells whether a building can be built on a footprint with a free cell all around it.
     *
     * @param match The match.
     * @param kind The building.
     * @param side The side.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return {@code true} if it can.
     */
    private static boolean canBuild(Match match, Kind kind, int side, int x, int y)
    {
        final int size = kind.getSize();
        boolean free = true;
        for (int row = y - 1; row <= y + size && free; row++)
        {
            for (int column = x - 1; column <= x + size && free; column++)
            {
                free = match.getGround().isPassable(column, row);
            }
        }
        return free && match.canBuild(kind, side, x, y);
    }

    /**
     * Sets the front of the army of a side and its direction: from the middle of the map toward its town hall.
     *
     * @param level The map.
     * @param side The side.
     */
    private void aim(Level level, int side)
    {
        final double half = Kind.GREAT_HUT.getSize() / 2.0;
        final double toX = level.getStartX(side) + half - MIDDLE;
        final double toY = level.getStartY(side) + half - MIDDLE;
        final double length = Math.hypot(toX, toY);
        final int at = (side - 1) * STRIDE;
        if (length > 0.0)
        {
            fronts[at + DIRECTION_X] = toX / length;
            fronts[at + DIRECTION_Y] = toY / length;
        }
        else
        {
            fronts[at + DIRECTION_X] = side == 1 ? -1.0 : 1.0;
            fronts[at + DIRECTION_Y] = 0.0;
        }
        fronts[at] = MIDDLE + fronts[at + DIRECTION_X] * FRONT;
        fronts[at + 1] = MIDDLE + fronts[at + DIRECTION_Y] * FRONT;
    }

    /**
     * Places the army of a side in its rows, each unit on the free cell nearest its place.
     *
     * @param match The match.
     * @param army The kinds of its units, close combat first.
     * @param side The side.
     * @return The ids of the units placed.
     */
    private long[] place(Match match, Kind[] army, int side)
    {
        final int at = (side - 1) * STRIDE;
        final double dirX = fronts[at + DIRECTION_X];
        final double dirY = fronts[at + DIRECTION_Y];
        final long[] ids = new long[army.length];
        int count = 0;
        for (int i = 0; i < army.length; i++)
        {
            final int row = i / ROW;
            final double depth = row * SPACE;
            final double across = (i % ROW - (ROW - 1) / 2.0) * SPACE;
            final double x = fronts[at] + dirX * depth - dirY * across;
            final double y = fronts[at + 1] + dirY * depth + dirX * across;
            final int cell = nearest(match.getGround(), x, y);
            if (cell >= 0)
            {
                taken[cell] = true;
                final double unitX = cell % SIZE + HALF + shake();
                final int line = cell / SIZE;
                final double unitY = line + HALF + shake();
                ids[count] = match.addUnit(army[i], side, unitX, unitY);
                count++;
            }
        }
        return Arrays.copyOf(ids, count);
    }

    /**
     * Returns a shake of a position.
     *
     * @return The shake, from {@code -SHAKE} to {@code SHAKE}, in meters.
     */
    private double shake()
    {
        return (random.nextDouble() * 2.0 - 1.0) * SHAKE;
    }

    /**
     * Finds the free cell not taken nearest a point, in the rings of cells around it, the first one found on a tie.
     *
     * @param ground The passability.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The cell, {@code -1} if none within {@value #RINGS} rings.
     */
    private int nearest(Ground ground, double x, double y)
    {
        int found = -1;
        for (int ring = 0; ring <= RINGS && found < 0; ring++)
        {
            found = nearest(ground, x, y, ring);
        }
        return found;
    }

    /**
     * Finds the free cell not taken nearest a point on a ring of cells around the cell of the point, the first one
     * found on a tie.
     *
     * @param ground The passability.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @param ring The ring.
     * @return The cell, {@code -1} if none.
     */
    private int nearest(Ground ground, double x, double y, int ring)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        int found = -1;
        double best = Double.MAX_VALUE;
        for (int cell = 0; cell < (ring * 2 + 1) * (ring * 2 + 1); cell++)
        {
            final int cellX = column - ring + cell % (ring * 2 + 1);
            final int cellY = row - ring + cell / (ring * 2 + 1);
            final double distance = Math.hypot(cellX + HALF - x, cellY + HALF - y);
            if (distance < best && isOnRing(cellX - column, cellY - row, ring) && isFree(ground, cellX, cellY))
            {
                best = distance;
                found = cellY * SIZE + cellX;
            }
        }
        return found;
    }

    /**
     * Tells whether an offset lies on a ring of cells.
     *
     * @param dx The horizontal offset, in cells.
     * @param dy The vertical offset, in cells.
     * @param ring The ring.
     * @return {@code true} if on it.
     */
    private static boolean isOnRing(int dx, int dy, int ring)
    {
        return Math.max(Math.abs(dx), Math.abs(dy)) == ring;
    }

    /**
     * Tells whether a cell is passable and holds no unit placed.
     *
     * @param ground The passability.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if free.
     */
    private boolean isFree(Ground ground, int x, int y)
    {
        return ground.isPassable(x, y) && !taken[y * SIZE + x];
    }

    /**
     * Runs a step of the battle: tells whether it is over.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} once over: {@value #AFTER} s after the last soldier of a side fell, or after
     *         {@value #LONGEST} s.
     */
    boolean update(Match match, double stepSeconds)
    {
        time += stepSeconds;
        wait -= stepSeconds;
        if (wait <= 0.0)
        {
            wait += PRESS;
            press(match, 1);
            press(match, 2);
        }
        if (fallen >= 0.0)
        {
            fallen += stepSeconds;
        }
        else if (countSoldiers(match.getBoard(), 1) == 0 || countSoldiers(match.getBoard(), 2) == 0)
        {
            fallen = 0.0;
        }
        return time >= LONGEST || fallen >= AFTER;
    }

    /**
     * Sends the soldiers of a side at rest by an attack-move to the middle of the soldiers of the other side, if any.
     *
     * @param match The match.
     * @param side The side.
     */
    private void press(Match match, int side)
    {
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        int count = 0;
        double x = 0.0;
        double y = 0.0;
        int enemies = 0;
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            if (isSoldier(unit, side) && count < CAPACITY && match.getMind(id) == Mind.IDLE)
            {
                chosen[count] = id;
                count++;
            }
            else if (isSoldier(unit, Side.COUNT + 1 - side))
            {
                x += board.getPosition(id).getX();
                y += board.getPosition(id).getY();
                enemies++;
            }
        }
        if (count > 0 && enemies > 0)
        {
            match.give(Order.group(OrderType.ATTACK_MOVE, side, chosen, count, x / enemies, y / enemies));
        }
    }

    /**
     * Tells whether a unit is a soldier of a side alive.
     *
     * @param unit The unit.
     * @param side The side.
     * @return {@code true} for a soldier of the side alive.
     */
    private static boolean isSoldier(Unit unit, int side)
    {
        return unit.getSide() == side && !unit.isDead() && !unit.getKind().isWorker();
    }

    /**
     * Counts the soldiers of a side alive.
     *
     * @param board The objects.
     * @param side The side.
     * @return The count.
     */
    static int countSoldiers(Board board, int side)
    {
        int count = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            if (isSoldier(board.getUnit(units.getId(i)), side))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the units of the army of a side, as placed.
     *
     * @param side The side.
     * @return The count.
     */
    int getArmy(int side)
    {
        return armies[side - 1];
    }

    /**
     * Returns the horizontal coordinate of the front of the army of a side.
     *
     * @param side The side.
     * @return The coordinate, in meters.
     */
    double getFrontX(int side)
    {
        return fronts[(side - 1) * STRIDE];
    }

    /**
     * Returns the vertical coordinate of the front of the army of a side.
     *
     * @param side The side.
     * @return The coordinate, in meters.
     */
    double getFrontY(int side)
    {
        return fronts[(side - 1) * STRIDE + 1];
    }

    /**
     * Returns the time of the battle.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }
}
