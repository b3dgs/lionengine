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
package com.b3dgs.lionengine.runtime;

/**
 * A change of the stack requested by a {@link SceneFlow} from its {@link SceneManager}, which creates its scene only
 * when the change applies (ADR-0036, ADR-0458). A change the game requests itself has none.
 */
interface SceneRequest
{
    /**
     * Creates the scene to enter, at the frame boundary, before any scene is left.
     *
     * @return The scene, {@code null} for a change that enters none.
     * @throws IllegalStateException If the factory of the scene returns {@code null}.
     */
    Scene create();

    /**
     * Returns the id of the scene to enter.
     *
     * @return The id, {@code null} for a change that enters no scene.
     */
    String getSceneId();

    /**
     * Called once the change is applied, before the first update or render of the frame.
     */
    void onApplied();
}
