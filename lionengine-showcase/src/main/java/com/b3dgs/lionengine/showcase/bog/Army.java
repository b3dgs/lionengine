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

import java.util.List;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The soldiers of a computer player (ADR-0272, "Computer player", ADR-0287 decisions 7 and 8): its attacks and its
 * defense, read from what its side sees and knows only.
 *
 * <p>
 * <b>Attack.</b> Its soldiers at rest outside an attack are sent with {@code ATTACK_MOVE} to the building of the other
 * side it knows nearest its home, else to the other start, then from mine to mine, then over the map; they are in
 * the attack until they die, sent on to the next target when they rest. <b>Defense.</b> An enemy it sees hurting one
 * of its buildings or workers ({@link Events#ASSAULT}) calls every soldier within {@value #CALL} m that is not in an
 * attack and not fighting there, with {@code ATTACK_MOVE}, for {@value #ALERT} s after the last blow. Reusable: one
 * array of the units of an order allocated per order given.
 * </p>
 */
final class Army
{
    /** Distance of the soldiers called to a defense, in meters. */
    static final double CALL = 20.0;
    /** Time a defense lasts after the last blow, in seconds. */
    static final double ALERT = 15.0;
    /** Distance to a point under which a soldier goes there or stands there, in meters: a group spreads around it. */
    private static final double REACHED = 4.0;
    /** Points of the sweep of the map on each axis. */
    static final int SWEEP = 6;
    /** Distance between two points of the sweep, in meters. */
    static final double SWEEP_STEP = 10.0;
    /** The first point of the sweep on each axis, in meters. */
    static final double SWEEP_FIRST = 7.0;
    /** No time. */
    private static final double NEVER = -1.0;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The objects. */
    private final Board board;
    /** The minds of the units. */
    private final Minds minds;
    /** The sight of the sides. */
    private final Sight sight;
    /** The orders received. */
    private final Orders orders;
    /** The map. */
    private final Level level;
    /** The side. */
    private final int side;
    /** The soldiers in an attack. */
    private final long[] wave = new long[Census.CAPACITY];
    /** The soldiers of an order. */
    private final long[] chosen = new long[Census.CAPACITY];
    /** Soldiers in an attack. */
    private int waveCount;
    /** Time of the last blow of an enemy it saw on one of its buildings or workers, in seconds. */
    private double assaulted = NEVER;
    /** Horizontal coordinate of the last blow, in meters. */
    private double assaultX;
    /** Vertical coordinate of the last blow, in meters. */
    private double assaultY;
    /** Horizontal coordinate of the point of the attack, in meters. */
    private double targetX;
    /** Vertical coordinate of the point of the attack, in meters. */
    private double targetY;
    /** The mine the attack looks at next when it knows no building of the other side. */
    private int scout;
    /** Orders given. */
    private int given;

    /**
     * Creates the soldiers of a side.
     *
     * @param realm The state of the rules.
     * @param minds The minds of the units.
     * @param orders The orders received.
     * @param side The side.
     */
    Army(Realm realm, Minds minds, Orders orders, int side)
    {
        board = realm.getBoard();
        sight = realm.getSight();
        level = realm.getLevel();
        this.minds = minds;
        this.orders = orders;
        this.side = side;
    }

    /**
     * Hears the events of a step: the blows of an enemy it saw on one of its buildings or workers.
     *
     * @param events The events of the step.
     * @param time The time of the match, in seconds.
     */
    void hear(Events events, double time)
    {
        for (int i = 0; i < events.getCount(); i++)
        {
            if (events.getKind(i) == Events.ASSAULT && events.getSide(i) == side)
            {
                assaulted = time;
                assaultX = events.getX(i);
                assaultY = events.getY(i);
            }
        }
    }

    /**
     * Tells whether a defense is on: an enemy it saw hurt one of its buildings or workers within {@value #ALERT} s.
     *
     * @param time The time of the match, in seconds.
     * @return {@code true} while it defends.
     */
    boolean isAssaulted(double time)
    {
        return assaulted >= 0.0 && time - assaulted <= ALERT;
    }

    /**
     * Forgets the soldiers of the attack that died.
     */
    void prune()
    {
        int kept = 0;
        for (int i = 0; i < waveCount; i++)
        {
            final long id = wave[i];
            if (board.isUnit(id) && !board.getUnit(id).isDead())
            {
                wave[kept] = id;
                kept++;
            }
        }
        waveCount = kept;
    }

    /**
     * Tells whether a soldier is in the attack.
     *
     * @param id The soldier.
     * @return {@code true} if in the attack.
     */
    boolean isInWave(long id)
    {
        boolean found = false;
        for (int i = 0; i < waveCount && !found; i++)
        {
            found = wave[i] == id;
        }
        return found;
    }

    /**
     * Returns the soldiers in the attack, alive at the last {@link #prune()}.
     *
     * @return The count.
     */
    int getWaveCount()
    {
        return waveCount;
    }

    /**
     * Counts its soldiers at rest outside the attack.
     *
     * @return The count.
     */
    int countAvailable()
    {
        int count = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            count += isAvailable(id, board.getUnit(id)) ? 1 : 0;
        }
        return count;
    }

    /**
     * Tells whether a unit is one of its soldiers at rest outside the attack.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @return {@code true} if available.
     */
    private boolean isAvailable(long id, Unit unit)
    {
        return isSoldier(unit) && minds.getMind(id) == Mind.IDLE && !minds.isRequested(id) && !isInWave(id);
    }

    /**
     * Tells whether a unit is one of its soldiers alive.
     *
     * @param unit The unit.
     * @return {@code true} if one of its soldiers.
     */
    private boolean isSoldier(Unit unit)
    {
        return unit.getSide() == side && !unit.isDead() && !unit.getKind().isWorker();
    }

    /**
     * Sends its soldiers at rest outside the attack to the point of the attack: they join it.
     *
     * @param homeX The horizontal coordinate of its home, in meters.
     * @param homeY The vertical coordinate of its home, in meters.
     */
    void launch(double homeX, double homeY)
    {
        aim(homeX, homeY);
        int count = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount() && waveCount < wave.length; i++)
        {
            final long id = units.getId(i);
            if (isAvailable(id, board.getUnit(id)))
            {
                chosen[count] = id;
                count++;
                wave[waveCount] = id;
                waveCount++;
            }
        }
        if (count > 0)
        {
            give(Order.group(OrderType.ATTACK_MOVE, side, chosen, count, targetX, targetY));
        }
    }

    /**
     * Sends the soldiers of the attack at rest on to the point of the attack, the next one when they rest there.
     *
     * @param homeX The horizontal coordinate of its home, in meters.
     * @param homeY The vertical coordinate of its home, in meters.
     */
    void press(double homeX, double homeY)
    {
        if (waveCount > 0)
        {
            pressWave(homeX, homeY);
        }
    }

    /**
     * Sends the soldiers of an attack at rest on.
     *
     * @param homeX The horizontal coordinate of its home, in meters.
     * @param homeY The vertical coordinate of its home, in meters.
     */
    private void pressWave(double homeX, double homeY)
    {
        aim(homeX, homeY);
        int count = 0;
        boolean there = false;
        for (int i = 0; i < waveCount; i++)
        {
            final long id = wave[i];
            if (minds.getMind(id) == Mind.IDLE && !minds.isRequested(id))
            {
                chosen[count] = id;
                count++;
                final Transformable position = board.getPosition(id);
                there = there || Math.hypot(position.getX() - targetX, position.getY() - targetY) < REACHED;
            }
        }
        if (there && !knowsBuilding())
        {
            scout = (scout + 1) % (level.getMines().size() + 1 + SWEEP * SWEEP);
            aim(homeX, homeY);
        }
        if (count > 0)
        {
            give(Order.group(OrderType.ATTACK_MOVE, side, chosen, count, targetX, targetY));
        }
    }

    /**
     * Chooses the point of the attack: the building of the other side it knows nearest its home, else the other start
     * then the mines in turn.
     *
     * @param homeX The horizontal coordinate of its home, in meters.
     * @param homeY The vertical coordinate of its home, in meters.
     */
    private void aim(double homeX, double homeY)
    {
        double nearest = Double.MAX_VALUE;
        boolean found = false;
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            if (isKnownEnemy(building))
            {
                final double half = building.getKind().getSize() * HALF;
                final double x = building.getCellX() + half;
                final double y = building.getCellY() + half;
                final double distance = Math.hypot(x - homeX, y - homeY);
                if (distance < nearest)
                {
                    nearest = distance;
                    targetX = x;
                    targetY = y;
                    found = true;
                }
            }
        }
        if (!found)
        {
            aimElsewhere();
        }
    }

    /**
     * Chooses the other start, or a mine in turn, or a point of the sweep of the map in turn, when it knows no
     * building of the other side: the sweep walks rows of {@value #SWEEP} points {@value #SWEEP_STEP} m apart, from
     * the bottom, each row in the other direction.
     */
    private void aimElsewhere()
    {
        final List<Spot> mines = level.getMines();
        if (scout == 0)
        {
            final int other = Side.COUNT + 1 - side;
            final double half = Kind.GREAT_HUT.getSize() * HALF;
            targetX = level.getStartX(other) + half;
            targetY = level.getStartY(other) + half;
        }
        else if (scout <= mines.size())
        {
            final Spot mine = mines.get(scout - 1);
            targetX = mine.x() + Mine.SIZE * HALF;
            targetY = mine.y() + Mine.SIZE * HALF;
        }
        else
        {
            final int point = scout - mines.size() - 1;
            final int row = point / SWEEP;
            final int column = row % 2 == 0 ? point % SWEEP : SWEEP - 1 - point % SWEEP;
            targetX = SWEEP_FIRST + column * SWEEP_STEP;
            targetY = SWEEP_FIRST + row * SWEEP_STEP;
        }
    }

    /**
     * Tells whether it knows a building of the other side.
     *
     * @return {@code true} if it knows one.
     */
    private boolean knowsBuilding()
    {
        final Query buildings = board.getBuildings();
        boolean known = false;
        for (int i = 0; i < buildings.getCount() && !known; i++)
        {
            known = isKnownEnemy(board.getBuilding(buildings.getId(i)));
        }
        return known;
    }

    /**
     * Tells whether a building is a standing building of the other side that its side knows.
     *
     * @param building The building.
     * @return {@code true} if known.
     */
    private boolean isKnownEnemy(Building building)
    {
        return building.getSide() != side && building.isStanding() && sight.knows(side, building);
    }

    /**
     * Calls its soldiers near the last blow that are not in the attack, not fighting and not on their way there.
     */
    void defend()
    {
        int count = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            if (isSoldier(unit) && isCalled(id, unit))
            {
                chosen[count] = id;
                count++;
            }
        }
        if (count > 0)
        {
            give(Order.group(OrderType.ATTACK_MOVE, side, chosen, count, assaultX, assaultY));
        }
    }

    /**
     * Tells whether a soldier is called to the defense: within {@value #CALL} m of the last blow, outside the attack,
     * not fighting and not on its way there.
     *
     * @param id The soldier.
     * @param unit Its trait.
     * @return {@code true} if called.
     */
    private boolean isCalled(long id, Unit unit)
    {
        final Transformable position = board.getPosition(id);
        final Fight fight = unit.getFight();
        final boolean near = Math.hypot(position.getX() - assaultX, position.getY() - assaultY) <= CALL;
        final boolean going = fight.isAdvancing()
                              && Math.hypot(fight.getPointX() - assaultX, fight.getPointY() - assaultY) < REACHED;
        final boolean free = minds.getMind(id) != Mind.ATTACK && !minds.isRequested(id);
        return near && !going && free && !isInWave(id);
    }

    /**
     * Gives an order: it joins the queue of the match, applied at the next step.
     *
     * @param order The order.
     */
    private void give(Order order)
    {
        given++;
        orders.add(order);
    }

    /**
     * Returns the orders given.
     *
     * @return The count.
     */
    int getGiven()
    {
        return given;
    }

    /**
     * Returns the horizontal coordinate of the last blow of a defense.
     *
     * @return The coordinate, in meters.
     */
    double getAssaultX()
    {
        return assaultX;
    }

    /**
     * Returns the vertical coordinate of the last blow of a defense.
     *
     * @return The coordinate, in meters.
     */
    double getAssaultY()
    {
        return assaultY;
    }

    /**
     * Returns the horizontal coordinate of the point of the attack.
     *
     * @return The coordinate, in meters.
     */
    double getTargetX()
    {
        return targetX;
    }

    /**
     * Returns the vertical coordinate of the point of the attack.
     *
     * @return The coordinate, in meters.
     */
    double getTargetY()
    {
        return targetY;
    }
}
