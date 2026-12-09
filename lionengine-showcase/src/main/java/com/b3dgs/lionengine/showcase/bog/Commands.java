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

/**
 * The orders of the player (ADR-0272, "Orders by the player", "Panel"; ADR-0283 decision 13, ADR-0284), given through
 * the fixed command keys of the panel before it has buttons (batch 3), and the right button.
 *
 * <p>
 * <b>Right button</b>, with own units selected, over the world: another side's unit or building, or the ground, a
 * move to its point; a tree with wood or a mine, the workers sent to it (the others move); an own town hall, the
 * workers carrying sent home (the others move); an own site, the workers sent to help it (the others move). With an
 * own building that trains selected, the right button sets its rally point. <b>Keys</b> with own units selected:
 * {@code M} enters the targeting of a move, {@code S} stops them; with workers among them, {@code G} enters the
 * targeting of a gather (a tree or a mine), {@code R} sends the workers carrying home, {@code B} opens the build page,
 * where {@code H}, {@code F} and {@code K} place a town hall, a farm or the barracks ({@code ESC} closes it). With an
 * own town hall selected {@code W} trains a worker; with own barracks, {@code F} a close combat soldier and {@code R}
 * a distant one; with an own site, {@code ESC} cancels it. A targeting takes the next left click in the world: a move
 * to its point, a gather of the tree or mine under it, a building placed with its footprint under the pointer (the
 * footprint of a building of {@code n} cells centered on the pointer); a right click or {@code ESC} leaves it. The
 * orders go to the match, applied at its next step, and are checked there.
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
    /** Mode: the build page of the workers, not a targeting. */
    static final int PAGE = 4;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The side of the player. */
    private final int side;
    /** The point under the pointer at the step. */
    private final Point point = new Point();
    /** The mode. */
    private int mode;
    /** The building placed in the mode {@link #PLACE}. */
    private Kind placing;

    /**
     * Creates the commands of a player.
     *
     * @param side The side of the player.
     */
    Commands(int side)
    {
        this.side = side;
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
     * Reads the commands of a step and gives their orders.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @return {@code true} if an order of units was given.
     */
    boolean update(Match match, Selection selection, Controls controls, Lens lens)
    {
        final double x = controls.getPointerX();
        final double y = controls.getPointerY();
        point.set(lens.toWorldX(x), lens.toWorldY(y), controls.isPointerInside() && Lens.isInside(x, y));
        boolean given = false;
        if (isTargeting())
        {
            given = target(match, selection, controls, point);
        }
        else if (selection.isCommanding())
        {
            given = command(match, selection, controls, point);
        }
        else
        {
            mode = NONE;
            building(match, selection, controls, point);
        }
        return given;
    }

    /**
     * Reads a step of a targeting: a left click in the world gives its order, a right click leaves it.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param point The point under the pointer.
     * @return {@code true} if an order was given.
     */
    private boolean target(Match match, Selection selection, Controls controls, Point point)
    {
        boolean given = false;
        if (controls.wasPressed(Controls.COMMAND) || !selection.isCommanding())
        {
            mode = NONE;
        }
        else if (point.world() && controls.wasPressed(Controls.CLICK))
        {
            final long[] units = selection.getOwnUnits();
            switch (mode)
            {
                case MOVE -> match.give(new Order(OrderType.MOVE, side, units, point.x(), point.y()));
                case GATHER -> gather(match, workers(match, units, true), point);
                default -> match.give(Order.build(side,
                                                  workers(match, units, true),
                                                  placing,
                                                  footprintX(placing, point.x()),
                                                  footprintY(placing, point.y())));
            }
            mode = NONE;
            given = true;
        }
        return given;
    }

    /**
     * Reads the commands of a step with own units selected: the right button and the keys.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param point The point under the pointer.
     * @return {@code true} if an order was given.
     */
    private boolean command(Match match, Selection selection, Controls controls, Point point)
    {
        final Faction faction = getWorkers(match, selection);
        boolean given = false;
        if (point.world() && controls.wasPressed(Controls.COMMAND))
        {
            right(match, selection.getOwnUnits(), point);
            given = true;
        }
        else if (controls.wasPressed(Controls.STOP))
        {
            match.give(new Order(OrderType.STOP, side, selection.getOwnUnits(), 0.0, 0.0));
            given = true;
        }
        else if (mode == PAGE && faction != null)
        {
            page(controls, faction);
        }
        else if (faction != null && controls.wasPressed(Controls.RETURN))
        {
            match.give(new Order(OrderType.RETURN, side, workers(match, selection.getOwnUnits(), true), 0.0, 0.0));
            given = true;
        }
        else
        {
            mode = keys(controls, faction != null);
        }
        return given;
    }

    /**
     * Returns the mode the keys of own units enter: the targeting of a move, of a gather, or the build page.
     *
     * @param controls The input.
     * @param working {@code true} if workers are selected.
     * @return The mode.
     */
    private static int keys(Controls controls, boolean working)
    {
        final int next;
        if (controls.wasPressed(Controls.MOVE))
        {
            next = MOVE;
        }
        else if (working && controls.wasPressed(Controls.GATHER))
        {
            next = GATHER;
        }
        else
        {
            next = working && controls.wasPressed(Controls.BUILD) ? PAGE : NONE;
        }
        return next;
    }

    /**
     * Reads a step of the build page: a building key enters its placing.
     *
     * @param controls The input.
     * @param faction The faction of the workers.
     */
    private void page(Controls controls, Faction faction)
    {
        Kind kind = null;
        if (controls.wasPressed(Controls.HALL))
        {
            kind = faction.getHall();
        }
        else if (controls.wasPressed(Controls.FARM))
        {
            kind = faction.getFarm();
        }
        else if (controls.wasPressed(Controls.BARRACKS))
        {
            kind = faction.getBarracks();
        }
        if (kind != null)
        {
            placing = kind;
            mode = PLACE;
        }
    }

    /**
     * Returns the faction of the workers selected.
     *
     * @param match The match.
     * @param selection The selection, of own units.
     * @return The faction of its first worker, {@code null} if it holds none.
     */
    private static Faction getWorkers(Match match, Selection selection)
    {
        Faction faction = null;
        for (int i = 0; i < selection.size() && faction == null; i++)
        {
            final Kind kind = match.getBoard().getUnit(selection.get(i)).getKind();
            faction = kind.isWorker() ? kind.getFaction() : null;
        }
        return faction;
    }

    /**
     * Gives the order of the right button over the world.
     *
     * @param match The match.
     * @param units The own units selected.
     * @param point The point under the pointer.
     */
    private void right(Match match, long[] units, Point point)
    {
        final Board board = match.getBoard();
        final long id = Selection.pick(match, point.x(), point.y());
        final long[] workers = workers(match, units, true);
        final long[] others = workers(match, units, false);
        final boolean tree = id == Selection.NONE && isTree(match, point);
        if (workers.length > 0 && (tree || board.isMine(id)))
        {
            gather(match, workers, point);
            move(match, others, point);
        }
        else if (workers.length > 0 && isOwnSite(board, id))
        {
            match.give(Order.toward(OrderType.BUILD, side, workers, id));
            move(match, others, point);
        }
        else if (workers.length > 0 && isOwnHome(board, id))
        {
            match.give(new Order(OrderType.RETURN, side, workers, 0.0, 0.0));
            move(match, others, point);
        }
        else
        {
            move(match, units, point);
        }
    }

    /**
     * Reads the commands of an own building selected alone: the training keys, the rally point, the cancel of a site.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param point The point under the pointer.
     */
    private void building(Match match, Selection selection, Controls controls, Point point)
    {
        final long id = selection.size() == 1 ? selection.get(0) : Selection.NONE;
        final Board board = match.getBoard();
        if (id != Selection.NONE && board.isBuilding(id) && board.getBuilding(id).getSide() == side)
        {
            final Building building = board.getBuilding(id);
            trains(match, id, building.getKind(), controls);
            if (building.getKind().isTraining() && point.world() && controls.wasPressed(Controls.COMMAND))
            {
                match.give(Order.of(OrderType.RALLY, side, id, null, point.x(), point.y()));
            }
        }
    }

    /**
     * Gives the orders to train of the keys of a building: a worker at a town hall, the soldiers at the barracks.
     *
     * @param match The match.
     * @param id The building.
     * @param kind Its kind.
     * @param controls The input.
     */
    private void trains(Match match, long id, Kind kind, Controls controls)
    {
        final Faction faction = kind.getFaction();
        if (kind.isHall())
        {
            train(match, id, controls.wasPressed(Controls.WORKER) ? faction.getWorker() : null);
        }
        else if (kind == faction.getBarracks())
        {
            train(match, id, controls.wasPressed(Controls.FARM) ? faction.getMelee() : null);
            train(match, id, controls.wasPressed(Controls.RETURN) ? faction.getDistant() : null);
        }
    }

    /**
     * Gives the order to train a unit, when one was asked.
     *
     * @param match The match.
     * @param building The building.
     * @param kind The unit, {@code null} if none was asked.
     */
    private void train(Match match, long building, Kind kind)
    {
        if (kind != null)
        {
            match.give(Order.of(OrderType.TRAIN, side, building, kind, 0.0, 0.0));
        }
    }

    /**
     * Leaves a targeting or the build page, or cancels an own site selected alone.
     *
     * @param match The match.
     * @param selection The selection.
     * @return {@code true} if the key was used.
     */
    boolean back(Match match, Selection selection)
    {
        boolean used = cancel();
        final long id = selection.size() == 1 ? selection.get(0) : Selection.NONE;
        if (!used && id != Selection.NONE && isOwnSite(match.getBoard(), id))
        {
            match.give(Order.of(OrderType.CANCEL_BUILD, side, id, null, 0.0, 0.0));
            used = true;
        }
        return used;
    }

    /**
     * Gives workers the gather of what is under a point: the mine there, or the tree of its cell.
     *
     * @param match The match.
     * @param workers The workers.
     * @param point The point.
     */
    private void gather(Match match, long[] workers, Point point)
    {
        final long id = Selection.pick(match, point.x(), point.y());
        if (match.getBoard().isMine(id))
        {
            match.give(Order.toward(OrderType.GATHER, side, workers, id));
        }
        else
        {
            match.give(new Order(OrderType.GATHER, side, workers, point.x(), point.y()));
        }
    }

    /**
     * Gives units a move to a point, when there are units.
     *
     * @param match The match.
     * @param units The units.
     * @param point The point.
     */
    private void move(Match match, long[] units, Point point)
    {
        if (units.length > 0)
        {
            match.give(new Order(OrderType.MOVE, side, units, point.x(), point.y()));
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
     * Tells whether a point is on a tree with wood.
     *
     * @param match The match.
     * @param point The point.
     * @return {@code true} if on a tree.
     */
    static boolean isTree(Match match, Point point)
    {
        return match.getRealm().getWoods().isTree((int) Math.floor(point.x()), (int) Math.floor(point.y()));
    }

    /**
     * Tells whether an object is a site of the player.
     *
     * @param board The objects.
     * @param id The object.
     * @return {@code true} if an own site.
     */
    boolean isOwnSite(Board board, long id)
    {
        final boolean building = id != Selection.NONE && board.isBuilding(id);
        return building && board.getBuilding(id).getSide() == side && board.getBuilding(id).getStage() == Building.SITE;
    }

    /**
     * Tells whether an object is a complete town hall of the player.
     *
     * @param board The objects.
     * @param id The object.
     * @return {@code true} if an own home.
     */
    private boolean isOwnHome(Board board, long id)
    {
        return id != Selection.NONE && board.isBuilding(id) && Homes.isHome(board.getBuilding(id), side);
    }

    /**
     * Leaves the targeting and the build page.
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
     * Tells whether a targeting takes the next left click.
     *
     * @return {@code true} in a targeting.
     */
    boolean isTargeting()
    {
        return mode == MOVE || mode == GATHER || mode == PLACE;
    }

    /**
     * Returns the mode.
     *
     * @return {@link #NONE}, {@link #MOVE}, {@link #GATHER}, {@link #PLACE} or {@link #PAGE}.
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

    /**
     * The point of the world under the pointer at a step.
     */
    static final class Point
    {
        /** The horizontal coordinate, in meters. */
        private double x;
        /** The vertical coordinate, in meters. */
        private double y;
        /** {@code true} if the pointer is over the world. */
        private boolean world;

        /**
         * Creates a point.
         */
        Point()
        {
            super();
        }

        /**
         * Sets the point.
         *
         * @param px The horizontal coordinate, in meters.
         * @param py The vertical coordinate, in meters.
         * @param over {@code true} if the pointer is over the world.
         */
        void set(double px, double py, boolean over)
        {
            x = px;
            y = py;
            world = over;
        }

        /**
         * Returns the horizontal coordinate.
         *
         * @return The coordinate, in meters.
         */
        double x()
        {
            return x;
        }

        /**
         * Returns the vertical coordinate.
         *
         * @return The coordinate, in meters.
         */
        double y()
        {
            return y;
        }

        /**
         * Tells whether the pointer is over the world.
         *
         * @return {@code true} if over the world.
         */
        boolean world()
        {
            return world;
        }
    }
}
