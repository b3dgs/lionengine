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

import java.util.Arrays;

import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Fields;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Order;
import com.b3dgs.lionengine.showcase.bog.OrderType;

/**
 * The orders of the player (real-time-strategy.md, "Selection and orders" and "Display"; ADR-0283 decision 13,
 * ADR-0284, ADR-0285): the right button, the targetings and the commands of the buttons of the panel ({@link Panel}),
 * whose keys are their shortcut codes.
 *
 * <p>
 * <b>Right button</b>, with own units selected, over the world: another side's unit or building it sees, an attack of
 * it by every unit selected, workers too (ADR-0286); the ground, a move to its point; a tree with wood or a mine, the
 * workers sent to it (the others move); an own town hall, the workers carrying sent home (the others move); an own
 * site, the workers sent to help it (the others move). With an own building that trains selected, the right button sets
 * its rally point. <b>Commands</b> of the panel: the targeting of a move, a gather, an attack or an attack-move ({@link
 * #target(int)}), a building placed ({@link #startPlacing(Kind)}), the stop ({@link #stop(Match, Selection)}), the
 * workers carrying sent home ({@link #carry(Match, Selection)}), a unit trained, a site cancelled, a unit of a queue
 * cancelled, a move to a cell of the minimap. A targeting takes the next left click in the world: a move to its point,
 * a gather of the tree or mine under it, an attack of the unit or building under it, an attack-move to its point, a
 * building placed with its footprint under the pointer (the footprint of a building of {@code n} cells centered on the
 * pointer); a right click or {@code ESC} leaves it. The orders go to the match, applied at its next step, and are
 * checked there. Played by touch, a tap of a finger on the world gives the order of a targeting, else of the right
 * button ({@link #tap(Match, Selection, double, double)}, ADR-0290); no rally point is set by touch.
 * </p>
 */
final class Commands
{
    /** Mode: no targeting. */
    static final int NONE = 0;
    /** Mode: the targeting of a move. */
    static final int MOVE = 1;
    /** Mode: the targeting of a gather. */
    static final int GATHER = 2;
    /** Mode: a building placed by the next left click. */
    static final int PLACE = 3;
    /** Targeting of an attack: the next left click names the target (ADR-0286). */
    static final int ATTACK = 4;
    /** Targeting of an attack-move: the next left click gives the point. */
    static final int ADVANCE = 5;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The horizontal coordinate of the point under the pointer at the step, in meters. */
    private double pointX;
    /** The vertical coordinate of the point under the pointer at the step, in meters. */
    private double pointY;
    /** {@code true} if the pointer is over the world at the step. */
    private boolean world;
    /** The mode. */
    private int mode;
    /** The building placed in the mode {@link #PLACE}. */
    private Kind placing;
    /** {@code true} once an order of units was given, until taken. */
    private boolean given;

    /**
     * Creates the commands of the player.
     */
    Commands()
    {
        super();
    }

    /**
     * Returns the column of the bottom-left cell of the footprint of a building placed at a point.
     *
     * @param kind The building.
     * @param x The horizontal coordinate of the point, in meters.
     * @return The column.
     */
    static int footprintX(Kind kind, double x)
    {
        return (int) Math.floor(x - kind.getSize() * HALF + HALF);
    }

    /**
     * Returns the row of the bottom-left cell of the footprint of a building placed at a point.
     *
     * @param kind The building.
     * @param y The vertical coordinate of the point, in meters.
     * @return The row.
     */
    static int footprintY(Kind kind, double y)
    {
        return (int) Math.floor(y - kind.getSize() * HALF + HALF);
    }

    /**
     * Reads the pointer of a step and gives its orders: the click of a targeting, the right button.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @param free {@code false} while the pointer is over the panel or the top bar, or in a gesture of the panel: it
     *            never reaches the world then.
     */
    void update(Match match, Selection selection, Controls controls, Lens lens, boolean free)
    {
        final double x = controls.getPointerX();
        final double y = controls.getPointerY();
        pointX = lens.toWorldX(x);
        pointY = lens.toWorldY(y);
        world = free && controls.isPointerInside() && Lens.isInside(x, y);
        if (isTargeting())
        {
            target(match, selection, controls);
        }
        else if (selection.isCommanding())
        {
            if (world && controls.wasPressed(Controls.COMMAND))
            {
                right(match, selection.getOwnUnits());
                given = true;
            }
        }
        else
        {
            mode = NONE;
            rally(match, selection, controls);
        }
    }

    /**
     * Reads a step of a targeting: a left click in the world gives its order, a right click leaves it.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     */
    private void target(Match match, Selection selection, Controls controls)
    {
        if (controls.wasPressed(Controls.COMMAND) || !selection.isCommanding())
        {
            mode = NONE;
        }
        else if (world && controls.wasPressed(Controls.CLICK))
        {
            aim(match, selection);
        }
    }

