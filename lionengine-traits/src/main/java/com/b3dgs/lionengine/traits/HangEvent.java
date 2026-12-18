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

/**
 * What happened to a {@link Hanger}, reported to the {@link HangListener}s of its {@link HangSystem} (REQ-STD-024,
 * ADR-0426).
 *
 * @since 11.0.0
 */
public enum HangEvent
{
    /** The hands caught a line while the object fell past it: it hangs from now. */
    CATCH,
    /** The object let go of its line, by {@link HangSystem#release(long)} or because the line lost its marks. */
    RELEASE,
    /** The object jumped from its line, by {@link HangSystem#jump(long, double, double)}. */
    JUMP,
    /** The climb started by {@link HangSystem#climb(long)} ended: the object stands on the line. */
    CLIMB
}
