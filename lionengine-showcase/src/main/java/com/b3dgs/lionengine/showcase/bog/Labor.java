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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The work of the workers (ADR-0272, "Economy"; the stroke and the time in a mine 1.25 times faster, ADR-0314), run
 * by their minds ({@link Minds}): the trips to a tree, to a mine and to a site, the strokes, the time in a mine, the
 * loads carried home and dropped.
 *
 * <p>
 * <b>Wood.</b> A worker sent to a tree walks to a free cell beside it (a search toward the tree reached beside,
 * ADR-0274), faces it and strikes once every {@value #STROKE} s, each stroke moving one wood from the tree to the
 * worker; with {@value #LOAD} wood it carries them home. When its tree is felled, a worker carries what it has, or
 * looks for the nearest tree with wood along the field of the trees.
 * </p>
 *
 * <p>
 * <b>Gold.</b> A worker sent to a mine walks to a free cell beside its footprint, goes in (hidden), comes out
 * {@value #MINE_TIME} s later with {@value #LOAD} gold (what is left when less) on the free cell beside the mine
 * nearest its way home, and carries it home. The worker that empties a mine caves it in: the workers inside come out
 * with nothing, and each side that had workers there is told.
 * </p>
 *
 * <p>
 * <b>Home.</b> A worker carrying goes home along the field of its side; beside a complete town hall it drops its load
 * at once (its side gains it) and goes back: to the same tree while it has wood, else to the nearest tree, or to the
 * same mine while it has gold; after the order {@code RETURN} it waits. <b>Sites.</b> A worker sent to a site walks
 * beside it and, once it started, strikes it every {@value #HAMMER} s, each stroke adding as much work.
 * </p>
 *
 * <p>
 * A worker is beside its target within {@value #REACH} m of the footprint. A path that ends away from a tree or a home
 * is tried again at most {@value #TRIES} times; a worker that cannot reach its target waits.
 * </p>
 */
final class Labor
{
    /** The most a worker carries. */
    static final int LOAD = 10;
    /** Time between two strokes on a tree, in seconds. */
    static final double STROKE = 0.48;
    /** Time a worker stays in a mine, in seconds. */
    static final double MINE_TIME = 1.6;
    /** Time between two hammer strokes on a site, in seconds. */
    static final double HAMMER = 0.8;
    /** Distance to a footprint within which a worker is beside it, in meters. */
    static final double REACH = 1.0;
    /** Tries to reach a tree or a home when a path ends away from it. */
    static final int TRIES = 3;
    /** The middle of a cell. */
    private static final double HALF = 0.5;
    /** The neighbours of a cell, north first, clockwise. */
    private static final int[] NEIGHBOURS =
    {
        0, 1, 1, 1, 1, 0, 1, -1, 0, -1, -1, -1, -1, 0, -1, 1
    };

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The trees. */
    private final Woods woods;
    /** The fields. */
    private final Homes homes;
    /** The sites. */
    private final Sites sites;
    /** The state of the match. */
    private final Realm realm;
    /** The path requests. */
    private final Paths paths;
    /** The points of a route along a field, {@code x, y} pairs. */
    private final double[] points;
    /** {@code true} for each side told that a mine caved in, at the step. */
    private final boolean[] told = new boolean[Side.COUNT];

    /**
     * Creates the work of the workers.
     *
     * @param realm The state of the match.
     * @param paths The path requests.
     */
    Labor(Realm realm, Paths paths)
    {
        this.realm = realm;
        this.paths = paths;
        board = realm.getBoard();
        ground = realm.getGround();
        woods = realm.getWoods();
        homes = realm.getHomes();
        sites = realm.getSites();
        points = new double[ground.getWidth() * ground.getHeight() * 2];
    }

    /**
     * Sends a worker to a tree: home first when it carries gold.
     *
     * @param id The worker.
     * @param cell The cell of the tree, {@code y * width + x}.
     * @return The mind it takes.
     */
    Mind sendToTree(long id, int cell)
    {
        final Unit unit = board.getUnit(id);
        final Chore chore = unit.getChore();
        chore.aimTree(cell, TRIES);
        final Mind mind;
        if (chore.getLoad() == Load.GOLD)
        {
            mind = goHome(id, unit);
        }
        else
        {
            approachTree(id, unit, cell);
            mind = Mind.GATHER;
        }
        return mind;
    }

    /**
     * Sends a worker to a mine: home first when it carries something.
     *
     * @param id The worker.
     * @param mine The mine.
     * @return The mind it takes.
     */
    Mind sendToMine(long id, long mine)
    {
        final Unit unit = board.getUnit(id);
        final Chore chore = unit.getChore();
        chore.aimObject(mine);
        final Mind mind;
        if (chore.getAmount() > 0)
        {
            mind = goHome(id, unit);
        }
        else
        {
            approach(id, unit, board.getMine(mine).getArea());
            mind = Mind.GATHER;
        }
        return mind;
    }

    /**
     * Sends a worker home with what it carries, to wait there.
     *
     * @param id The worker.
     * @return The mind it takes.
     */
    Mind sendHome(long id)
    {
        final Unit unit = board.getUnit(id);
        final Chore chore = unit.getChore();
        Mind mind = Mind.IDLE;
        if (chore.getAmount() > 0)
        {
            chore.aimObject(Chore.NO_TARGET);
            mind = goHome(id, unit);
            chore.setReturning();
        }
        else
        {
            unit.stop();
        }
        return mind;
    }

    /**
     * Sends a worker to a site, planned or started.
     *
     * @param id The worker.
     * @param site The site, maybe planned at this step and not yet in the world.
     * @param area The cells beside its footprint.
     * @return The mind it takes.
     */
    Mind sendToSite(long id, long site, GoalArea area)
    {
        final Unit unit = board.getUnit(id);
        unit.getChore().aimObject(site);
        approach(id, unit, area);
        return Mind.BUILD;
    }

    /**
     * Runs a step of a worker gathering: on the way to its tree or mine, striking the tree, or inside the mine.
     *
     * @param id The worker.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    Mind gather(long id, double stepSeconds)
    {
        final Unit unit = board.getUnit(id);
        final Mind mind;
        if (unit.getChore().getCell() >= 0)
        {
            mind = tree(id, unit, stepSeconds);
        }
        else
        {
            mind = mine(id, unit, stepSeconds);
        }
        return mind;
    }

    /**
     * Runs a step of a worker at a tree.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind tree(long id, Unit unit, double stepSeconds)
    {
        final Chore chore = unit.getChore();
        final int x = chore.getCell() % ground.getWidth();
        final int y = chore.getCell() / ground.getWidth();
        Mind mind = Mind.GATHER;
        if (!woods.isTree(x, y))
        {
            mind = afterTree(id, unit);
        }
        else if (chore.getPhase() == Chore.APPROACH)
        {
            mind = approachingTree(id, unit, x, y, stepSeconds);
        }
        else if (chore.advance(stepSeconds) >= STROKE)
        {
            chore.countStroke(STROKE);
            chore.carry(Load.WOOD, 1);
            realm.getEvents().add(Events.STROKE, unit.getSide(), x + HALF, y + HALF);
            if (woods.take(x, y))
            {
                realm.getEvents().add(Events.FELLED, unit.getSide(), x + HALF, y + HALF);
                mind = afterTree(id, unit);
            }
            else if (chore.getAmount() >= LOAD)
            {
                mind = goHome(id, unit);
            }
        }
        return mind;
    }

    /**
     * Runs a step of a worker on its way to a tree: it starts to strike once beside it.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param x The column of the tree.
     * @param y The row of the tree.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind approachingTree(long id, Unit unit, int x, int y, double stepSeconds)
    {
        final Transformable position = board.getPosition(id);
        Mind mind = Mind.GATHER;
        if (isBeside(position, x, y, 1))
        {
            unit.stop();
            unit.face(Facing.of(x + HALF - position.getX(), y + HALF - position.getY()));
            unit.getChore().startWork(Chore.WORK, Chore.STRIKE);
            unit.getChore().setTries(TRIES);
        }
        else if (isStuck(id, unit, stepSeconds))
        {
            mind = unit.getChore().useTry() > 0 ? nearestTree(id, unit) : rest(unit);
        }
        else if (isBlocked(id, unit))
        {
            paths.request(id, unit.ask());
        }
        return mind;
    }

    /**
     * Sends a worker on after its tree was felled: home with what it has, else to the nearest tree.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @return The mind it takes.
     */
    private Mind afterTree(long id, Unit unit)
    {
        final Mind mind;
        if (unit.getChore().getAmount() > 0)
        {
            mind = goHome(id, unit);
        }
        else
        {
            mind = nearestTree(id, unit);
        }
        return mind;
    }

    /**
     * Sends a worker to the nearest tree with wood, along the field of the trees.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @return The mind it takes: {@link Mind#IDLE} when no tree is reached.
     */
    private Mind nearestTree(long id, Unit unit)
    {
        final Transformable position = board.getPosition(id);
        final CostField field = homes.getTrees(unit.getSide());
        final int goal = homes.goal(field, position.getX(), position.getY());
        final int tree = goal < 0 ? -1 : findTree(goal);
        Mind mind = Mind.IDLE;
        if (tree < 0)
        {
            rest(unit);
        }
        else
        {
            final Chore chore = unit.getChore();
            chore.aimTree(tree, chore.getTries());
            follow(id, unit, homes.route(field, position.getX(), position.getY(), points));
            mind = Mind.GATHER;
        }
        return mind;
    }

    /**
     * Returns a tree with wood beside a cell, in the order of the neighbours.
     *
     * @param cell The cell, {@code y * width + x}.
     * @return The cell of the tree, {@code -1} if none.
     */
    private int findTree(int cell)
    {
        final int x = cell % ground.getWidth();
        final int y = cell / ground.getWidth();
        int tree = -1;
        for (int i = 0; i < NEIGHBOURS.length && tree < 0; i += 2)
        {
            final int nx = x + NEIGHBOURS[i];
            final int ny = y + NEIGHBOURS[i + 1];
            if (woods.isTree(nx, ny))
            {
                tree = ny * ground.getWidth() + nx;
            }
        }
        return tree;
    }

    /**
     * Runs a step of a worker at a mine.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind mine(long id, Unit unit, double stepSeconds)
    {
        final Chore chore = unit.getChore();
        final long target = chore.getTarget();
        final Mind mind;
        if (!board.isMine(target))
        {
            mind = rest(unit);
        }
        else if (chore.getPhase() == Chore.INSIDE)
        {
            mind = inside(id, unit, board.getMine(target), stepSeconds);
        }
        else if (board.getMine(target).isCaved())
        {
            mind = chore.getAmount() > 0 ? goHome(id, unit) : rest(unit);
        }
        else
        {
            mind = approachingMine(id, unit, board.getMine(target), stepSeconds);
        }
        return mind;
    }

    /**
     * Runs a step of a worker on its way to a mine: it goes in once beside it.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param mine The mine.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind approachingMine(long id, Unit unit, Mine mine, double stepSeconds)
    {
        Mind mind = Mind.GATHER;
        if (isBeside(board.getPosition(id), mine.getCellX(), mine.getCellY(), Mine.SIZE))
        {
            unit.stop();
            unit.getChore().startWork(Chore.INSIDE, Chore.NONE);
            mine.enter(true);
            final double half = Mine.SIZE * HALF;
            realm.getEvents().add(Events.ENTERED, unit.getSide(), mine.getCellX() + half, mine.getCellY() + half);
        }
        else if (isStuck(id, unit, stepSeconds))
        {
            mind = rest(unit);
        }
        else if (isBlocked(id, unit))
        {
            paths.request(id, unit.ask());
        }
        return mind;
    }

    /**
     * Runs a step of a worker inside a mine: it comes out with gold after its time, or with nothing when the mine
     * caved in.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param mine The mine.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind inside(long id, Unit unit, Mine mine, double stepSeconds)
    {
        final Chore chore = unit.getChore();
        Mind mind = Mind.GATHER;
        if (mine.isCaved())
        {
            leave(id, unit, mine);
            mind = rest(unit);
        }
        else if (chore.advance(stepSeconds) >= MINE_TIME)
        {
            final int taken = mine.take(LOAD);
            leave(id, unit, mine);
            chore.carry(Load.GOLD, taken);
            final Transformable position = board.getPosition(id);
            realm.getEvents().add(Events.GLINT, unit.getSide(), position.getX(), position.getY());
            if (mine.isCaved())
            {
                cave(mine, unit.getSide());
            }
            mind = goHome(id, unit);
        }
        return mind;
    }

    /**
     * Brings a worker out of a mine, on the free cell beside it nearest its way home.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param mine The mine.
     */
    private void leave(long id, Unit unit, Mine mine)
    {
        mine.enter(false);
        unit.getChore().stand();
        final int best = exit(mine, homes.getHome(unit.getSide()));
        if (best >= 0)
        {
            final int row = best / ground.getWidth();
            final Transformable position = board.getPosition(id);
            position.setPosition(best % ground.getWidth() + HALF, row + HALF);
            position.setPreviousPosition(position.getX(), position.getY());
            board.getMovable(id).setVelocity(0.0, 0.0);
        }
    }

    /**
     * Returns the free cell beside a mine nearest the way home: the lowest cost of the field, the first in the order
     * of the ring on a tie or when no home is reached.
     *
     * @param mine The mine.
     * @param field The field home of the side.
     * @return The cell, {@code y * width + x}, {@code -1} if none is free.
     */
    private int exit(Mine mine, CostField field)
    {
        int best = -1;
        double cost = Double.POSITIVE_INFINITY;
        final int last = Mine.SIZE;
        for (int y = -1; y <= last; y++)
        {
            for (int x = -1; x <= last; x++)
            {
                final int cx = mine.getCellX() + x;
                final int cy = mine.getCellY() + y;
                final boolean ring = x < 0 || y < 0 || x == last || y == last;
                if (ring && ground.isPassable(cx, cy) && (best < 0 || field.getCost(cx, cy) < cost))
                {
                    best = cy * ground.getWidth() + cx;
                    cost = field.getCost(cx, cy);
                }
            }
        }
        return best;
    }

    /**
     * Caves a mine in: the event, and the message of each side that had workers there.
     *
     * @param mine The mine, emptied.
     * @param side The side of the worker that emptied it.
     */
    private void cave(Mine mine, int side)
    {
        final double half = Mine.SIZE * HALF;
        final double x = mine.getCellX() + half;
        final double y = mine.getCellY() + half;
        realm.getEvents().add(Events.CAVED, side, x, y);
        told[0] = side == 1;
        told[1] = side == 2;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit other = board.getUnit(units.getId(i));
            final Chore chore = other.getChore();
            if (chore.getPhase() == Chore.INSIDE && board.isMine(chore.getTarget())
                && board.getMine(chore.getTarget()) == mine)
            {
                told[other.getSide() - 1] = true;
            }
        }
        for (int number = 1; number <= Side.COUNT; number++)
        {
            if (told[number - 1])
            {
                realm.getEvents().add(Events.EXHAUSTED, number, x, y);
            }
        }
    }

    /**
     * Runs a step of a worker carrying: it drops its load beside a home, or keeps on its way.
     *
     * @param id The worker.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    Mind carry(long id, double stepSeconds)
    {
        final Unit unit = board.getUnit(id);
        final Chore chore = unit.getChore();
        final long home = findHome(id, unit.getSide());
        Mind mind = Mind.CARRY;
        if (chore.getAmount() == 0)
        {
            mind = goBack(id, unit);
        }
        else if (home != Chore.NO_TARGET)
        {
            drop(unit, board.getBuilding(home));
            mind = goBack(id, unit);
        }
        else if (isStuck(id, unit, stepSeconds))
        {
            mind = chore.useTry() > 0 ? route(id, unit) : rest(unit);
        }
        else if (isBlocked(id, unit))
        {
            mind = route(id, unit);
        }
        return mind;
    }

    /**
     * Returns a complete town hall of a side beside a worker.
     *
     * @param id The worker.
     * @param side Its side.
     * @return The town hall, {@link Chore#NO_TARGET} if none.
     */
    private long findHome(long id, int side)
    {
        final Transformable position = board.getPosition(id);
        final Query buildings = board.getBuildings();
        long home = Chore.NO_TARGET;
        for (int i = 0; i < buildings.getCount() && home == Chore.NO_TARGET; i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            if (Homes.isHome(building, side)
                && isBeside(position, building.getCellX(), building.getCellY(), building.getKind().getSize()))
            {
                home = buildings.getId(i);
            }
        }
        return home;
    }

    /**
     * Drops the load of a worker at a town hall: its side gains it.
     *
     * @param unit The worker.
     * @param home The town hall.
     */
    private void drop(Unit unit, Building home)
    {
        final Chore chore = unit.getChore();
        final Side side = realm.getSide(unit.getSide());
        final boolean gold = chore.getLoad() == Load.GOLD;
        if (gold)
        {
            side.addGold(chore.getAmount());
        }
        else
        {
            side.addWood(chore.getAmount());
        }
        final double half = home.getKind().getSize() * HALF;
        realm.getEvents()
             .add(gold ? Events.GOLD_DROPPED : Events.WOOD_DROPPED,
                  unit.getSide(),
                  home.getCellX() + half,
                  home.getCellY() + half);
        chore.drop();
    }

    /**
     * Sends a worker back to its work once its load is dropped: to its tree while it has wood, else to the nearest
     * tree, or to its mine while it has gold; after the order {@code RETURN}, or without work, it waits.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @return The mind it takes.
     */
    private Mind goBack(long id, Unit unit)
    {
        final Chore chore = unit.getChore();
        final int cell = chore.getCell();
        final long target = chore.getTarget();
        final Mind mind;
        if (chore.isReturning())
        {
            mind = rest(unit);
        }
        else if (cell >= 0)
        {
            mind = sendToTree(id, cell);
        }
        else if (board.isMine(target) && !board.getMine(target).isCaved())
        {
            mind = sendToMine(id, target);
        }
        else
        {
            mind = rest(unit);
        }
        return mind;
    }

    /**
     * Sends a worker home along the field of its side.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @return The mind it takes: {@link Mind#IDLE} when no home is reached.
     */
    private Mind goHome(long id, Unit unit)
    {
        final Chore chore = unit.getChore();
        chore.startApproach();
        chore.setTries(TRIES);
        return route(id, unit);
    }

    /**
     * Sets the route of a worker home along the field of its side.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @return {@link Mind#CARRY}, or {@link Mind#IDLE} when no home is reached.
     */
    private Mind route(long id, Unit unit)
    {
        final Transformable position = board.getPosition(id);
        final CostField field = homes.getHome(unit.getSide());
        final int count = homes.route(field, position.getX(), position.getY(), points);
        final Mind mind;
        if (count < 0)
        {
            unit.stop();
            mind = Mind.IDLE;
        }
        else
        {
            follow(id, unit, count);
            mind = Mind.CARRY;
        }
        return mind;
    }

    /**
     * Runs a step of a worker building: on its way to its site, or striking it once it started.
     *
     * @param id The worker.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    Mind build(long id, double stepSeconds)
    {
        final Unit unit = board.getUnit(id);
        final long site = unit.getChore().getTarget();
        Mind mind = Mind.BUILD;
        if (!sites.isFresh(site))
        {
            mind = isSite(site) ? work(id, unit, board.getBuilding(site), stepSeconds) : rest(unit);
        }
        return mind;
    }

    /**
     * Runs a step of a worker at its site, in the world: on its way to it, or striking it once it started.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param building The site.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind work(long id, Unit unit, Building building, double stepSeconds)
    {
        final Chore chore = unit.getChore();
        Mind mind = Mind.BUILD;
        if (chore.getPhase() == Chore.APPROACH)
        {
            final int size = building.getKind().getSize();
            if (isBeside(board.getPosition(id), building.getCellX(), building.getCellY(), size))
            {
                unit.stop();
                chore.startWork(Chore.WORK, Chore.BUILD);
            }
            else if (isStuck(id, unit, stepSeconds))
            {
                mind = rest(unit);
            }
            else if (isBlocked(id, unit))
            {
                paths.request(id, unit.ask());
            }
        }
        else if (building.getStage() == Building.SITE && chore.advance(stepSeconds) >= HAMMER)
        {
            chore.countStroke(HAMMER);
            sites.work(chore.getTarget(), HAMMER);
        }
        return mind;
    }

    /**
     * Tells whether an object is a building planned or a site.
     *
     * @param id The object.
     * @return {@code true} if a building not complete and not removed.
     */
    boolean isSite(long id)
    {
        final boolean building = id != Chore.NO_TARGET && board.isBuilding(id);
        final int stage = building ? board.getBuilding(id).getStage() : Building.GONE;
        return stage == Building.PLANNED || stage == Building.SITE;
    }

    /**
     * Stops a worker: it waits where it is, no action shown.
     *
     * @param unit The worker.
     * @return {@link Mind#IDLE}.
     */
    private static Mind rest(Unit unit)
    {
        unit.stop();
        unit.getChore().stand();
        return Mind.IDLE;
    }

    /**
     * Asks for the path of a worker to the cells beside an area.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param area The area.
     */
    private void approach(long id, Unit unit, GoalArea area)
    {
        final double x = area.x() + area.width() * HALF;
        final double y = area.y() + area.height() * HALF;
        paths.request(id, unit.approach(area, x, y));
    }

    /**
     * Asks for the path of a worker to the cells beside a tree.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param cell The cell of the tree.
     */
    private void approachTree(long id, Unit unit, int cell)
    {
        approach(id, unit, ground.getBeside(cell % ground.getWidth(), cell / ground.getWidth()));
    }

    /**
     * Gives a worker the route written in the points, or stops it on its goal cell.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param count The number of points of the route.
     */
    private void follow(long id, Unit unit, int count)
    {
        unit.stop();
        if (count > 0)
        {
            unit.follow(points, count, ground.getRevision());
            board.getSteerer(id).setPathIndex(0);
        }
    }

    /**
     * Tells whether a point is beside a footprint: outside its rectangle, within the reach of it.
     *
     * @param position The point.
     * @param left The column of the bottom-left cell of the footprint.
     * @param bottom The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @return {@code true} if beside.
     */
    static boolean isBeside(Transformable position, int left, int bottom, int size)
    {
        final double dx = Math.max(0.0, Math.max(left - position.getX(), position.getX() - (left + size)));
        final double dy = Math.max(0.0, Math.max(bottom - position.getY(), position.getY() - (bottom + size)));
        final double distance = Math.hypot(dx, dy);
        return distance > 0.0 && distance <= REACH;
    }

    /**
     * Tells whether a worker stopped away from its goal: no path left, or at the end of its path, or slow near it.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if stuck.
     */
    private boolean isStuck(long id, Unit unit, double stepSeconds)
    {
        boolean stuck = false;
        if (!unit.isWaiting())
        {
            final Transformable position = board.getPosition(id);
            final double distance = Math.hypot(unit.getDestinationX() - position.getX(),
                                               unit.getDestinationY() - position.getY());
            final double speed = Math.hypot(board.getMovable(id).getVelocityX(), board.getMovable(id).getVelocityY());
            final boolean slow = speed < Minds.SLOW && distance <= Minds.NEAR;
            stuck = unit.getCount() == 0 || distance <= Minds.ARRIVED || unit.rest(slow, stepSeconds) >= Minds.CROWDED;
        }
        return stuck;
    }

    /**
     * Tells whether the next cell of the path of a worker became blocked since its path was found.
     *
     * @param id The worker.
     * @param unit Its trait.
     * @return {@code true} if blocked.
     */
    private boolean isBlocked(long id, Unit unit)
    {
        boolean blocked = false;
        if (unit.getCount() > 0 && unit.getRevision() != ground.getRevision())
        {
            final int index = board.getSteerer(id).getPathIndex();
            final double[] path = unit.getPoints();
            blocked = ground.isBlocked((int) Math.floor(path[index * 2]), (int) Math.floor(path[index * 2 + 1]));
        }
        return blocked;
    }
}
