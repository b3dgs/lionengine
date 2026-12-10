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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Track;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.TrackSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The loops of the level in the world of a life (ADR-0312): each loop is a {@link Track} of a full turn to the left,
 * from its bottom going right, held by the standard {@link TrackSystem} in its slot; the fox is its only
 * {@link TrackRider}, with the gravity {@link Tuning#LOOP_GRAVITY} along the track and the grip speed
 * {@link Tuning#LOOP_GRIP}. Running right at its bottom, the fox enters a loop, goes round it upside down when fast
 * enough and leaves it where it entered; slower, it falls off its wall or slides back. The monsters ride no loop: they
 * walk through it on the ground.
 */
final class Loops
{
    /** A full turn, in degrees. */
    private static final double FULL_TURN = 360.0;

    /**
     * Registers the riders in a world and adds the track system to it.
     *
     * @param world The world.
     * @param transformables The positions of the world.
     * @param movables The velocities of the world.
     * @param collidables The boxes of the world.
     * @return The loops, without loop yet.
     */
    static Loops attach(World world,
                        TraitStorage<Transformable> transformables,
                        TraitStorage<Movable> movables,
                        TraitStorage<Collidable> collidables)
    {
        final TraitStorage<TrackRider> riders = world.register(TrackRider.TYPE);
        final TrackSystem tracks = new TrackSystem(world, transformables, movables, collidables, riders);
        world.addSystem(tracks, TrackSystem.SLOT);
        return new Loops(tracks, riders);
    }

    /** The tracks of the loops. */
    private final TrackSystem tracks;
    /** The riders. */
    private final TraitStorage<TrackRider> riders;

    /**
     * Creates the loops.
     *
     * @param tracks The tracks of the loops.
     * @param riders The riders.
     */
    private Loops(TrackSystem tracks, TraitStorage<TrackRider> riders)
    {
        this.tracks = tracks;
        this.riders = riders;
    }

    /**
     * Adds a loop.
     *
     * @param loop The loop of the level.
     */
    void add(Level.Loop loop)
    {
        tracks.addTrack(new Track(loop.x(), loop.y(), 0.0).arc(loop.radius(), FULL_TURN));
    }

    /**
     * Makes an object a rider of the loops, at the next flush.
     *
     * @param id The object.
     */
    void addRider(long id)
    {
        final TrackRider rider = riders.add(id);
        rider.setGravity(Tuning.LOOP_GRAVITY);
        rider.setGripSpeed(Tuning.LOOP_GRIP);
    }

    /**
     * Returns the rider of an object.
     *
     * @param id The object, a rider.
     * @return Its track rider.
     */
    TrackRider getRider(long id)
    {
        return riders.get(id);
    }
}
