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
package com.b3dgs.lionengine.render.opengl;

/**
 * Values a pass gives to the uniforms of its program, set before each pass and reused, so that a frame allocates
 * nothing (ADR-0131, ADR-0135).
 *
 * <p>
 * The chain sets the context generation, the time and the frame count of the frame; the filter sets the sizes and the
 * reduced frame count of each pass. Sizes are in pixels. Thread: the thread of the context.
 * </p>
 */
final class GlPassValues
{
    /** Generation of the current context. */
    int current;
    /** Presentation time of the frame, in seconds since the first presentation. */
    float time;
    /** Frames presented before this one. */
    int frames;
    /** Frame count of the pass: {@link #frames} reduced by the modulo of the pass. */
    int frameCount;
    /** Width of the source of the pass. */
    int sourceWidth;
    /** Height of the source of the pass. */
    int sourceHeight;
    /** Width of the original frame, the input of the filter. */
    int originalWidth;
    /** Height of the original frame, the input of the filter. */
    int originalHeight;
    /** Width of the output of the pass. */
    int outputWidth;
    /** Height of the output of the pass. */
    int outputHeight;

    /**
     * Creates the values, all {@code 0}.
     */
    GlPassValues()
    {
        super();
    }
}
