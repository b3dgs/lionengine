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
package com.b3dgs.lionengine.examples.ui;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Plays the {@link TextFieldExample} in a desktop window with the keyboard and the mouse (REQ-UI-009, REQ-DOC-001,
 * ADR-0593): type, move the caret with the arrows, home and end, hold shift to select, control or Command with
 * {@code A}, {@code C}, {@code X} and {@code V} for the clipboard, enter to accept, escape to cancel; press a field to
 * put the caret, drag to select. Close the window to stop.
 *
 * @since 11.0.0
 */
public final class TextFieldDesktop
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 256;

    /**
     * Private constructor.
     */
    private TextFieldDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the window and runs the scene until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        final AwtPlatform platform = new AwtPlatform(TextFieldExample.WIDTH,
                                                     TextFieldExample.HEIGHT,
                                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                                     log.getSink());
        final RenderBackend backend = new AwtRenderBackend(platform);
        final GameWiring wiring = new GameWiring(platform,
                                                 backend,
                                                 COMMANDS,
                                                 LoopConfig.DEFAULT,
                                                 System::nanoTime,
                                                 log);
        final InputState state = new InputState(TextFieldExample.bindings());
        new AwtInput(platform, wiring.getInbox()).attach(state);
        final Resources resources = MenuDemoSetup.createResources();
        wiring.start(new TextFieldExample(platform,
                                          state,
                                          resources,
                                          MenuDemoSetup.createCache(resources, backend.getTextureStore()),
                                          wiring.getCommands(),
                                          backend.getTextureStore()));
        wiring.close();
    }
}
