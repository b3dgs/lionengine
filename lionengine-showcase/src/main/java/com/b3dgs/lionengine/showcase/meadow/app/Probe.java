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

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.showcase.meadow.Actors;

/**
 * The debug tools of a development build of Fox Hop, as the shared game sees them: the game counts a step, toggles the
 * tools on its debug key and gives the play scene's frame, without any type of the optional {@code debug} module, which
 * stays out of the Android build (ADR-0215). The implementation, {@code DebugProbe}, is a desktop source.
 *
 * @since 11.0.0
 */
interface Probe
{
    /**
     * Counts an update step. Called by the loop before each step.
     */
    void step();

    /**
     * Shows the tools when hidden, hides them when shown.
     */
    void toggle();

    /**
     * Counts the frame and, when shown, draws the collision boxes and the overlay on top of the play scene.
     *
     * @param actors The actors of the stage.
     * @param view The camera of the play scene, sampled for the frame.
     * @param alpha The interpolation factor of the frame.
     * @param unscaledDeltaSeconds The real time elapsed since the previous frame, in seconds.
     */
    void render(Actors actors, CameraView view, double alpha, double unscaledDeltaSeconds);

    /**
     * Releases the tools and puts the sink of the log back.
     */
    void close();
}
