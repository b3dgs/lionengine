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

import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;

/**
 * The orders of the economy (ADR-0272, "World, steps and orders", "Economy"), checked and applied by {@link Orders}:
 * {@code GATHER}, {@code RETURN}, {@code BUILD}, {@code CANCEL_BUILD}, {@code TRAIN}, {@code CANCEL_TRAIN} and
 * {@code RALLY}.
 *
 * <p>
 * The orders of units name workers of the side, alive and not inside a mine ({@link Orders}). {@code GATHER} names a
 * tree with wood or a mine not caved in; {@code BUILD} a building of the faction on a footprint that can be built
 * ({@code CANNOT BUILD THERE} otherwise) and that the side can pay ({@code NOT ENOUGH GOLD}, {@code NOT ENOUGH WOOD}),
 * paid at the order, or a site of the side to help; {@code CANCEL_BUILD} a building planned or a site of the side;
 * {@code TRAIN} a complete building of the side that trains the kind, its queue not full, the price paid at the order;
 * {@code CANCEL_TRAIN} a unit of the queue of a building of the side, its whole price given back; {@code RALLY} a
 * complete building of the side that trains, and a point inside the map.
 * </p>
 */
final class Works
{
    /** The whole price, in percent. */
    private static final int WHOLE = 100;

    /** The state of the match. */
    private final Realm realm;
    /** The minds. */
    private final Minds minds;
    /** The work of the workers. */
    private final Labor labor;

    /**
     * Creates the orders of the economy.
     *
     * @param realm The state of the match.
     * @param minds The minds.
     * @param labor The work of the workers.
     */
    Works(Realm realm, Minds minds, Labor labor)
    {
        this.realm = realm;
        this.minds = minds;
        this.labor = labor;
    }

    /**
     * Tells whether every unit of an order is a worker.
     *
     * @param order The order, its units alive.
     * @return {@code true} if all are workers.
     */
    boolean areWorkers(Order order)
    {
        boolean workers = true;
        for (int i = 0; i < order.getCount() && workers; i++)
        {
            workers = realm.getBoard().getUnit(order.getUnit(i)).getKind().isWorker();
        }
        return workers;
    }

    /**
     * Checks and applies an order of the economy; a refusal adds its message, if any.
     *
     * @param order The order; for the orders of units, its units checked.
     * @return {@code true} if applied, {@code false} if refused.
     */
    boolean apply(Order order)
    {
        final boolean applied;
        switch (order.getType())
        {
            case GATHER -> applied = gather(order);
            case RETURN -> applied = goHome(order);
            case BUILD -> applied = build(order);
            case CANCEL_BUILD -> applied = cancelBuild(order);
            case TRAIN -> applied = train(order);
            case CANCEL_TRAIN -> applied = cancelTrain(order);
            default -> applied = rally(order);
        }
        return applied;
    }

    /**
     * Applies {@code GATHER}: the workers sent to a mine or a tree.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean gather(Order order)
    {
        final Board board = realm.getBoard();
        final long mine = order.getTarget();
        final int x = order.getCellX();
        final int y = order.getCellY();
        final Sight sight = realm.getSight();
        final boolean valid;
        if (mine == Order.NONE)
        {
            valid = realm.getWoods().isTree(x, y) && sight.isExplored(order.getSide(), x, y);
        }
        else
        {
            valid = board.isMine(mine) && !board.getMine(mine).isCaved() && isExplored(order.getSide(), mine);
        }
        for (int i = 0; i < order.getCount() && valid; i++)
        {
            final long id = order.getUnit(i);
            final Mind mind;
            if (mine == Order.NONE)
            {
                mind = labor.sendToTree(id, y * Level.SIZE + x);
            }
            else
            {
                mind = labor.sendToMine(id, mine);
            }
            minds.request(id, mind);
        }
        return valid;
    }

    /**
     * Tells whether a side has explored the middle of a mine.
     *
     * @param side The side.
     * @param mine The mine.
     * @return {@code true} if explored.
     */
    private boolean isExplored(int side, long mine)
    {
        final Mine trait = realm.getBoard().getMine(mine);
        return realm.getSight().isExplored(side, trait.getCellX() + 1, trait.getCellY() + 1);
    }

    /**
     * Applies {@code RETURN}: the workers sent home with their load.
     *
     * @param order The order.
     * @return {@code true}.
     */
    private boolean goHome(Order order)
    {
        for (int i = 0; i < order.getCount(); i++)
        {
            minds.request(order.getUnit(i), labor.sendHome(order.getUnit(i)));
        }
        return true;
    }

