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

import com.b3dgs.lionengine.Checks;

/**
 * A bone of a skeleton at rest: a joint, placed from the joint of its parent, and the axes that turn about it
 * (REQ-SKEL-001, ADR-0501).
 *
 * <p>
 * The axes of a bone are those of a picture: X to the right, Y down, in pixels of the art. The rotation turns them
 * counter-clockwise as seen on the screen, in degrees (ADR-0016), relative to the axes of the parent; at {@code 0} they
 * are parallel to them. The place of the joint is given in the axes of the parent, from the joint of the parent. A bone
 * without parent is placed from the origin of the figure, in the axes of the figure. What follows a bone, its pictures
 * and its children, turns with it.
 * </p>
 *
 * <p>
 * Two ways to draw a leg that hangs under a hip: the bone at rotation {@code 0}, the picture drawn hanging, the knee at
 * {@code (0, 40)}; or the bone at rotation {@code -90}, the picture drawn lying to the right, the knee at
 * {@code (40, 0)}.
 * </p>
 *
 * <p>
 * A bone may have no picture: a marker, such as the tip of a blade or the mouth of a cannon, whose place on the frame a
 * game reads. Immutable and thread-safe.
 * </p>
 *
 * @param name The name of the bone, unique in its skeleton (never {@code null} nor empty).
 * @param parent The name of the parent, a bone declared before this one; {@code null} for a bone placed from the origin
 *            of the figure.
 * @param x The horizontal place of the joint at rest, in pixels in the axes of the parent (finite).
 * @param y The vertical place of the joint at rest, in pixels in the axes of the parent, Y down (finite).
 * @param rotation The rotation at rest, relative to the parent, in degrees, counter-clockwise on the screen (finite).
 * @since 11.0.0
 */
public record SkeletonBone(String name, String parent, double x, double y, double rotation)
{
    /**
     * Creates a bone.
     *
     * @param name The name of the bone, unique in its skeleton (never {@code null} nor empty).
     * @param parent The name of the parent, a bone declared before this one; {@code null} for a bone placed from the
     *            origin of the figure.
     * @param x The horizontal place of the joint at rest, in pixels in the axes of the parent (finite).
     * @param y The vertical place of the joint at rest, in pixels in the axes of the parent, Y down (finite).
     * @param rotation The rotation at rest, relative to the parent, in degrees, counter-clockwise on the screen
     *            (finite).
     * @throws IllegalArgumentException If the name is {@code null} or empty, or a number is not finite.
     */
    public SkeletonBone
    {
        SkeletonNames.check(name, "Bone name");
        Checks.finite(x, y, "Bone place");
        Checks.finite(rotation, "Bone rotation");
    }
}
