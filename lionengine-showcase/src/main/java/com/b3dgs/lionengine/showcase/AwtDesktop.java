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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The AWT desktop of the showcase: an AWT window drawn by Java 2D, with the keyboard and the mouse of AWT (REQ-DOC-001,
 * ADR-0104, ADR-0138, ADR-0143). No gamepads; the CRT setting is offered, the CRT running on the CPU here
 * (ADR-0127).
 */
final class AwtDesktop
{
    /**
     * Opens the window and runs a game until it ends.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param title The title of the window.
     * @param icon The icon of the window.
     * @param factory The creation of the game.
     * @param store The store of the saves, {@code null} to keep the settings in memory.
     * @param log The log of the game.
     * @throws IllegalStateException If the environment has no display.
     */
    static void run(int width,
                    int height,
                    String title,
                    WindowIcon icon,
                    DesktopLauncher.Factory factory,
                    SaveStore store,
                    Log log)
    {
        final AwtPlatform platform = new AwtPlatform(width,
                                                     height,
                                                     DisplayOptions.initialRequest(width, height),
                                                     log.getSink());
        DesktopLauncher.setAppearance(platform, title, icon);
        final AwtRenderBackend renderer = new AwtRenderBackend(platform);
        final Showcase game = factory.create(platform, renderer, log);
        final AwtInput input = new AwtInput(platform, game.getInbox());
        input.attach(game.getInput());
        game.attachBuiltIn(input);
        DesktopLauncher.play(game, store, log);
    }

    /**
     * Private constructor.
     */
    private AwtDesktop()
    {
        throw new UnsupportedOperationException();
    }
}
