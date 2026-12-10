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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Track;

/**
 * Standard system {@code Track}: catches the riders on the tracks added to it, moves them along with the angle of the
 * ground, on walls and ceilings too, and lets them go at the ends of the track or when too slow under a ceiling, as the
 * loop of a platform game does (REQ-STD-022, ADR-0312).
 *
 * <p>
 * The point of an object is the middle of the bottom of its box (ADR-0263): the center of its {@link Transformable}
 * plus the offset of its {@link Collidable}, less half the height of the box. At each step, for each object having a
 * {@link Transformable}, a {@link Movable}, a {@link Collidable} and a {@link TrackRider} and none of the excluded
 * trait types, in the iteration order of its query:
 * </p>
 * <ul>
 * <li>a rider riding nothing is caught by the first track, in the order the tracks were added, that its point meets
 * between its previous position and its position: it <b>enters</b> a track when its point passes the start line
 * forward (behind it at the start of the step, on it or past it after, along the direction of the start), at most the
 * length of its move plus {@value #REACH} meters from the start point; it <b>lands</b> on a track when its point
 * crosses it from its up side ({@link Track#cross(double, double, double, double)}) where the up side faces up (a
 * floor, {@link Track#getDirectionX(double)} positive). Caught, it rides at the distance reached, with the speed of its
 * {@link Movable} along the direction of the start of the track when it entered, of the place crossed when it
 * landed;</li>
 * <li>a rider riding a track first takes the gravity of its {@link TrackRider} along the track,
 * {@code speed += gravity * directionY * stepSeconds}, the speed never beyond the maximum speed of its {@link Movable}
 * either way, then moves on by {@code speed * stepSeconds}. Past the end of the track, it leaves it there, moved on
 * beyond the end along the direction of the end by the distance left; before its start, it leaves it there the same
 * way, going back; at a place whose up side faces down ({@link Track#getDirectionX(double)} negative), with a speed
 * under the grip speed of its {@link TrackRider} either way, it falls off.</li>
 * </ul>
 *
 * <p>
 * Each rider caught, riding or leaving is placed with its point on the track (or beyond its end) and the center of its
 * box half its height away along the up vector of the place, its box upright, and its {@link Movable} given the
 * velocity of the track there: the direction times the speed. A rider changes state once per step: one caught rides
 * from the next step, one that left can be caught from the next step. The grounded flag of a {@link Jumpable} is not
 * written: {@link CollisionSystem} writes it after this system, and a game reads {@link TrackRider#isRiding()}. A rider
 * left at an end on a floor stands on it without moving into it in that step: like any object put on a floor, it is
 * grounded from the next step, once its gravity moves it into the floor.
 * </p>
 *
 * <p>
 * Units: meters, meters per second, meters per second squared, seconds and degrees. The result depends only on the
 * trait values, the tracks and the step, never on rendering or a frontend; the same values and steps give the same
 * positions on every platform ({@code double} arithmetic, correctly rounded, and the directions of {@link Track}).
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT} (ADR-0034), after {@link MovementSystem} ({@value MovementSystem#SLOT}), which moved the rider
 * with the velocity of the track of the last step, so that the track holds the position of its riders, and before
 * {@link CollisionSystem} ({@value CollisionSystem#SLOT}), so that the contacts are found where the track holds them.
 * </p>
 *
 * <p>
 * Preconditions: the storages are the ones {@link World#register(com.b3dgs.lionengine.ecs.TraitType)} returned in the
 * given world; the system is added to that world only, with {@link World#addSystem(GameSystem, int)} and
 * {@link #SLOT}. It creates one query at construction and allocates nothing per step; adding a track may grow its
 * list. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TrackSystem implements GameSystem
{
    /** The slot of the system (ADR-0034). */
    public static final int SLOT = 3100;
    /** The distance from the start point a rider may enter a track at, beyond the length of its move, in meters. */
    public static final double REACH = 1e-6;

    /** Tracks before the first growth. */
    private static final int CAPACITY = 4;

    /** The positions. */
    private final TraitReader<Transformable> transformables;
    /** The velocities. */
    private final TraitReader<Movable> movables;
    /** The boxes. */
    private final TraitReader<Collidable> collidables;
    /** The riders. */
    private final TraitReader<TrackRider> riders;
    /** The riding objects. */
    private final Query query;
    /** The tracks, in the order they were added. */
    private Track[] tracks = new Track[CAPACITY];
    /** Number of tracks. */
    private int count;

    /**
     * Creates the system, without excluded trait type and without track.
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param riders The storage of {@link TrackRider#TYPE} in the world.
     * @throws IllegalArgumentException If an argument is {@code null} or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public TrackSystem(World world,
                       TraitStorage<Transformable> transformables,
                       TraitStorage<Movable> movables,
                       TraitStorage<Collidable> collidables,
                       TraitStorage<TrackRider> riders)
    {
        this(world, transformables, movables, collidables, riders, MovementSystem.NO_EXCLUDED);
    }

    /**
     * Creates the system without track, skipping the objects that carry any of the excluded trait types (REQ-STD-011),
     * for example network proxies (ADR-0038).
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param riders The storage of {@link TrackRider#TYPE} in the world.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the excluded set contains {@code null} or one of
     *             the other storages, or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public TrackSystem(World world,
                       TraitStorage<Transformable> transformables,
                       TraitStorage<Movable> movables,
                       TraitStorage<Collidable> collidables,
                       TraitStorage<TrackRider> riders,
                       TraitStorage<?>[] excluded)
    {
        MovementSystem.check(world, transformables, "Transformable");
        MovementSystem.check(world, movables, "Movable");
        MovementSystem.check(world, collidables, "Collidable");
        MovementSystem.check(world, riders, "TrackRider");
        MovementSystem.checkExcluded(excluded);
        query = world.createQuery(new TraitStorage<?>[]
        {
            transformables, movables, collidables, riders
        }, excluded);
        this.transformables = transformables.createReader(query);
        this.movables = movables.createReader(query);
        this.collidables = collidables.createReader(query);
        this.riders = riders.createReader(query);
    }

    /**
     * Returns a speed within a limit either way.
     *
     * @param speed The speed.
     * @param limit The limit, positive, possibly infinite.
     * @return The speed, within {@code [-limit, limit]}.
     */
    private static double clamp(double speed, double limit)
    {
        return Math.max(-limit, Math.min(limit, speed));
    }

    /**
     * Returns where a point entering a track passes its start line.
     *
     * @param track The track.
     * @param x0 The horizontal coordinate of the point at the start of the step.
     * @param y0 The vertical coordinate of the point at the start of the step.
     * @param x1 The horizontal coordinate of the point.
     * @param y1 The vertical coordinate of the point.
     * @return The distance reached along the track, {@link Track#NO_CROSSING} if the point does not enter it.
     */
    private static double enter(Track track, double x0, double y0, double x1, double y1)
    {
        final double directionX = track.getDirectionX(0.0);
        final double directionY = track.getDirectionY(0.0);
        final double startX = track.getX(0.0);
        final double startY = track.getY(0.0);
        final double before = (x0 - startX) * directionX + (y0 - startY) * directionY;
        final double after = (x1 - startX) * directionX + (y1 - startY) * directionY;
        double distance = Track.NO_CROSSING;
        if (before < 0.0 && after >= 0.0)
        {
            final double fraction = before / (before - after);
            final double moveX = x1 - x0;
            final double moveY = y1 - y0;
            final double side = (y0 + moveY * fraction - startY) * directionX
                                - (x0 + moveX * fraction - startX) * directionY;
            if (Math.abs(side) <= Math.sqrt(moveX * moveX + moveY * moveY) + REACH)
            {
                distance = Math.min(after, track.getLength());
            }
        }
        return distance;
    }

    /**
     * Returns where a point lands on a floor of a track.
     *
     * @param track The track.
     * @param x0 The horizontal coordinate of the point at the start of the step.
     * @param y0 The vertical coordinate of the point at the start of the step.
     * @param x1 The horizontal coordinate of the point.
     * @param y1 The vertical coordinate of the point.
     * @return The distance reached along the track, {@link Track#NO_CROSSING} if the point does not land on it.
     */
    private static double land(Track track, double x0, double y0, double x1, double y1)
    {
        final double distance = track.cross(x0, y0, x1, y1);
        if (distance >= 0.0 && track.getDirectionX(distance) > 0.0)
        {
            return distance;
        }
        return Track.NO_CROSSING;
    }

    /**
     * Adds a track, which the riders can be caught by from the next step.
     *
     * @param track The track, not {@code null}, not added yet; kept, not copied: its pieces must not change once
     *            added.
     * @throws IllegalArgumentException If the track is {@code null} or already added.
     */
    public void addTrack(Track track)
    {
        if (track == null || indexOf(track) >= 0)
        {
            throw new IllegalArgumentException("Track null or already added");
        }
        if (count == tracks.length)
        {
            final Track[] grown = new Track[tracks.length * 2];
            System.arraycopy(tracks, 0, grown, 0, count);
            tracks = grown;
        }
        tracks[count] = track;
        count++;
    }

    /**
     * Removes a track: the riders riding it leave it now, with the velocity of their {@link Movable}.
     *
     * @param track The track, added.
     * @throws IllegalArgumentException If the track is {@code null} or not added.
     */
    public void removeTrack(Track track)
    {
        final int index = indexOf(track);
        if (track == null || index < 0)
        {
            throw new IllegalArgumentException("Track null or not added");
        }
        System.arraycopy(tracks, index + 1, tracks, index, count - index - 1);
        count--;
        tracks[count] = null;
        for (int i = 0; i < query.getCount(); i++)
        {
            final TrackRider rider = riders.get(i);
            if (rider.getTrack() == track)
            {
                rider.leave();
            }
        }
    }

    /**
     * Returns the number of tracks.
     *
     * @return The number of tracks added and not removed.
     */
    public int getTrackCount()
    {
        return count;
    }

    /**
     * Returns the riding objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Movable}, a {@link Collidable}, a
     *         {@link TrackRider} and no excluded trait.
     */
    public Query getQuery()
    {
        return query;
    }

    /**
     * Catches the free riders, moves the others along their track and lets them go.
     *
     * @param stepSeconds The constant step, in seconds, positive and finite (ADR-0017).
     */
    @Override
    public void update(double stepSeconds)
    {
        final int riding = query.getCount();
        for (int i = 0; i < riding; i++)
        {
            final TrackRider rider = riders.get(i);
            if (rider.isRiding())
            {
                move(i, rider, stepSeconds);
            }
            else
            {
                catchRider(i, rider);
            }
        }
    }

    /**
     * Returns the index of a track.
     *
     * @param track The track.
     * @return The index, {@code -1} if not added.
     */
    private int indexOf(Track track)
    {
        int index = -1;
        for (int i = 0; i < count && index < 0; i++)
        {
            if (tracks[i] == track)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Moves a rider along its track, and lets it go at an end or when it falls off.
     *
     * @param index The index of the rider in the query.
     * @param rider The rider, riding.
     * @param stepSeconds The step, in seconds.
     */
    private void move(int index, TrackRider rider, double stepSeconds)
    {
        final Track track = rider.getTrack();
        final double pull = rider.getGravity() * track.getDirectionY(rider.getDistance()) * stepSeconds;
        final double speed = clamp(rider.getSpeed() + pull, movables.get(index).getMaxSpeed());
        final double distance = rider.getDistance() + speed * stepSeconds;
        final double length = track.getLength();
        if (distance > length)
        {
            place(index, track, length, distance - length, speed);
            rider.leave();
        }
        else if (distance < 0.0)
        {
            place(index, track, 0.0, distance, speed);
            rider.leave();
        }
        else
        {
            place(index, track, distance, 0.0, speed);
            if (track.getDirectionX(distance) < 0.0 && Math.abs(speed) < rider.getGripSpeed())
            {
                rider.leave();
            }
            else
            {
                rider.ride(track, distance, speed);
            }
        }
    }

    /**
     * Catches a free rider on the first track its point enters or lands on during the step.
     *
     * @param index The index of the rider in the query.
     * @param rider The rider, riding nothing.
     */
    private void catchRider(int index, TrackRider rider)
    {
        final Transformable transformable = transformables.get(index);
        final Collidable collidable = collidables.get(index);
        final double offsetX = collidable.getOffsetX();
        final double offsetY = collidable.getOffsetY() - collidable.getHeight() / 2.0;
        final double x0 = transformable.getPreviousX() + offsetX;
        final double y0 = transformable.getPreviousY() + offsetY;
        final double x1 = transformable.getX() + offsetX;
        final double y1 = transformable.getY() + offsetY;
        for (int i = 0; i < count && !rider.isRiding(); i++)
        {
            final Track track = tracks[i];
            final double entered = enter(track, x0, y0, x1, y1);
            final double distance = entered >= 0.0 ? entered : land(track, x0, y0, x1, y1);
            if (distance >= 0.0)
            {
                final double along = entered >= 0.0 ? 0.0 : distance;
                final Movable movable = movables.get(index);
                final double velocity = movable.getVelocityX() * track.getDirectionX(along)
                                        + movable.getVelocityY() * track.getDirectionY(along);
                final double speed = clamp(velocity, movable.getMaxSpeed());
                place(index, track, distance, 0.0, speed);
                rider.ride(track, distance, speed);
            }
        }
    }

    /**
     * Places a rider on a track, its box upright with its point on the place and its center along the up vector, and
     * gives it the velocity of the track there.
     *
     * @param index The index of the rider in the query.
     * @param track The track.
     * @param distance The distance of the place along the track.
     * @param beyond The distance beyond the place along its direction, {@code 0} on the track.
     * @param speed The speed along the track.
     */
    private void place(int index, Track track, double distance, double beyond, double speed)
    {
        final Collidable collidable = collidables.get(index);
        final double half = collidable.getHeight() / 2.0;
        final double directionX = track.getDirectionX(distance);
        final double directionY = track.getDirectionY(distance);
        final double x = track.getX(distance) + directionX * beyond - directionY * half - collidable.getOffsetX();
        final double y = track.getY(distance) + directionY * beyond + directionX * half - collidable.getOffsetY();
        transformables.get(index).setPosition(x, y);
        movables.get(index).setVelocity(directionX * speed, directionY * speed);
    }
}
