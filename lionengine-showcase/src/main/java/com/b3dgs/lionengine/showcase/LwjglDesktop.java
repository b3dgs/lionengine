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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.glfw.GlfwInput;
import com.b3dgs.lionengine.input.sdl.SdlGamepads;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The LWJGL desktop of the showcase: a GLFW window drawn with OpenGL, with the keyboard and the mouse of GLFW, the
 * gamepads of SDL with their hot-plug (REQ-DOC-001, REQ-IN-002, REQ-IN-005,
 * ADR-0124, ADR-0129, ADR-0121, ADR-0131, ADR-0138).
 */
final class LwjglDesktop
{
    /**
     * Opens the window and runs a game until it ends, on the calling thread, which must be the main thread.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param title The title of the window.
     * @param icon The icon of the window.
     * @param factory The creation of the game.
     * @param store The store of the saves, {@code null} to keep the settings in memory.
     * @param log The log of the game.
     * @throws IllegalStateException If GLFW or OpenGL cannot start, or the thread is not the main one on macOS.
     */
    static void run(int width,
                    int height,
                    String title,
                    WindowIcon icon,
                    DesktopLauncher.Factory factory,
                    SaveStore store,
                    Log log)
    {
        final LwjglPlatform platform = new LwjglPlatform(width,
                                                         height,
                                                         DisplayOptions.desktopRequest(width, height),
                                                         log.getSink());
        DesktopLauncher.setAppearance(platform, title, icon);
        final GlRenderBackend renderer = new GlRenderBackend(platform);
        final Showcase game = factory.create(platform, renderer, log);
        final GlfwInput input = new GlfwInput(platform, game.getInbox());
        input.attach(game.getInput());
        game.attachBuiltIn(input);
        try (SdlGamepads gamepads = SdlGamepads.openOrNone(platform, game.getInbox(), log))
        {
            if (gamepads.getGamepadCount() > 0)
            {
                game.attachGamepads(slots(gamepads));
            }
            DesktopLauncher.play(game, store, log);
        }
    }

    /**
     * Lists the slots of the gamepads, in order.
     *
     * @param gamepads The gamepads.
     * @return The slots, the first for player 1.
     */
    private static List<InputDevice> slots(SdlGamepads gamepads)
    {
        final List<InputDevice> slots = new ArrayList<>();
        for (int slot = 0; slot < gamepads.getGamepadCount(); slot++)
        {
            slots.add(gamepads.getGamepad(slot));
        }
        return slots;
    }

    /**
     * Private constructor.
     */
    private LwjglDesktop()
    {
        throw new UnsupportedOperationException();
    }
}
