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
package com.b3dgs.lionengine.graphics.skeleton;

import com.b3dgs.lionengine.Easing;

/**
 * A key of a track being built: a time, the values of a bone at that time, and how it goes to the next key
 * (REQ-SKEL-002, ADR-0501).
 */
final class SkeletonKey
{
    /** The time, in seconds. */
    final double time;
    /** The values of the bone, at rest at first. */
    final SkeletonPose values = new SkeletonPose(1);
    /** The curve to the next key. */
    Easing easing = Easing.LINEAR;
    /** The way of the rotation to the next key. */
    SkeletonTurn turn = SkeletonTurn.SHORTEST;

    /**
     * Creates a key at rest.
     *
     * @param time The time, in seconds.
     */
    SkeletonKey(double time)
    {
        super();

        this.time = time;
    }
}
