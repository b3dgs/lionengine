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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The posts of the close combat units around their target, so that a group spreads around it instead of walking into
 * its middle and stacking (owner's report "buggy collision on group attack too close to target"): each close combat
 * unit fighting, ordered to attack or on a target it chose itself (ADR-0308), holds one post that no other unit of the
 * same target holds.
 *
 * <p>
 * Around a unit: {@value #INNER_POSTS} posts {@value #INNER} m from its middle, one every
 * {@code 360 / }{@value #INNER_POSTS} degrees from the east (within the range of {@code 0.9} m of the close combat
 * units, out of the separation radius of {@value Steer#SEPARATION_RADIUS} m of the target, so that they do not push
 * it away, and apart by more than it), then {@value #OUTER_POSTS} posts {@value #OUTER} m from its middle, between
 * them, where the units beyond the first ones wait for a free post. Around a building: the middles of the cells
 * beside its sides (within the range), then of the cells at its corners (left free for the units walking round it,
 * taken when the others are) and of the cells one further, where the others wait. A post in a blocked cell is not
 * taken. A unit takes the open post nearest it among the first ones, else among the others: a post is open when
 * free, or when the unit on its way to it is farther from it by more than {@value #MARGIN} m (the nearer units take
 * the nearer posts, so that the others walk round them instead of through them). A unit keeps its post while it stays
 * open and of the rank of the best one, and leaves a waiting post as soon as one of the first ones is open. The posts
 * are chosen in the order of the units in the minds, with no randomness, so that two runs choose the same ones.
 * </p>
 */
final class Posts
{
    /** No post. */
    static final int NONE = -1;
    /** Distance of the first posts around a unit, in meters. */
    static final double INNER = 0.8;
    /** Number of the first posts around a unit. */
    static final int INNER_POSTS = 5;
    /** Distance of the waiting posts around a unit, in meters. */
    static final double OUTER = 1.6;
    /** Number of the waiting posts around a unit. */
    static final int OUTER_POSTS = 12;
    /** How much nearer a unit must be to a post than the unit on its way to it to take it, in meters. */
    static final double MARGIN = 0.5;
    /** Largest turn round a target unit walked straight to a post, in degrees: farther, a unit walks round it. */
    static final double AROUND = 60.0;
    /** Most posts around a target. */
    private static final int MOST = 64;
    /** A free post. */
    private static final double FREE = -1.0;
    /** The middle of a cell. */
    private static final double HALF = 0.5;
    /** Number of the sides of a ring of cells. */
    private static final int SIDES = 4;
    /** A full turn, in radians. */
    private static final double TURN = 2.0 * Math.PI;
    /** The largest turn walked straight, in radians. */
    private static final double STRAIGHT = Math.toRadians(AROUND);

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The point of a post. */
    private final double[] point = new double[2];
    /** By post: {@link #FREE}, the distance of the unit on its way to it, or infinite when its unit holds it. */
    private final double[] holders = new double[MOST];

    /**
     * Creates the posts.
     *
     * @param board The objects.
     * @param ground The passability.
     */
    Posts(Board board, Ground ground)
    {
        this.board = board;
        this.ground = ground;
    }

    /**
     * Returns the number of posts around a target.
     *
     * @param board The objects.
     * @param target The target, a unit or a building.
     * @return The number of posts, at most {@code 64}.
     */
    static int count(Board board, long target)
    {
        final int count;
        if (board.isUnit(target))
        {
            count = INNER_POSTS + OUTER_POSTS;
        }
        else
        {
            final int size = board.getBuilding(target).getKind().getSize();
            count = ring(size, 1) + ring(size, 2);
        }
        return count;
    }

    /**
     * Returns the number of posts of the first ones around a target.
     *
     * @param board The objects.
     * @param target The target, a unit or a building.
     * @return The number of the first posts.
     */
    static int countInner(Board board, long target)
    {
        final int count;
        if (board.isUnit(target))
        {
            count = INNER_POSTS;
        }
        else
        {
            count = SIDES * board.getBuilding(target).getKind().getSize();
        }
        return count;
    }

    /**
     * Returns the number of cells of a ring around a footprint.
     *
     * @param size The side of the footprint, in cells.
     * @param ring The ring, {@code 1} for the cells beside it.
     * @return The number of cells.
     */
    private static int ring(int size, int ring)
    {
        return SIDES * (size + 2 * ring - 1);
    }

    /**
     * Keeps the post of a unit fighting at close range: its post if it stays free and among the best ones, else the
     * free post nearest it, the first ones before the waiting ones.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param target Its target, a unit or a building.
     * @return The post kept, {@link #NONE} if none is free.
     */
    int keep(long id, Unit unit, long target)
    {
        final int inner = countInner(board, target);
        final int count = count(board, target);
        hold(id, target, count);
        final Transformable position = board.getPosition(id);
        final int best = search(position, target, inner, count);
        final int current = unit.getFight().getPost();
        final boolean same = best != NONE
                             && current != NONE
                             && current < count
                             && rank(current, inner) == rank(best, inner);
        final int kept;
        if (same && isOpen(position, target, current))
        {
            kept = current;
        }
        else
        {
            kept = best;
        }
        unit.getFight().take(kept);
        return kept;
    }

    /**
     * Returns the rank of a post: the first ones before the waiting ones.
     *
     * @param post The post.
     * @param inner The number of the first posts.
     * @return {@code 0} for a first post, {@code 1} for a waiting one.
     */
    private static int rank(int post, int inner)
    {
        return post < inner ? 0 : 1;
    }

    /**
     * Returns the best open post for a position: the first ones before the waiting ones, then the nearest, ties by
     * the lower post.
     *
     * @param position The position.
     * @param target The target.
     * @param inner The number of the first posts.
     * @param count The number of posts.
     * @return The post, {@link #NONE} if none is open.
     */
    private int search(Transformable position, long target, int inner, int count)
    {
        int best = NONE;
        int rank = 2;
        double nearest = Double.POSITIVE_INFINITY;
        for (int post = 0; post < count; post++)
        {
            final int order = rank(post, inner);
            if (isOpen(position, target, post))
            {
                final double away = Math.hypot(point[0] - position.getX(), point[1] - position.getY());
                if (order < rank || order == rank && away < nearest)
                {
                    best = post;
                    rank = order;
                    nearest = away;
                }
            }
        }
        return best;
    }

    /**
     * Tells whether a post may be taken from a position: in a free cell, and free or on the way of a unit farther
     * from it by more than {@value #MARGIN} m. Its point is left in {@link #point}.
     *
     * @param position The position.
     * @param target The target.
     * @param post The post.
     * @return {@code true} if open.
     */
    private boolean isOpen(Transformable position, long target, int post)
    {
        boolean open = locate(target, post, point);
        if (open && Double.compare(holders[post], FREE) != 0)
        {
            final double away = Math.hypot(point[0] - position.getX(), point[1] - position.getY());
            open = !Double.isInfinite(holders[post]) && away + MARGIN < holders[post];
        }
        return open;
    }

    /**
     * Writes the point a unit walks to on its way to its post: the post, or round a target unit when the post is more
     * than {@value #AROUND} degrees round it from the unit, a point {@value #OUTER} m from the target and
     * {@value #AROUND} degrees round toward the post, so that the unit walks round the target and the units at their
     * posts instead of through them.
     *
     * @param target The target, a unit or a building.
     * @param post The post.
     * @param x The horizontal coordinate of the unit, in meters.
     * @param y The vertical coordinate of the unit, in meters.
     * @param point The point, {@code x, y}, in meters.
     */
    void toward(long target, int post, double x, double y, double[] point)
    {
        locate(target, post, point);
        if (board.isUnit(target))
        {
            final Transformable middle = board.getPosition(target);
            final double from = Math.atan2(y - middle.getY(), x - middle.getX());
            double turn = Math.atan2(point[1] - middle.getY(), point[0] - middle.getX()) - from;
            if (turn > Math.PI)
            {
                turn -= TURN;
            }
            else if (turn <= -Math.PI)
            {
                turn += TURN;
            }
            if (Math.abs(turn) > STRAIGHT)
            {
                final double angle = from + Math.copySign(STRAIGHT, turn);
                point[0] = middle.getX() + OUTER * Math.cos(angle);
                point[1] = middle.getY() + OUTER * Math.sin(angle);
            }
        }
    }

    /**
     * Writes the point of a post.
     *
     * @param target The target, a unit or a building.
     * @param post The post.
     * @param point The point, {@code x, y}, in meters.
     * @return {@code true} if the post is in a free cell, {@code false} if blocked (the point is written all the same).
     */
    boolean locate(long target, int post, double[] point)
    {
        if (board.isUnit(target))
        {
            final Transformable middle = board.getPosition(target);
            final double radius;
            final double angle;
            if (post < INNER_POSTS)
            {
                radius = INNER;
                angle = post * TURN / INNER_POSTS;
            }
            else
            {
                radius = OUTER;
                angle = (post - INNER_POSTS + HALF) * TURN / OUTER_POSTS;
            }
            point[0] = middle.getX() + radius * Math.cos(angle);
            point[1] = middle.getY() + radius * Math.sin(angle);
        }
        else
        {
            locateCell(board.getBuilding(target), post, point);
        }
        return ground.isPassable((int) Math.floor(point[0]), (int) Math.floor(point[1]));
    }

    /**
     * Writes the middle of the cell of a post around a building: first the cells beside its sides, then the cells at
     * its corners, then the cells one further; each counter-clockwise from the bottom-left one.
     *
     * @param building The building.
     * @param post The post.
     * @param point The point, {@code x, y}, in meters.
     */
    private static void locateCell(Building building, int post, double[] point)
    {
        final int size = building.getKind().getSize();
        final int beside = SIDES * size;
        final int inner = ring(size, 1);
        final int ring;
        final int edge;
        final int along;
        if (post < beside)
        {
            ring = 1;
            edge = post / size;
            along = post % size + 1;
        }
        else if (post < inner)
        {
            ring = 1;
            edge = post - beside;
            along = 0;
        }
        else
        {
            ring = 2;
            edge = (post - inner) / (size + 2 * ring - 1);
            along = (post - inner) % (size + 2 * ring - 1);
        }
        final int side = size + 2 * ring - 1;
        final int dx = switch (edge)
        {
            case 0 -> along;
            case 1 -> side;
            case 2 -> side - along;
            default -> 0;
        };
        final int dy = switch (edge)
        {
            case 0 -> 0;
            case 1 -> along;
            case 2 -> side;
            default -> side - along;
        };
        point[0] = building.getCellX() - ring + dx + HALF;
        point[1] = building.getCellY() - ring + dy + HALF;
    }

    /**
     * Tells whether the other close combat units alive fighting a target are as many as its first posts, so that a
     * unit choosing its own target takes another one instead of waiting for a post.
     *
     * @param id The unit asking, not counted.
     * @param target The target, a unit or a building.
     * @return {@code true} if full.
     */
    boolean isFull(long id, long target)
    {
        final int inner = countInner(board, target);
        int fighters = 0;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount() && fighters < inner; i++)
        {
            final long other = units.getId(i);
            final Unit unit = board.getUnit(other);
            if (other != id
                && !unit.isDead()
                && !unit.getKind().isDistant()
                && unit.getFight().getTarget() == target)
            {
                fighters++;
            }
        }
        return fighters >= inner;
    }

    /**
     * Tells whether another unit alive fighting a target stands within {@value Steer#SEPARATION_RADIUS} m of a unit.
     *
     * @param id The unit.
     * @param target The target.
     * @return {@code true} if crowded.
     */
    boolean isCrowded(long id, long target)
    {
        final Transformable position = board.getPosition(id);
        boolean crowded = false;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount() && !crowded; i++)
        {
            final long other = units.getId(i);
            final Unit unit = board.getUnit(other);
            if (other != id && !unit.isDead() && unit.getFight().getTarget() == target)
            {
                final Transformable place = board.getPosition(other);
                crowded = Math.hypot(place.getX() - position.getX(), place.getY() - position.getY())
                          < Steer.SEPARATION_RADIUS;
            }
        }
        return crowded;
    }

    /**
     * Notes the posts of the other units alive fighting a target: the distance to its post of a unit on its way, or
     * infinite for a unit at its post (within {@value Minds#ARRIVED} m) or striking.
     *
     * @param id The unit asking, its post not counted.
     * @param target The target.
     * @param count The number of posts.
     */
    private void hold(long id, long target, int count)
    {
        Arrays.fill(holders, 0, count, FREE);
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long other = units.getId(i);
            final Unit unit = board.getUnit(other);
            final Fight fight = unit.getFight();
            final int post = fight.getPost();
            final boolean rival = other != id && !unit.isDead() && fight.getTarget() == target;
            if (rival && post != NONE && post < count)
            {
                locate(target, post, point);
                final Transformable position = board.getPosition(other);
                double away = Math.hypot(point[0] - position.getX(), point[1] - position.getY());
                if (fight.isStriking() || away <= Minds.ARRIVED)
                {
                    away = Double.POSITIVE_INFINITY;
                }
                holders[post] = claim(holders[post], away);
            }
        }
    }

    /**
     * Returns the hold on a post claimed by one more unit: held when one of its units holds it, else the distance of
     * the nearest unit on its way.
     *
     * @param hold The hold so far, {@link #FREE} if none.
     * @param away The distance of the unit to the post, infinite if it holds it.
     * @return The hold.
     */
    private static double claim(double hold, double away)
    {
        final double claimed;
        if (Double.compare(hold, FREE) == 0)
        {
            claimed = away;
        }
        else if (Double.isInfinite(hold) || Double.isInfinite(away))
        {
            claimed = Double.POSITIVE_INFINITY;
        }
        else
        {
            claimed = Math.min(hold, away);
        }
        return claimed;
    }
}
