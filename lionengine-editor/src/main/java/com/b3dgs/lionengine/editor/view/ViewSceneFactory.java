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

import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Creates the scene of a view once the render backend of the view exists, so that the scene creates its textures in
 * the {@link RenderBackend#getTextureStore() texture store} of that backend (ADR-0364).
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ViewSceneFactory
{
    /**
     * Creates the scene of a view.
     *
     * @param backend The render backend of the view, which presents the frames of the scene (never {@code null}).
     * @return The scene (never {@code null}).
     */
    ViewScene create(RenderBackend backend);
}
