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
package com.b3dgs.lionengine.camera;

/**
 * The follow lookup contract: gives the position of the object a {@link Camera} follows, identified by a primitive
 * {@code long} key, or tells that it is absent (REQ-CAM-004, ADR-0010, ADR-0029, ADR-0092).
 *
 * <p>
 * The key is the ECS object ID (ADR-0074), never {@code 0}; the position is the object center in meters, Y up, as the
 * {@code Transformable} position (ADR-0034). {@code camera} does not depend on {@code ecs}: the adapter over a world
 * lives in {@code composition} and in examples, and checks the key with {@code World.isAlive}, so that a stale key of a
 * removed object is reported absent; a fake lives in the {@code camera} test JAR (ADR-0045).
 * </p>
 *
 * <p>
 * Hot path: called by the camera at each step while it follows, so it allocates nothing. The camera provides the
 * position array and keeps it; the lookup writes into it and keeps no reference to it. Called on the runtime thread
 * only, in the update phase, after the world's systems and flush. One abstract method, so a lambda is a lookup.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface FollowLookup
{
    /** Length of the position array: the horizontal coordinate at index {@code 0}, the vertical one at {@code 1}. */
    int POSITION_LENGTH = 2;

    /**
     * Finds the position of an object.
     *
     * <p>
     * When the object exists, writes its center into {@code position}, the horizontal coordinate at index {@code 0}
     * and the vertical one at index {@code 1}, both finite, and returns {@code true}. When it is absent (never
     * created, removed, or without a position), writes nothing and returns {@code false}; never throws for an unknown
     * key.
     * </p>
     *
     * @param key The key of the object, the ECS object ID, never {@code 0}.
     * @param position The array receiving the position, in meters, Y up, of length {@link #POSITION_LENGTH}, not kept.
     * @return {@code true} if the object exists and its position was written, {@code false} if it is absent.
     */
    boolean locate(long key, double[] position);
}
