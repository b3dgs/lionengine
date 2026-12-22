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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.showcase.meadow.Stage;

/**
 * The in-game editor of Fox Hop, as the play scene sees it: the scene gives it its stage, its step and its frame. The
 * implementations are {@link LiveEditing}, the editor of a development build over the shipped meadow, and
 * {@link PlayerEditing}, the editor of a player over their meadow, in every build.
 *
 * <p>
 * The editor lives with the play scene: created when the scene is entered (a run starts with an empty journal), closed
 * when it is left, which saves what was changed.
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
     * Handles the back key of the play scene: the editor of a development build closes its interface when it is open on
     * touch, and the scene then stays; otherwise it does nothing and the scene goes back to the menu.
     *
     * @return {@code true} if the key closed the interface, so that the scene ignores it.
     */
    boolean back();

    /**
     * Closes the editor with the play scene, saving what was changed; nothing happens if it is not created.
     */
    void exit();
}
