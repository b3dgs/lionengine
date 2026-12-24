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

import java.util.List;

/**
 * An animation of a skeleton under its name, its tracks found by the index of their bone (REQ-SKEL-002, ADR-0501).
 */
final class SkeletonMotion
{
    /** The name of the animation in the skeleton. */
    private final String name;
    /** The animation. */
    private final SkeletonAnimation animation;
    /** The track of each bone, {@code null} for a bone the animation does not move. */
    private final SkeletonTrack[] tracks;

    /**
     * Finds the tracks of an animation.
     *
     * @param name The name of the animation in the skeleton.
     * @param animation The animation, whose bones are in the skeleton.
     * @param bones The bones of the skeleton.
     */
    SkeletonMotion(String name, SkeletonAnimation animation, List<SkeletonBone> bones)
    {
        super();

        this.name = name;
        this.animation = animation;
        tracks = new SkeletonTrack[bones.size()];
        for (int i = 0; i < tracks.length; i++)
        {
            tracks[i] = animation.getTrack(bones.get(i).name());
        }
    }

    /**
     * Returns the name.
     *
     * @return The name of the animation in the skeleton.
     */
    String getName()
    {
        return name;
    }

    /**
     * Returns the animation.
     *
     * @return The animation.
     */
    SkeletonAnimation getAnimation()
    {
        return animation;
    }

    /**
     * Tells whether the animation moves a bone.
     *
     * @param bone The index of the bone.
     * @return {@code true} if it has a track for it.
     */
    boolean moves(int bone)
    {
        return tracks[bone] != null;
    }

    /**
     * Writes the values of a bone the animation moves.
     *
     * @param bone The index of the bone.
     * @param place The place in the keys, in seconds.
     * @param pose The pose to write.
     */
    void read(int bone, double place, SkeletonPose pose)
    {
        tracks[bone].read(place, pose, bone);
    }
}
