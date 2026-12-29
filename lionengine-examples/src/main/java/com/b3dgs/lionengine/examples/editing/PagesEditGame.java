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
package com.b3dgs.lionengine.examples.editing;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * The game of {@link PagesEditExample}: its menu drawn under the editor, and a mouse that drags the last button.
 */
final class PagesEditGame implements UpdateCallback, RenderCallback
{
    /** Width of the frame, in pixels. */
    static final int WIDTH = 640;
    /** Height of the frame, in pixels. */
    static final int HEIGHT = 360;

    /** Layer of the menu. */
    private static final int MENU_LAYER = 10;
    /** Layer of the editor. */
    private static final int EDITOR_LAYER = 100;
    /** Capacity of the command buffer. */
    private static final int COMMANDS = 512;
    /** Pixels from the corner of the button to the press. */
    private static final int PRESS = 8;
    /** Pixels the mouse moves in a step. */
    private static final int SPEED = 4;
    /** Step of the release. */
    private static final int RELEASE = 1 + PagesEditExample.MOVE / SPEED;

    /** The clock of the loop. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The view of a camera that does not move. */
    private final CameraView view = new CameraView();
    /** The input, filled as a mouse. */
    private final UiInput input = new UiInput();
    /** The command buffer of the frame. */
    private final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
    /** The menu. */
    private final PagesEditMenu menu;
    /** The horizontal position of the press, in pixels. */
    private final int pressX;
    /** The editor, set before the first step. */
    private LiveEditor editor;
    /** Steps run. */
    private int steps;

    /**
     * Creates the game.
     *
     * @param menu The menu, opened.
     */
    PagesEditGame(PagesEditMenu menu)
    {
        super();
        this.menu = menu;
        view.sample(new Camera(WIDTH, HEIGHT, WIDTH), 1.0);
        pressX = menu.getButton().getX() + PRESS;
    }

    /**
     * Returns the clock of the loop.
     *
     * @return The clock.
     */
    SimulatedClock getClock()
    {
        return clock;
    }

    /**
     * Sets the editor.
     *
     * @param editor The editor.
     */
    void setEditor(LiveEditor editor)
    {
        this.editor = editor;
    }

    /**
     * Tells whether the button was dragged and the menu followed.
     *
     * @return {@code true} one step after the release.
     */
    boolean isDone()
    {
        return steps > RELEASE + 1;
    }

    @Override
    public void update(double seconds)
    {
        steps++;
        final int moved = Math.min((steps - 1) * SPEED, PagesEditExample.MOVE);
        input.setPointer((double) pressX + moved, (double) menu.getButton().getY() + PRESS, true, true);
        input.setPrimary(steps == 1, steps < RELEASE, steps == RELEASE);
        editor.update(input, view, seconds);
        if (!editor.isInterfaceOpen())
        {
            menu.getScreen().update(input, seconds);
        }
    }

    @Override
    public void render(double alpha, double elapsedSeconds)
    {
        buffer.clear();
        menu.getScreen().render(buffer, MENU_LAYER);
        editor.render(buffer, view, EDITOR_LAYER);
    }
}
