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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Told each time a view has presented a frame, in the render callback of its loop, before the next present
 * (ADR-0364): the component that shows the view captures the frame then
 * ({@link RenderBackend#capture(com.b3dgs.lionengine.render.FrameSource, int[])}, ADR-0199).
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface FrameListener
{
    /**
     * Called after a frame is presented.
     *
     * @param backend The render backend that presented it (never {@code null}).
     */
    void framePresented(RenderBackend backend);
}
