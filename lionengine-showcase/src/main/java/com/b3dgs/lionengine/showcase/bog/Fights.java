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
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The minds of the units in a fight (ADR-0272, "Combat"; ADR-0286): the targets they choose, how they reach them and
 * when they give up; the attacks themselves run in the combat ({@link Combat}).
 *
 * <p>
 * A soldier that rests, or a unit that lost its target, takes the nearest enemy it sees within its sight: units
 * before buildings, ties by the object id; a worker fights only the target an order gave it or the unit that hurt it.
 * A unit within its range of its target stops, faces it and attacks; else it walks to it: straight when nearer than
 * {@value #DIRECT} m, else along a path asked again when the target moved {@value #MOVED} m (at most every
 * {@value #PATIENCE} s), to the cells beside a building. A close combat unit holds its own post around its target
 * ({@link Posts}), so that a group spreads around its target instead of stacking in its middle. Ordered to attack, it
 * walks to its post, round a target unit, and attacks once within its range and at its post, or with no other unit of
 * the target near it, or held at rest off it for {@value #PATIENCE} s. On a target it chose itself (a look, an answer,
 * an attack-move), it walks straight to its post and attacks as soon as it is within its range on the way; when it has
 * no first post and the first posts of its target are all held by others, it turns at its next look to the nearest
 * enemy it sees with a first post left, and a close combat unit looking for a target prefers such an enemy (ADR-0308).
 * A target the unit chose itself is chased up to {@value #CHASE} times its sight from where the chase started, then
 * the unit goes back there; an attack-move goes on to its point once its fight is over, and rests there.
 * </p>
 */
final class Fights
{
    /** Distance under which a unit walks straight at its target, in meters. */
    static final double DIRECT = 3.0;
    /** How far the target moves before a path is asked again, in meters. */
    static final double MOVED = 1.5;
    /** Least time between two paths asked toward a target, in seconds. */
    static final double PATIENCE = 0.5;
    /** How far a unit chases a target it chose, in times its sight. */
    static final int CHASE = 2;
    /** The middle of a footprint. */
    private static final double HALF = 0.5;

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The paths. */
    private final Paths paths;
    /** The sight of the sides. */
    private final Sight sight;
    /** The posts around the targets. */
    private final Posts posts;
    /** The point of a straight walk. */
    private final double[] point = new double[2];

    /**
     * Returns the fights of a match.
     *
     * @param realm The state of the match.
     * @param paths The paths.
     * @return The fights.
     */
    static Fights create(Realm realm, Paths paths)
    {
        return new Fights(realm, paths);
    }

    /**
     * Creates the fights of a match.
     *
     * @param realm The state of the match.
     * @param paths The paths.
     */
    Fights(Realm realm, Paths paths)
    {
        this.paths = paths;
        board = realm.getBoard();
        ground = realm.getGround();
        sight = realm.getSight();
        posts = new Posts(board, ground);
    }

    /**
     * Notes in the passability the cells of the posts the units alive took around the buildings, for the paths of
     * this step.
     */
    void markPosts()
    {
        ground.clearPosts();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Fight fight = board.getUnit(units.getId(i)).getFight();
            final long target = fight.getTarget();
            final boolean building = target != Fight.NONE && !board.isUnit(target) && Combat.isTarget(board, target);
            if (building && fight.getPost() != Posts.NONE && !board.getUnit(units.getId(i)).isDead())
            {
                posts.locate(target, fight.getPost(), point);
                ground.takePost(point[0], point[1]);
            }
        }
    }

    /**
     * Looks for a target for a soldier at rest.
     *
     * @param id The soldier.
     * @param unit Its trait.
     * @return {@link Mind#ATTACK} when it found one, else {@link Mind#IDLE}.
     */
    Mind look(long id, Unit unit)
    {
        final long found = nearest(id, unit);
        Mind mind = Mind.IDLE;
        if (found != Fight.NONE)
        {
            final Transformable position = board.getPosition(id);
            unit.getFight().engage(found, position.getX(), position.getY());
            mind = Mind.ATTACK;
        }
        return mind;
    }

    /**
     * Runs a step of a unit in a fight: nothing while an attack runs; else it checks its target, attacks it when
     * within range or walks to it, or looks for another one.
     *
     * @param minds The minds, for the arrival.
     * @param id The unit.
     * @param scan Whether it may look for a target at this step.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    Mind attack(Minds minds, long id, boolean scan, double stepSeconds)
    {
        final Unit unit = board.getUnit(id);
        final Fight fight = unit.getFight();
        Mind mind = Mind.ATTACK;
        if (!fight.isStriking())
        {
            boolean lost = false;
            if (fight.getTarget() != Fight.NONE && !isEnemy(id, unit, fight.getTarget()))
            {
                fight.drop();
                lost = true;
            }
            if (fight.getTarget() == Fight.NONE)
            {
                mind = seek(minds, id, lost || scan, stepSeconds);
            }
            else
            {
                mind = pursue(id, unit, scan, stepSeconds);
            }
        }
        return mind;
    }

    /**
     * Tells whether a unit waits for a first post around a target it chose itself: a close combat soldier, or a unit on
     * an attack-move, with no first post.
     *
     * @param unit The unit.
     * @return {@code true} if waiting.
     */
    private boolean isWaiting(Unit unit)
    {
        final Fight fight = unit.getFight();
        final boolean chooses = !fight.isOrdered() && (fight.isAdvancing() || !unit.getKind().isWorker());
        final int post = fight.getPost();
        return chooses
               && !unit.getKind().isDistant()
               && (post == Posts.NONE || post >= Posts.countInner(board, fight.getTarget()));
    }

    /**
     * Turns a unit waiting for a first post to another target it sees when the first posts of its target are all held
     * by others: the nearest enemy with a first post left, if one.
     *
     * @param id The unit.
     * @param unit Its trait.
     */
    private void retarget(long id, Unit unit)
    {
        final Fight fight = unit.getFight();
        final long target = fight.getTarget();
        if (posts.isFull(id, target))
        {
            final long found = nearest(id, unit);
            if (found != Fight.NONE && found != target && !posts.isFull(id, found))
            {
                fight.retarget(found);
            }
        }
    }

    /**
     * Looks for a target for a unit without one: a soldier or a unit on an attack-move takes the nearest enemy; else
     * an attack-move goes on to its point, and a unit rests.
     *
     * @param minds The minds, for the arrival.
     * @param id The unit.
     * @param scan Whether it may look for a target at this step.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind seek(Minds minds, long id, boolean scan, double stepSeconds)
    {
        final Unit unit = board.getUnit(id);
        final Fight fight = unit.getFight();
        final boolean looks = scan && (fight.isAdvancing() || !unit.getKind().isWorker());
        final long found = looks ? nearest(id, unit) : Fight.NONE;
        final Mind mind;
        if (found != Fight.NONE)
        {
            final Transformable position = board.getPosition(id);
            fight.engage(found, position.getX(), position.getY());
            mind = Mind.ATTACK;
        }
        else if (fight.isAdvancing())
        {
            mind = march(minds, id, unit, stepSeconds);
        }
        else
        {
            unit.stop();
            mind = Mind.IDLE;
        }
        return mind;
    }

    /**
     * Walks a unit on an attack-move to its point; it rests once arrived.
     *
     * @param minds The minds, for the arrival.
     * @param id The unit.
     * @param unit Its trait.
     * @param stepSeconds The step, in seconds.
     * @return {@link Mind#ATTACK}, or {@link Mind#IDLE} once arrived.
     */
    private Mind march(Minds minds, long id, Unit unit, double stepSeconds)
    {
        final Fight fight = unit.getFight();
        final Transformable position = board.getPosition(id);
        final double away = Math.hypot(fight.getPointX() - position.getX(), fight.getPointY() - position.getY());
        final Mind mind;
        if (unit.isWaiting())
        {
            mind = Mind.ATTACK;
        }
        else if (away <= Minds.ARRIVED)
        {
            mind = arrive(unit);
        }
        else if (!fight.isMarching())
        {
            fight.march();
            paths.request(id, unit.moveTo(fight.getPointX(), fight.getPointY(), true));
            mind = Mind.ATTACK;
        }
        else if (unit.getCount() == 0 || minds.hasArrived(stepSeconds))
        {
            mind = arrive(unit);
        }
        else
        {
            minds.check();
            mind = Mind.ATTACK;
        }
        return mind;
    }

    /**
     * Ends the attack-move of a unit: it rests.
     *
     * @param unit The unit.
     * @return {@link Mind#IDLE}.
     */
    private static Mind arrive(Unit unit)
    {
        unit.getFight().arrive();
        unit.stop();
        return Mind.IDLE;
    }

    /**
     * Attacks the target of a unit when within its range, else walks to it, or gives up a chase too long; a unit
     * waiting for a first post around a target it chose may first turn to another one.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param scan Whether it may look for another target at this step.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    private Mind pursue(long id, Unit unit, boolean scan, double stepSeconds)
    {
        if (scan && isWaiting(unit))
        {
            retarget(id, unit);
        }
        final Fight fight = unit.getFight();
        final long target = fight.getTarget();
        final Transformable position = board.getPosition(id);
        final double x = position.getX();
        final double y = position.getY();
        final double chase = Math.hypot(x - fight.getFromX(), y - fight.getFromY());
        Mind mind = Mind.ATTACK;
        final boolean held = !unit.getKind().isDistant();
        final int post = held ? posts.keep(id, unit, target) : Posts.NONE;
        if (Combat.distance(board, x, y, target) <= unit.getKind().getRange()
            && isSettled(id, unit, target, post, stepSeconds))
        {
            unit.stop();
            face(unit, x, y, target);
            fight.strike();
        }
        else if (!fight.isOrdered() && chase > CHASE * unit.getKind().getSight())
        {
            fight.drop();
            if (!fight.isAdvancing())
            {
                paths.request(id, unit.moveTo(fight.getFromX(), fight.getFromY(), true));
                mind = Mind.MOVE;
            }
        }
        else
        {
            approach(id, unit, target, post, stepSeconds);
        }
        return mind;
    }

    /**
     * Tells whether a unit within its range of its target may attack where it stands: a unit without a post or on a
     * target it chose itself, a unit within {@value Minds#ARRIVED} m of its post, a unit that no other unit fighting
     * the target stands within {@value Steer#SEPARATION_RADIUS} m of (alone, it attacks at once), or a unit held off
     * its post under {@value Steer#WALK} m/s for {@value #PATIENCE} s (its post cannot be reached).
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param target The target.
     * @param post The post of the unit, {@link Posts#NONE} if none.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if it attacks.
     */
    private boolean isSettled(long id, Unit unit, long target, int post, double stepSeconds)
    {
        final Fight fight = unit.getFight();
        boolean settled = post == Posts.NONE || !fight.isOrdered();
        if (!settled)
        {
            posts.locate(target, post, point);
            final Transformable position = board.getPosition(id);
            final Movable movable = board.getMovable(id);
            final boolean slow = Math.hypot(movable.getVelocityX(), movable.getVelocityY()) < Steer.WALK;
            settled = Math.hypot(point[0] - position.getX(), point[1] - position.getY()) <= Minds.ARRIVED
                      || !posts.isCrowded(id, target)
                      || fight.hold(slow ? stepSeconds : 0.0) >= PATIENCE;
        }
        if (settled)
        {
            fight.hold(0.0);
        }
        return settled;
    }

    /**
     * Turns a unit toward its target.
     *
     * @param unit The unit.
     * @param x Its horizontal coordinate, in meters.
     * @param y Its vertical coordinate, in meters.
     * @param target The target.
     */
    private void face(Unit unit, double x, double y, long target)
    {
        final double toX;
        final double toY;
        if (board.isUnit(target))
        {
            toX = board.getPosition(target).getX();
            toY = board.getPosition(target).getY();
        }
        else
        {
            final Building building = board.getBuilding(target);
            final double half = building.getKind().getSize() * HALF;
            toX = building.getCellX() + half;
            toY = building.getCellY() + half;
        }
        if (Math.hypot(toX - x, toY - y) > 0.0)
        {
            unit.face(Facing.of(toX - x, toY - y));
        }
    }

    /**
     * Walks a unit toward its target: straight when near a unit, else along a path asked again when the target moved;
     * to the cells beside a building; to its post when it has one (asked again when its post changed).
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param target The target.
     * @param post The post of the unit, {@link Posts#NONE} if none.
     * @param stepSeconds The step, in seconds.
     */
    private void approach(long id, Unit unit, long target, int post, double stepSeconds)
    {
        final Fight fight = unit.getFight();
        final double waited = fight.wait(stepSeconds);
        final boolean idle = unit.getCount() == 0 && !unit.isWaiting();
        if (board.isUnit(target))
        {
            approachUnit(id, unit, target, post, waited >= PATIENCE);
        }
        else if (post != Posts.NONE)
        {
            posts.locate(target, post, point);
            final boolean moved = Double.compare(point[0], fight.getAimX()) != 0
                                  || Double.compare(point[1], fight.getAimY()) != 0;
            if (moved || idle && waited >= PATIENCE)
            {
                fight.aim(point[0], point[1]);
                paths.request(id, unit.moveTo(point[0], point[1], true));
            }
        }
        else if (idle && waited >= PATIENCE)
        {
            final Building building = board.getBuilding(target);
            final double half = building.getKind().getSize() * HALF;
            fight.aim(building.getCellX() + half, building.getCellY() + half);
            paths.request(id, unit.approach(building.getArea(), fight.getAimX(), fight.getAimY()));
        }
    }

    /**
     * Walks a unit toward a target unit when near: to its post, round the target when ordered to attack and straight
     * on a target it chose itself, or to the target without one; else along a path asked again when the target moved.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param target The target unit.
     * @param post The post of the unit, {@link Posts#NONE} if none.
     * @param ready {@code true} if the unit waited enough since the last path.
     */
    private void approachUnit(long id, Unit unit, long target, int post, boolean ready)
    {
        final Fight fight = unit.getFight();
        final Transformable position = board.getPosition(id);
        final Transformable aimed = board.getPosition(target);
        final double tx = aimed.getX();
        final double ty = aimed.getY();
        final boolean idle = unit.getCount() == 0 && !unit.isWaiting();
        final boolean moved = Math.hypot(tx - fight.getAimX(), ty - fight.getAimY()) > MOVED;
        if (Math.hypot(tx - position.getX(), ty - position.getY()) < DIRECT)
        {
            point[0] = tx;
            point[1] = ty;
            if (post != Posts.NONE && fight.isOrdered())
            {
                posts.toward(target, post, position.getX(), position.getY(), point);
            }
            else if (post != Posts.NONE)
            {
                posts.locate(target, post, point);
            }
            unit.follow(point, 1, ground.getRevision());
            board.getSteerer(id).setPathIndex(0);
        }
        else if (idle || ready && moved)
        {
            fight.aim(tx, ty);
            paths.request(id, unit.moveTo(tx, ty, true));
        }
    }

    /**
     * Tells whether a target is still an enemy the unit may fight: a unit alive of another side that its side sees or
     * that is within its sight, or a building standing of another side that its side knows.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param target The target.
     * @return {@code true} if it may fight it.
     */
    private boolean isEnemy(long id, Unit unit, long target)
    {
        boolean enemy = Combat.isTarget(board, target) && Combat.getSide(board, target) != unit.getSide();
        if (enemy && board.isUnit(target))
        {
            final Transformable aimed = board.getPosition(target);
            final Transformable position = board.getPosition(id);
            final double away = Math.hypot(aimed.getX() - position.getX(), aimed.getY() - position.getY());
            enemy = away <= unit.getKind().getSight() || sight.sees(unit.getSide(), aimed.getX(), aimed.getY());
        }
        else if (enemy)
        {
            enemy = sight.knows(unit.getSide(), board.getBuilding(target));
        }
        return enemy;
    }

    /**
     * Returns the nearest enemy a unit sees within its sight: units before buildings, for a close combat unit the units
     * with a first post left before the others ({@link Posts#isFull(long, long)}), ties by the object id.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @return The enemy, {@link Fight#NONE} if none.
     */
    private long nearest(long id, Unit unit)
    {
        final Transformable position = board.getPosition(id);
        final double reach = unit.getKind().getSight();
        final boolean close = !unit.getKind().isDistant();
        long found = Fight.NONE;
        double best = Double.POSITIVE_INFINITY;
        boolean full = true;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long other = units.getId(i);
            final Unit enemy = board.getUnit(other);
            final Transformable place = board.getPosition(other);
            final double away = Math.hypot(place.getX() - position.getX(), place.getY() - position.getY());
            if (enemy.getSide() != unit.getSide() && away <= reach && isSeen(unit.getSide(), enemy, place))
            {
                final boolean nearer = isBetter(away, other, best, found);
                final boolean crowded = (nearer || full) && close && posts.isFull(id, other);
                if (isPreferred(nearer, crowded, full))
                {
                    found = other;
                    best = away;
                    full = crowded;
                }
            }
        }
        if (found == Fight.NONE)
        {
            found = nearestBuilding(unit, position, reach);
        }
        return found;
    }

    /**
     * Tells whether a unit of another side can be seen and fought.
     *
     * @param side The side looking.
     * @param enemy The unit of another side.
     * @param place Its position.
     * @return {@code true} if alive, outside a mine and seen.
     */
    private boolean isSeen(int side, Unit enemy, Transformable place)
    {
        return !enemy.isDead() && !enemy.getChore().isHidden() && sight.sees(side, place.getX(), place.getY());
    }

    /**
     * Tells whether a candidate is preferred to the best one: one with a first post left before one without, then the
     * nearer.
     *
     * @param nearer Whether the candidate is nearer than the best one.
     * @param crowded Whether the first posts of the candidate are all held by others.
     * @param full Whether the first posts of the best one are all held by others, {@code true} if none yet.
     * @return {@code true} if preferred.
     */
    private static boolean isPreferred(boolean nearer, boolean crowded, boolean full)
    {
        final boolean preferred;
        if (nearer)
        {
            preferred = !crowded || full;
        }
        else
        {
            preferred = full && !crowded;
        }
        return preferred;
    }

    /**
     * Tells whether a candidate is nearer than the best one, ties by the lower id.
     *
     * @param away The distance of the candidate.
     * @param id The candidate.
     * @param best The distance of the best one.
     * @param found The best one, {@link Fight#NONE} if none.
     * @return {@code true} if better.
     */
    private static boolean isBetter(double away, long id, double best, long found)
    {
        return away < best || Double.compare(away, best) == 0 && id < found;
    }

    /**
     * Returns the nearest building of another side a unit knows within its sight, ties by the object id.
     *
     * @param unit The unit.
     * @param position Its position.
     * @param reach Its sight, in meters.
     * @return The building, {@link Fight#NONE} if none.
     */
    private long nearestBuilding(Unit unit, Transformable position, double reach)
    {
        long found = Fight.NONE;
        double best = Double.POSITIVE_INFINITY;
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final long other = buildings.getId(i);
            final Building building = board.getBuilding(other);
            final double away = Combat.distance(position.getX(), position.getY(), building);
            final boolean enemy = building.getSide() != unit.getSide() && building.isStanding();
            if (enemy && away <= reach && isBetter(away, other, best, found)
                && sight.knows(unit.getSide(), building))
            {
                found = other;
                best = away;
            }
        }
        return found;
    }
}