    /**
     * Gives the order of a targeting at the point of the step, and leaves the targeting.
     *
     * @param match The match.
     * @param selection The selection, with own units.
     */
    private void aim(Match match, Selection selection)
    {
        final int side = match.getPlayer();
        final long[] units = selection.getOwnUnits();
        switch (mode)
        {
            case MOVE -> match.give(new Order(OrderType.MOVE, side, units, pointX, pointY));
            case GATHER -> gather(match, workers(match, units, true));
            case ATTACK -> match.give(Order.toward(OrderType.ATTACK,
                                                   side,
                                                   units,
                                                   Picking.pick(match, pointX, pointY)));
            case ADVANCE -> match.give(new Order(OrderType.ATTACK_MOVE, side, units, pointX, pointY));
            default -> match.give(Order.build(side,
                                              workers(match, units, true),
                                              placing,
                                              footprintX(placing, pointX),
                                              footprintY(placing, pointY)));
        }
        mode = NONE;
        given = true;
    }

    /**
     * Gives the order of the tap of a finger on the world, played by touch (ADR-0290): in a targeting, the order of the
     * targeting there; else, with own units selected, the order of the right button there.
     *
     * @param match The match.
     * @param selection The selection.
     * @param x The horizontal coordinate of the tap, in meters.
     * @param y The vertical coordinate of the tap, in meters.
     */
    void tap(Match match, Selection selection, double x, double y)
    {
        pointX = x;
        pointY = y;
        world = true;
        if (!selection.isCommanding())
        {
            mode = NONE;
        }
        else if (isTargeting())
        {
            aim(match, selection);
        }
        else
        {
            right(match, selection.getOwnUnits());
            given = true;
        }
    }

    /**
     * Enters a targeting: the next left click in the world gives its order.
     *
     * @param targeting {@link #MOVE} or {@link #GATHER}.
     */
    void target(int targeting)
    {
        mode = targeting;
    }

    /**
     * Enters the placing of a building: the next left click in the world gives its construction.
     *
     * @param kind The building.
     */
    void startPlacing(Kind kind)
    {
        placing = kind;
        mode = PLACE;
    }

    /**
     * Stops the own units selected.
     *
     * @param match The match.
     * @param selection The selection.
     */
    void stop(Match match, Selection selection)
    {
        match.give(new Order(OrderType.STOP, match.getPlayer(), selection.getOwnUnits(), 0.0, 0.0));
        given = true;
    }

    /**
     * Sends the workers selected home with what they carry.
     *
     * @param match The match.
     * @param selection The selection.
     */
    void carry(Match match, Selection selection)
    {
        final long[] workers = workers(match, selection.getOwnUnits(), true);
        match.give(new Order(OrderType.RETURN, match.getPlayer(), workers, 0.0, 0.0));
        given = true;
    }

    /**
     * Gives the own units selected a move to a point: a right click on the minimap.
     *
     * @param match The match.
     * @param selection The selection.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     */
    void moveTo(Match match, Selection selection, double x, double y)
    {
        if (selection.isCommanding())
        {
            match.give(new Order(OrderType.MOVE, match.getPlayer(), selection.getOwnUnits(), x, y));
            given = true;
        }
    }

    /**
     * Gives the order to train a unit at a building.
     *
     * @param match The match.
     * @param building The building.
     * @param kind The unit.
     */
    static void train(Match match, long building, Kind kind)
    {
        match.give(Order.of(OrderType.TRAIN, match.getPlayer(), building, kind, 0.0, 0.0));
    }

    /**
     * Cancels a unit of the queue of a building, its whole cost given back.
     *
     * @param match The match.
     * @param building The building.
     * @param slot The slot of the queue, {@code 0} for its head.
     */
    static void cancelTrain(Match match, long building, int slot)
    {
        match.give(Order.of(OrderType.CANCEL_TRAIN, match.getPlayer(), building, null, slot, 0.0));
    }

    /**
     * Cancels an own site, 75 % of its cost given back.
     *
     * @param match The match.
     * @param site The site.
     */
    static void cancelSite(Match match, long site)
    {
        match.give(Order.of(OrderType.CANCEL_BUILD, match.getPlayer(), site, null, 0.0, 0.0));
    }

    /**
     * Gives the order of the right button over the world.
     *
     * @param match The match.
     * @param units The own units selected.
     */
    private void right(Match match, long[] units)
    {
        final int side = match.getPlayer();
        final Board board = match.getBoard();
        final long id = Picking.pick(match, pointX, pointY);
        final long[] workers = workers(match, units, true);
        final long[] others = workers(match, units, false);
        final boolean tree = id == Board.NONE && isTree(match);
        if (isEnemy(match, id))
        {
            match.give(Order.toward(OrderType.ATTACK, side, units, id));
        }
        else if (workers.length > 0 && (tree || board.isMine(id)))
        {
            gather(match, workers);
            move(match, others);
        }
        else if (workers.length > 0 && isOwnSite(match, id))
        {
            match.give(Order.toward(OrderType.BUILD, side, workers, id));
            move(match, others);
        }
        else if (workers.length > 0 && isOwnHome(match, id))
        {
            match.give(new Order(OrderType.RETURN, side, workers, 0.0, 0.0));
            move(match, others);
        }
        else
        {
            move(match, units);
        }
    }

