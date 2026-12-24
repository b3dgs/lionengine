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

import java.util.Arrays;

import com.b3dgs.lionengine.Angles;

/**
 * Where the bones of a figure are in the axes of the figure, from the pose of its animations and what the game does to
 * its bones: a turn added, an angle imposed, a bone hidden with what follows it (REQ-SKEL-004, REQ-SKEL-005, ADR-0501).
 *
 * <p>
 * The axes of the figure: its origin, X to the right and Y down, in pixels of the art, before the mirror, the scale,
 * the rotation and the position of the figure. The joint of a bone is the one of its parent, plus its place at rest and
 * its move, scaled by the parent and turned with it. Its rotation is the sum of those of the bones above it and its
 * own. The scale of a bone is its own only.
 * </p>
 */
final class SkeletonJoints
{
    /** The skeleton. */
    private final SkeletonDefinition definition;
    /** The horizontal place of each joint, in pixels. */
    private final double[] x;
    /** The vertical place of each joint, in pixels, Y down. */
    private final double[] y;
    /** The rotation of each bone, in degrees. */
    private final double[] rotations;
    /** The pose the joints were placed with. */
    private SkeletonPose pose;
    /** The turn the game adds to each bone, in degrees. */
    private final double[] offsets;
    /** The rotation the game imposes to each bone, in degrees, not a number for none. */
    private final double[] aims;
    /** The bones the game hides. */
    private final boolean[] hidden;
    /** The bones shown: neither hidden nor under a hidden one. */
    private final boolean[] shown;

    /**
     * Creates the joints of a figure, to place with {@link #place(SkeletonPose)}.
     *
     * @param definition The skeleton.
     */
    SkeletonJoints(SkeletonDefinition definition)
    {
        super();

        this.definition = definition;
        final int count = definition.getBoneCount();
        x = new double[count];
        y = new double[count];
        rotations = new double[count];
        offsets = new double[count];
        aims = new double[count];
        Arrays.fill(aims, Double.NaN);
        hidden = new boolean[count];
        shown = new boolean[count];
        Arrays.fill(shown, true);
    }

    /**
     * Places the joints.
     *
     * @param values The pose, kept for the scales.
     */
    void place(SkeletonPose values)
    {
        pose = values;
        for (int i = 0; i < x.length; i++)
        {
            final SkeletonBone bone = definition.getBone(i);
            final double placeX = bone.x() + values.getX(i);
            final double placeY = bone.y() + values.getY(i);
            final double turn = bone.rotation() + values.getRotation(i) + offsets[i];
            final int parent = definition.getParent(i);
            if (parent < 0)
            {
                x[i] = placeX;
                y[i] = placeY;
                rotations[i] = turn;
            }
            else
            {
                follow(i, parent, placeX * getScaleX(parent), placeY * getScaleY(parent));
                rotations[i] = rotations[parent] + turn;
            }
            if (!Double.isNaN(aims[i]))
            {
                rotations[i] = aims[i];
            }
        }
    }

    /**
     * Places a joint from the one of its parent.
     *
     * @param bone The index of the bone.
     * @param parent The index of its parent, placed.
     * @param placeX The horizontal place in the axes of the parent, in pixels.
     * @param placeY The vertical place in the axes of the parent, in pixels.
     */
    private void follow(int bone, int parent, double placeX, double placeY)
    {
        final double cos = Angles.cos(rotations[parent]);
        final double sin = Angles.sin(rotations[parent]);
        x[bone] = x[parent] + placeX * cos + placeY * sin;
        y[bone] = y[parent] - placeX * sin + placeY * cos;
    }

    /**
     * Returns the horizontal place of a joint.
     *
     * @param bone The index of the bone.
     * @return The place in the axes of the figure, in pixels.
     */
    double getX(int bone)
    {
        return x[bone];
    }

    /**
     * Returns the vertical place of a joint.
     *
     * @param bone The index of the bone.
     * @return The place in the axes of the figure, in pixels, Y down.
     */
    double getY(int bone)
    {
        return y[bone];
    }

    /**
     * Returns the rotation of a bone.
     *
     * @param bone The index of the bone.
     * @return The rotation in the axes of the figure, in degrees, counter-clockwise on the screen.
     */
    double getRotation(int bone)
    {
        return rotations[bone];
    }

    /**
     * Returns the horizontal scale of a bone.
     *
     * @param bone The index of the bone.
     * @return The scale along its X axis.
     */
    double getScaleX(int bone)
    {
        return pose.getScaleX(bone);
    }

    /**
     * Returns the vertical scale of a bone.
     *
     * @param bone The index of the bone.
     * @return The scale along its Y axis.
     */
    double getScaleY(int bone)
    {
        return pose.getScaleY(bone);
    }

    /**
     * Sets the turn added to a bone, for the next time the joints are placed.
     *
     * @param bone The index of the bone.
     * @param degrees The turn, in degrees.
     */
    void setOffset(int bone, double degrees)
    {
        offsets[bone] = degrees;
    }

    /**
     * Sets the rotation imposed to a bone, for the next time the joints are placed.
     *
     * @param bone The index of the bone.
     * @param degrees The rotation in the axes of the figure, in degrees; not a number for none.
     */
    void setAim(int bone, double degrees)
    {
        aims[bone] = degrees;
    }

    /**
     * Hides a bone with what follows it, or shows it again.
     *
     * @param bone The index of the bone.
     * @param visible {@code false} to hide it.
     */
    void setVisible(int bone, boolean visible)
    {
        hidden[bone] = !visible;
        for (int i = bone; i < shown.length; i++)
        {
            final int parent = definition.getParent(i);
            shown[i] = !hidden[i] && (parent < 0 || shown[parent]);
        }
    }

    /**
     * Tells whether a bone is shown.
     *
     * @param bone The index of the bone.
     * @return {@code true} if neither the bone nor one above it is hidden.
     */
    boolean isShown(int bone)
    {
        return shown[bone];
    }
}
