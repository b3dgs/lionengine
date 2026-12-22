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
package com.b3dgs.lionengine.input;

/**
 * Tells which pointers may take part in a gesture, such as a {@link PinchGesture}: a game keeps out the fingers that
 * hold its virtual buttons (REQ-IN-011, ADR-0353, ADR-0465).
 *
 * <p>
 * Called on the runtime thread, during the update of the gesture. An implementation kept by the caller, in a field,
 * makes the update allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface PointerFilter
{
    /**
     * Tells whether a pointer may take part.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}.
     * @return {@code true} if it may.
     */
    boolean accept(int pointer);
}
