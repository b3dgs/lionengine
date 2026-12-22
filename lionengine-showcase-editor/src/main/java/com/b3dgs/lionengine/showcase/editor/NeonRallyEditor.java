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
package com.b3dgs.lionengine.showcase.editor;

import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.swing.SwingLauncher;
import com.b3dgs.lionengine.showcase.rally.app.Game;

/**
 * The editor launcher of Neon Rally (ADR-0342, ADR-0367, REQ-EDIT-012): the window and the command line of the editor
 * with the extension of the engine and this one, which gives the resource root of the game, the folder of its {@link
 * Game}, its actions ({@link Game#getActions()}) and its scale ({@link #PIXELS_PER_METER}). The folder holds no
 * object file and no sheet, so no object file is paired with a sheet here.
 *
 * <p>
 * The game has no meters: its court unit is one pixel of the logical frame, and its camera shows as many units as
 * the frame has pixels, so the scale is one pixel a unit, not the default of the editor.
 * </p>
 *
 * @since 11.0.0
 */
public final class NeonRallyEditor implements EditorExtension
{
    /** Width of the view of the camera of the game at zoom 1, in court units: the pixels of its logical frame. */
    static final double VIEW_WIDTH = Game.WIDTH;
    /**
     * Scale of the game, in logical pixels per unit of its camera at zoom 1 (ADR-0014, ADR-0376): the logical width of
     * its {@link Game} divided by {@link #VIEW_WIDTH}, as its court builds its camera.
     */
    static final double PIXELS_PER_METER = Game.WIDTH / VIEW_WIDTH;

    /**
     * Opens the window of the editor on the data of the game, or runs a command of the command line with the
     * extension of the game then exits with its code.
     *
     * @param args The folders of a project, or a command ({@code schema}, {@code validate} or {@code help}) and its
     *            arguments; none opens the window.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        SwingLauncher.run(args, new EngineExtension(), new NeonRallyEditor());
    }

    /**
     * Creates the extension of the game.
     */
    public NeonRallyEditor()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        GameRegistration.register(registry, Game.class, Game.getActions(), PIXELS_PER_METER);
    }
}
