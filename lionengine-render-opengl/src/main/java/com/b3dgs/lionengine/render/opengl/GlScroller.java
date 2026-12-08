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

import com.b3dgs.lionengine.render.RenderStage;

/**
 * Drawer of the lines of a line-scroll stage (ADR-0245, ADR-0260): the sprite pass, which owns the program and the
 * buffers of the strips, called by {@link GlStages} when such a stage runs.
 */
interface GlScroller
{
    /**
     * Draws the lines of a line-scroll stage that change on the logical frame.
     *
     * @param gl The binding.
     * @param stage The stage.
     * @param copy The texture name of a copy of the frame before the stage, its row {@code 0} the bottom.
     */
    void scroll(Gl gl, RenderStage stage, int copy);
}
