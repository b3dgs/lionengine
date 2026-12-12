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

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * What a view of the engine draws in the desktop editor (ADR-0330 decision 2, ADR-0334 decisions 2 and 6, ADR-0364):
 * the engine's own objects, updated in fixed steps and rendered as render commands, so that the frame is the one the
 * game draws for the same objects; the editor never draws a game object itself.
 *
 * <p>
 * The {@link EngineView} of the scene calls {@link #update(double)} once per fixed step of its loop, and once per
 * {@link EngineView#step()} while paused; then {@link #render(CommandBuffer, double)} once per frame, into a buffer it
 * has cleared and presents after; {@link #close()} once when the view closes, after which the scene is never used
 * again. Thread: the thread that drives the view, the Swing event thread in the desktop editor (decision 2 of
 * desktop-editor.md).
 * </p>
 *
 * @since 11.0.0
 */
public interface ViewScene
{
    /**
     * Runs one fixed step of the scene.
     *
     * @param stepSeconds The constant step duration in seconds, scaled time.
     */
    void update(double stepSeconds);

    /**
     * Writes the frame of the scene into a buffer; must not change the state of the scene.
     *
     * @param buffer The buffer of the frame, cleared, in logical-frame pixels (never {@code null}).
     * @param alpha The presentation factor in {@code [0, 1)}, frozen while paused.
     */
    void render(CommandBuffer buffer, double alpha);

    /**
     * Releases what the scene created (its textures, the objects of the engine it runs); called once, last.
     */
    default void close()
    {
        // Nothing to release by default.
    }
}
