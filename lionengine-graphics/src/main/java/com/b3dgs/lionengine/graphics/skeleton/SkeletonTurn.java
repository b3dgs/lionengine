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

/**
 * How the rotation of a bone goes from a key of an animation to the next one (REQ-SKEL-002, ADR-0501).
 *
 * @since 11.0.0
 */
public enum SkeletonTurn
{
    /**
     * By the shortest way around the circle, whatever the numbers written: from {@code 350} to {@code 10} degrees the
     * bone turns by {@code 20}. A half turn exactly goes counter-clockwise.
     */
    SHORTEST,
    /**
     * From the number of the key to the number of the next one: from {@code 0} to {@code 360} degrees the bone makes a
     * whole turn, from {@code 0} to {@code -720} two turns clockwise.
     */
    AS_WRITTEN
}
