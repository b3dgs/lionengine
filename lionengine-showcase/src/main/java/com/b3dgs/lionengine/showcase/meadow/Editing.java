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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.camera.Camera;

/**
 * The in-game editor of a development build of Fox Hop, as the shared game sees it: the play scene gives it its stage,
 * its step and its frame, without any type of the optional {@code edit-live} module, which stays out of the Android
 * build until its own batch (in-game-editor.md, batch 7). The implementation, {@code LiveEditing}, is a desktop
 * source.
 *
 * <p>
 * The editor lives with the play scene: created when the scene is entered (a run starts with an empty journal), closed
 * when it is left, which saves the journal. {@code F4} opens and closes its interface over the scene.
 * </p>
 *
 * @since 11.0.0
 */
interface Editing
{
    /**
     * Creates the editor with the play scene, after the stage started.
     *
     * @param stage The stage of the play scene.
     */
    void enter(Stage stage);

    /**
     * Runs the editor for one update step, before the stage steps: the key of the editor, the pointer, the bodies and
     * the effects it lists, and the changes it applies to the world.
     *
     * @param stage The stage of the play scene.
     * @param camera The camera of the play scene.
     * @param seconds The time of the step, in seconds.
     * @return {@code true} if the stage steps now, {@code false} while the editor pauses the world.
     */
    boolean update(Stage stage, Camera camera, double seconds);

    /**
     * Draws the interface of the editor over the frame, when it is open.
     *
     * @param camera The camera of the play scene.
     * @param alpha The interpolation factor of the frame.
     */
    void render(Camera camera, double alpha);

    /**
     * Closes the editor with the play scene, saving its journal; nothing happens if it is not created.
     */
    void exit();
}
