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
 * Program of one pass of a filter, in the format of its shaders (ADR-0131, ADR-0135): {@link GlFilterProgram} for the
 * engine format, {@link GlLibretroProgram} for the libretro format.
 *
 * <p>
 * Thread: the thread of the context.
 * </p>
 */
interface GlPassProgram
{
    /**
     * Makes the program in the current context, unless it is made (ADR-0479). The state of the context is kept.
     *
     * @param gl The binding.
     * @param current The generation of the current context (positive).
     * @return {@link GlPrograms#BUILT}, or the error with the log of the driver if a shader does not compile or the
     *         program does not link; it is tried again at the next call then.
     */
    String make(Gl gl, int current);

    /**
     * Installs the program, made first in a new context, and sets its uniforms from the values of the pass: the source
     * on texture unit {@code 0}, the original frame on texture unit {@code 1}, their sizes, the output size, the clock
     * and the parameters of the filter.
     *
     * @param gl The binding.
     * @param pass The values of the pass.
     * @throws IllegalStateException If a shader does not compile or the program does not link.
     */
    void use(Gl gl, GlPassValues pass);
}