    /**
     * Applies {@code BUILD}: a new building planned, or a site helped.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean build(Order order)
    {
        final long site = order.getTarget();
        boolean applied = false;
        if (site != Order.NONE)
        {
            applied = labor.isSite(site) && realm.getBoard().getBuilding(site).getSide() == order.getSide();
            for (int i = 0; i < order.getCount() && applied; i++)
            {
                final long id = order.getUnit(i);
                minds.request(id, labor.sendToSite(id, site, realm.getBoard().getBuilding(site).getArea()));
            }
        }
        else if (isBuildable(order))
        {
            applied = plan(order);
        }
        return applied;
    }

    /**
     * Tells whether the building of an order is one of its faction on a footprint that can be built; tells the side
     * when the footprint cannot be built.
     *
     * @param order The order of a new building.
     * @return {@code true} if it can be built there.
     */
    private boolean isBuildable(Order order)
    {
        final Kind kind = order.getKind();
        final Side side = realm.getSide(order.getSide());
        boolean valid = kind != null && !kind.isUnit() && kind.getFaction() == side.getFaction();
        if (valid && !realm.getSites().canBuild(kind, order.getSide(), order.getCellX(), order.getCellY()))
        {
            message(order, Events.CANNOT_BUILD);
            valid = false;
        }
        return valid;
    }

    /**
     * Plans the building of an order once paid, and sends its workers to it.
     *
     * @param order The order of a new building that can be built.
     * @return {@code true} if paid and planned.
     */
    private boolean plan(Order order)
    {
        final Kind kind = order.getKind();
        final Side side = realm.getSide(order.getSide());
        final int lack = side.getShort(kind);
        if (lack != 0)
        {
            message(order, lack);
        }
        else
        {
            side.pay(kind);
            final int x = order.getCellX();
            final int y = order.getCellY();
            final long site = realm.getSites().plan(kind, side.getNumber(), x, y);
            final GoalArea area = new GoalArea(x, y, kind.getSize(), kind.getSize(), GoalReach.BESIDE);
            for (int i = 0; i < order.getCount(); i++)
            {
                minds.request(order.getUnit(i), labor.sendToSite(order.getUnit(i), site, area));
            }
        }
        return lack == 0;
    }

    /**
     * Applies {@code CANCEL_BUILD}.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean cancelBuild(Order order)
    {
        final boolean valid = labor.isSite(order.getTarget()) && isOwn(order);
        if (valid)
        {
            realm.getSites().cancel(order.getTarget(), Sites.REFUND);
        }
        return valid;
    }

    /**
     * Applies {@code TRAIN}.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean train(Order order)
    {
        final Kind kind = order.getKind();
        boolean valid = isOwn(order) && kind != null;
        if (valid)
        {
            final Building building = realm.getBoard().getBuilding(order.getTarget());
            valid = building.isComplete()
                    && building.getKind().trains(kind)
                    && building.getQueueSize() < Building.QUEUE;
        }
        if (valid)
        {
            final Side side = realm.getSide(order.getSide());
            final int lack = side.getShort(kind);
            if (lack == 0)
            {
                side.pay(kind);
                realm.getBoard().getBuilding(order.getTarget()).enqueue(kind);
            }
            else
            {
                message(order, lack);
                valid = false;
            }
        }
        return valid;
    }

    /**
     * Applies {@code CANCEL_TRAIN}: the whole price given back.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean cancelTrain(Order order)
    {
        boolean valid = isOwn(order);
        if (valid)
        {
            final Building building = realm.getBoard().getBuilding(order.getTarget());
            final int slot = order.getSlot();
            valid = slot >= 0 && slot < building.getQueueSize();
            if (valid)
            {
                realm.getSide(order.getSide()).refund(building.dequeue(slot), WHOLE);
            }
        }
        return valid;
    }

    /**
     * Applies {@code RALLY}.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean rally(Order order)
    {
        boolean valid = isOwn(order) && realm.getGround().isInside(order.getCellX(), order.getCellY());
        if (valid)
        {
            final Building building = realm.getBoard().getBuilding(order.getTarget());
            valid = building.isComplete() && building.getKind().isTraining();
            if (valid)
            {
                building.setRally(order.getX(), order.getY());
            }
        }
        return valid;
    }

    /**
     * Tells whether the building of an order is one of its side, in the world and not removed.
     *
     * @param order The order of a building.
     * @return {@code true} if own.
     */
    private boolean isOwn(Order order)
    {
        final Board board = realm.getBoard();
        final long id = order.getTarget();
        final boolean building = id != Order.NONE && board.isBuilding(id);
        return building
               && board.getBuilding(id).getSide() == order.getSide()
               && board.getBuilding(id).getStage() != Building.GONE;
    }

    /**
     * Tells the side of an order why it was refused.
     *
     * @param order The order.
     * @param message The message event.
     */
    private void message(Order order, int message)
    {
        realm.getEvents().add(message, order.getSide(), order.getX(), order.getY());
    }
}