    /**
     * Sets the rally point of an own building that trains selected alone, by the right button over the world.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     */
    private void rally(Match match, Selection selection, Controls controls)
    {
        final long id = selection.size() == 1 ? selection.get(0) : Board.NONE;
        final Board board = match.getBoard();
        final boolean own = id != Board.NONE && board.isBuilding(id) && board.getSideOf(id) == match.getPlayer();
        if (own && board.getBuilding(id).getKind().isTraining() && world
            && controls.wasPressed(Controls.COMMAND))
        {
            match.give(Order.of(OrderType.RALLY, match.getPlayer(), id, null, pointX, pointY));
        }
    }

    /**
     * Gives workers the gather of what is under the point: the mine there, or the tree of its cell.
     *
     * @param match The match.
     * @param workers The workers.
     */
    private void gather(Match match, long[] workers)
    {
        final long id = Picking.pick(match, pointX, pointY);
        if (match.getBoard().isMine(id))
        {
            match.give(Order.toward(OrderType.GATHER, match.getPlayer(), workers, id));
        }
        else
        {
            match.give(new Order(OrderType.GATHER, match.getPlayer(), workers, pointX, pointY));
        }
    }

    /**
     * Gives units a move to the point, when there are units.
     *
     * @param match The match.
     * @param units The units.
     */
    private void move(Match match, long[] units)
    {
        if (units.length > 0)
        {
            match.give(new Order(OrderType.MOVE, match.getPlayer(), units, pointX, pointY));
        }
    }

    /**
     * Returns the workers of units, or the others.
     *
     * @param match The match.
     * @param units The units.
     * @param working {@code true} for the workers, {@code false} for the others.
     * @return The units kept.
     */
    private static long[] workers(Match match, long[] units, boolean working)
    {
        final long[] kept = new long[units.length];
        int count = 0;
        for (final long unit : units)
        {
            if (match.getBoard().getUnit(unit).getKind().isWorker() == working)
            {
                kept[count] = unit;
                count++;
            }
        }
        return Arrays.copyOf(kept, count);
    }

    /**
     * Tells whether the point is on a tree with wood.
     *
     * @param match The match.
     * @return {@code true} if on a tree.
     */
    private boolean isTree(Match match)
    {
        return match.getRealm().getWoods().isTree((int) Math.floor(pointX), (int) Math.floor(pointY));
    }

    /**
     * Tells whether an object is a unit or a building of another side.
     *
     * @param match The match.
     * @param id The object, {@link Board#NONE} for none.
     * @return {@code true} if an enemy.
     */
    private static boolean isEnemy(Match match, long id)
    {
        final Board board = match.getBoard();
        return id != Board.NONE && (board.isUnit(id) || board.isBuilding(id))
               && board.getSideOf(id) != match.getPlayer();
    }

    /**
     * Tells whether an object is a site of the player.
     *
     * @param match The match.
     * @param id The object, {@link Board#NONE} for none.
     * @return {@code true} if an own site.
     */
    static boolean isOwnSite(Match match, long id)
    {
        final Board board = match.getBoard();
        return id != Board.NONE && board.isBuilding(id) && board.getSideOf(id) == match.getPlayer()
               && board.getBuilding(id).getStage() == Building.SITE;
    }

    /**
     * Tells whether an object is a complete town hall of the player.
     *
     * @param match The match.
     * @param id The object.
     * @return {@code true} if an own home.
     */
    private static boolean isOwnHome(Match match, long id)
    {
        final Board board = match.getBoard();
        return id != Board.NONE && board.isBuilding(id) && Fields.isHome(board.getBuilding(id), match.getPlayer());
    }

    /**
     * Leaves the targeting.
     *
     * @return {@code true} if one was left.
     */
    boolean cancel()
    {
        final boolean was = mode != NONE;
        mode = NONE;
        return was;
    }

    /**
     * Takes the news of an order of units given since the last call, which the voice of the units answers.
     *
     * @return {@code true} once after such an order.
     */
    boolean takeGiven()
    {
        final boolean taken = given;
        given = false;
        return taken;
    }

    /**
     * Tells whether a targeting takes the next left click.
     *
     * @return {@code true} in a targeting.
     */
    boolean isTargeting()
    {
        return mode != NONE;
    }

    /**
     * Returns the mode.
     *
     * @return {@link #NONE}, {@link #MOVE}, {@link #GATHER} or {@link #PLACE}.
     */
    int getMode()
    {
        return mode;
    }

    /**
     * Returns the building placed.
     *
     * @return The building, {@code null} out of the mode {@link #PLACE}.
     */
    Kind getPlacing()
    {
        return mode == PLACE ? placing : null;
    }
}
