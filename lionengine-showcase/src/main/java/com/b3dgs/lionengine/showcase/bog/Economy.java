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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The economy of a step (slot {@value #SLOT}, ADR-0272, "Economy"): the food of each side, the buildings planned that
 * wait for their footprint, and the trainings.
 *
 * <p>
 * <b>Food.</b> Used: the units alive and the head of each queue whose training started; provided: the complete town
 * halls and farms ({@link Side}). <b>Footprint.</b> Once a worker ordered to a building planned stands beside it, the
 * own units standing on its footprint are sent to the nearest free cells around it (a builder walks beside it again),
 * and the site starts as soon as no unit stands on it; an enemy unit there makes it wait, and after {@value #WAIT} s of
 * waiting the order is cancelled, its price given back, with the message of the side. A building planned that no worker
 * is ordered to any more is cancelled the same way, without a message. <b>Training.</b> The head of a queue starts when
 * the food used plus one does not exceed the food provided (the lack told once to the side while it waits), progresses
 * for the time of its unit, then comes out on the free cell beside the footprint nearest the rally point (the cell
 * below the middle of the building by default) and walks to the rally point when one is set.
 * </p>
 */
final class Economy implements GameSystem
{
    /** Slot of the system: after the movement and the collision, before the sight. */
    static final int SLOT = 4600;
    /** Time a building planned waits for its footprint, in seconds. */
    static final double WAIT = 10.0;
    /** The part of the price given back to a building planned that is cancelled, in percent. */
    static final int WHOLE = 100;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The state of the match. */
    private final Realm realm;
    /** The objects. */
    private final Board board;
    /** The minds. */
    private final Minds minds;
    /** The work of the workers. */
    private final Labor labor;
    /** The path requests. */
    private final Paths paths;
    /** The food used by each side, counted at the step. */
    private final int[] used = new int[Side.COUNT];
    /** The food provided to each side, counted at the step. */
    private final int[] provided = new int[Side.COUNT];

    /**
     * Creates the economy.
     *
     * @param realm The state of the match.
     * @param minds The minds.
     * @param labor The work of the workers.
     * @param paths The path requests.
     */
    Economy(Realm realm, Minds minds, Labor labor, Paths paths)
    {
        this.realm = realm;
        this.minds = minds;
        this.labor = labor;
        this.paths = paths;
        board = realm.getBoard();
    }

    /**
     * Counts the food of each side.
     */
    void countFood()
    {
        for (int side = 0; side < Side.COUNT; side++)
        {
            used[side] = 0;
            provided[side] = 0;
        }
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            used[unit.getSide() - 1] += unit.isDead() ? 0 : 1;
        }
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            if (building.isComplete())
            {
                provided[building.getSide() - 1] += building.getKind().getFood();
                used[building.getSide() - 1] += building.isTraining() ? 1 : 0;
            }
        }
        for (int side = 1; side <= Side.COUNT; side++)
        {
            realm.getSide(side).setFood(used[side - 1], provided[side - 1]);
        }
    }

    @Override
    public void update(double stepSeconds)
    {
        countFood();
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final long id = buildings.getId(i);
            final Building building = board.getBuilding(id);
            if (building.getStage() == Building.PLANNED)
            {
                planned(id, building, stepSeconds);
            }
            else if (building.isComplete() && building.getQueueSize() > 0)
            {
                train(building, stepSeconds);
            }
        }
    }

    /**
     * Runs a step of a building planned: its footprint cleared, the site started, or the order cancelled.
     *
     * @param id The building.
     * @param building Its trait.
     * @param stepSeconds The step, in seconds.
     */
    private void planned(long id, Building building, double stepSeconds)
    {
        int builders = 0;
        int beside = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long unit = units.getId(i);
            final Chore chore = board.getUnit(unit).getChore();
            if (chore.getTarget() == id && minds.getMind(unit) == Mind.BUILD)
            {
                builders++;
                beside += chore.getPhase() == Chore.WORK ? 1 : 0;
            }
        }
        if (builders == 0)
        {
            realm.getSites().cancel(id, WHOLE);
        }
        else if (beside > 0)
        {
            if (!clear(id, building))
            {
                realm.getSites().start(id);
            }
            else if (building.waitFor(stepSeconds) >= WAIT)
            {
                final double half = building.getKind().getSize() * HALF;
                final double x = building.getCellX() + half;
                realm.getEvents().add(Events.IN_THE_WAY, building.getSide(), x, building.getCellY() + half);
                realm.getSites().cancel(id, WHOLE);
            }
        }
    }

    /**
     * Sends the own units standing on a footprint off it.
     *
     * @param id The building planned.
     * @param building Its trait.
     * @return {@code true} if a unit stands on it.
     */
    private boolean clear(long id, Building building)
    {
        boolean standing = false;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long other = units.getId(i);
            if (isOn(board.getPosition(other), building))
            {
                standing = true;
                final Unit unit = board.getUnit(other);
                if (unit.getSide() == building.getSide())
                {
                    sendOff(id, other, unit, building);
                }
            }
        }
        return standing;
    }

    /**
     * Sends an own unit off a footprint: a builder of the site beside it again, another unit to the nearest free cell
     * around it, once.
     *
     * @param id The building planned.
     * @param other The unit.
     * @param unit Its trait.
     * @param building The building.
     */
    private void sendOff(long id, long other, Unit unit, Building building)
    {
        final Chore chore = unit.getChore();
        final Mind mind = minds.getMind(other);
        final boolean builder = mind == Mind.BUILD && chore.getTarget() == id;
        final boolean leaving = mind == Mind.MOVE && !isOn(unit.getDestinationX(), unit.getDestinationY(), building);
        if (builder && chore.getPhase() == Chore.WORK)
        {
            minds.request(other, labor.sendToSite(other, id, building.getArea()));
        }
        else if (!builder && !leaving)
        {
            final int cell = nearest(building, board.getPosition(other).getX(), board.getPosition(other).getY());
            if (cell >= 0)
            {
                final int row = cell / Level.SIZE;
                chore.stand();
                paths.request(other, unit.moveTo(cell % Level.SIZE + HALF, row + HALF, true));
                minds.request(other, Mind.MOVE);
            }
        }
    }

    /**
     * Tells whether a unit stands on a footprint: its body over one of its cells.
     *
     * @param position The position of the unit.
     * @param building The building.
     * @return {@code true} if on it.
     */
    private static boolean isOn(Transformable position, Building building)
    {
        return isOn(position.getX(), position.getY(), building);
    }

    /**
     * Tells whether a point is on a footprint grown by the radius of a unit.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param building The building.
     * @return {@code true} if on it.
     */
    private static boolean isOn(double x, double y, Building building)
    {
        final int size = building.getKind().getSize();
        final boolean across = x > building.getCellX() - Board.RADIUS && x < building.getCellX() + size + Board.RADIUS;
        return across && y > building.getCellY() - Board.RADIUS && y < building.getCellY() + size + Board.RADIUS;
    }

    /**
     * Returns the free cell beside a footprint nearest a point, the first in the order of the ring on a tie.
     *
     * @param building The building.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The cell, {@code y * width + x}, {@code -1} if none is free.
     */
    private int nearest(Building building, double x, double y)
    {
        final Ground ground = realm.getGround();
        final int size = building.getKind().getSize();
        int best = -1;
        double distance = Double.POSITIVE_INFINITY;
        for (int row = -1; row <= size; row++)
        {
            for (int column = -1; column <= size; column++)
            {
                final int cx = building.getCellX() + column;
                final int cy = building.getCellY() + row;
                final boolean ring = row < 0 || column < 0 || row == size || column == size;
                final double away = Math.hypot(cx + HALF - x, cy + HALF - y);
                if (ring && ground.isPassable(cx, cy) && away < distance)
                {
                    best = cy * Level.SIZE + cx;
                    distance = away;
                }
            }
        }
        return best;
    }

    /**
     * Runs a step of the queue of a building: the head starts when the food allows it, trains, then comes out.
     *
     * @param building The building, complete, its queue not empty.
     * @param stepSeconds The step, in seconds.
     */
    private void train(Building building, double stepSeconds)
    {
        final Side side = realm.getSide(building.getSide());
        final double half = building.getKind().getSize() * HALF;
        final double middleX = building.getCellX() + half;
        final double middleY = building.getCellY() + half;
        if (!building.isTraining())
        {
            if (side.getFoodUsed() + 1 <= side.getFoodProvided())
            {
                building.startTraining();
                side.useFood();
            }
            else if (building.tell())
            {
                realm.getEvents().add(Events.NOT_ENOUGH_FOOD, side.getNumber(), middleX, middleY);
            }
        }
        if (building.isTraining() && building.train(stepSeconds) >= building.getQueued(0).getTime())
        {
            release(building, side.getNumber(), middleX, middleY);
        }
    }

    /**
     * Brings the head of a queue out, trained, on the free cell beside the building nearest the rally point; it waits
     * while none is free.
     *
     * @param building The building, its head trained.
     * @param side The side.
     * @param middleX The horizontal coordinate of the middle of the building, in meters.
     * @param middleY The vertical coordinate of the middle of the building, in meters.
     */
    private void release(Building building, int side, double middleX, double middleY)
    {
        final double rallyX = building.isRallied() ? building.getRallyX() : Math.floor(middleX) + HALF;
        final double rallyY = building.isRallied() ? building.getRallyY() : building.getCellY() - HALF;
        final int cell = nearest(building, rallyX, rallyY);
        if (cell >= 0)
        {
            final int row = cell / Level.SIZE;
            final double x = cell % Level.SIZE + HALF;
            final double y = row + HALF;
            final Unit unit = board.addTrained(building.getQueued(0), side, x, y);
            if (building.isRallied())
            {
                unit.rally(rallyX, rallyY);
            }
            building.dequeue(0);
            realm.getSide(side).tally(Side.TRAINED);
            realm.getEvents().add(Events.TRAINED, side, x, y);
            realm.getEvents().add(Events.TRAINING_COMPLETE, side, middleX, middleY);
        }
    }
}
