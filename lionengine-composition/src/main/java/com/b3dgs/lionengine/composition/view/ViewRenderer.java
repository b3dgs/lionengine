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
package com.b3dgs.lionengine.composition.view;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Render code of the layers of a view: called once per view and per frame, after the viewport of the view is set
 * (REQ-CAM-009, ADR-0031 section 3, ADR-0149).
 *
 * <p>
 * The renderer adds the commands of the view's layers, positions relative to the viewport, from the values of the
 * {@link ViewFrame}: the {@link com.b3dgs.lionengine.camera.CameraView} to convert world positions, the whole-pixel
 * rectangle for a tile map. It never sees a camera, reads state only (REQ-LOOP-006) and must not change the viewport
 * of the buffer. A scene renders the same world in each view; the rank of the view tells which player it shows. Hot
 * path: called every frame on the runtime thread, so it allocates nothing. One abstract method, so a lambda is a
 * renderer.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ViewRenderer
{
    /**
     * Adds the render commands of a view.
     *
     * @param commands The command buffer of the frame, its viewport set to the view's.
     * @param frame The values of the view for this frame, valid during this call only.
     */
    void render(CommandBuffer commands, ViewFrame frame);
}
