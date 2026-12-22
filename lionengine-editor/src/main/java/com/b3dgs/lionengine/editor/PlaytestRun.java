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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.input.ActionFrame;

/**
 * A run of a level of a game by the command {@code playtest} (playtest-bots.md, ADR-0420): the play scene a
 * {@link PlaytestGame} built, stepped by the editor with the input of each step, read through the probes of the game.
 *
 * <p>
 * The editor calls, on its thread: {@link #read(PlaytestValues)} and {@link #isEnded()} for the state before the first
 * step, then for each step {@link #step(ActionFrame)} followed by the same reads, {@link #draw()} at the steps whose
 * picture is asked, and {@link #close()} once, at the end, whatever the result. The same calls on the same build of
 * the game give the same values (ADR-0024 decision 1).
 * </p>
 *
 * @since 11.0.0
 */
public interface PlaytestRun extends AutoCloseable
{
    /**
     * Runs one update step of the play, of one fixed step of the game, at the update rate of its
     * hook ({@link PlaytestGame#getUpdateRate()}), with the input of the step:
     * the game drives the input state of its player with it ({@code InputState.advance(ActionFrame)}), never reading a
     * device.
     *
     * @param input The state of the actions of the game for this step, their edges included (never {@code null});
     *            owned by the editor, read during the call only.
     */
    void step(ActionFrame input);

    /**
     * Writes the value of every probe the game declares, in the current state; for an event, whether it happened in
     * the last step.
     *
     * @param values The values, one method per type of probe ({@link PlaytestValues#number(String, double)},
     *            {@link PlaytestValues#flag(String, boolean)}, {@link PlaytestValues#text(String, String)}); owned by
     *            the editor, written during the call only (never {@code null}). A declared probe not written in the
     *            state before the first step ends the run with an error naming it.
     */
    void read(PlaytestValues values);

    /**
     * Tells whether the play ended: the game over or the level left. The editor stops the run after a step that ends
     * the play, and gives this value to the scripts as the probe {@value PlaytestProbe#ENDED}.
     *
     * @return {@code true} if the play ended.
     */
    boolean isEnded();

    /**
     * Draws the current state of the play and presents it on the render backend of the context, without stepping:
     * the editor then captures the logical frame of the backend.
     */
    void draw();

    /**
     * Releases the scene of the run: its resources, and nothing of the platform and the backend of the context, which
     * the editor owns.
     */
    @Override
    void close();
}
