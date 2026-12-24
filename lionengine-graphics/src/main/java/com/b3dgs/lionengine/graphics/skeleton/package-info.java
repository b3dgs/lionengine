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
/**
 * Skeleton figures: a picture made of several parts that move by their joints (cutout animation).
 *
 * <p>
 * A {@link com.b3dgs.lionengine.graphics.skeleton.SkeletonDefinition} describes the bones, the slots that hold the
 * pictures and the named animations, in code or in a definition file
 * ({@link com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader}); a
 * {@link com.b3dgs.lionengine.graphics.skeleton.Skeleton} is one figure of it: posed, placed and drawn. Nothing here
 * knows what the figure is, a person, a machine or a tree.
 * </p>
 *
 * <p>
 * Over the sprite sheets and the images of the parent package, {@code com.b3dgs.lionengine.graphics}, which does not
 * know this one (ADR-0501).
 * </p>
 */
package com.b3dgs.lionengine.graphics.skeleton;
