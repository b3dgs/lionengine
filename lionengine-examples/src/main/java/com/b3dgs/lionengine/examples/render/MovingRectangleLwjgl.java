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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;

/**
 * Shows {@link MovingRectangle} in a desktop window drawn with OpenGL, with the LWJGL platform and the OpenGL renderer
 * (REQ-PLATFORM-001, REQ-FE-002, REQ-DOC-001, ADR-0124, ADR-0487).
 *
 * <p>
 * The game of {@link MovingRectangleDesktop} unchanged, its options and its scene, launched by {@link LwjglLauncher}: a
 * GLFW window with an OpenGL 2.1 context, the loop on the thread that launches the game, and the logical frame of 320
 * by 240 pixels scaled to the window with {@code FIT} scaling. Resize the window to see the scaling; close it to stop
 * the game.
 * </p>
 *
 * <p>
 * Launch it on the main thread, and on macOS with the JVM option {@code -XstartOnFirstThread}, without which GLFW
 * refuses to start. LWJGL needs no other option on a Java 21 runtime; on a later one, launch with
 * {@code -Djdk.util.jar.version=21}, which keeps the JNI bindings of LWJGL (they allocate nothing), and with
 * {@code --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow}, which silence the JDK warnings
 * (ADR-0393).
 * </p>
 *
 * @since 11.0.0
 */
public final class MovingRectangleLwjgl
{
    /**
     * Opens the window and runs the game on the calling thread until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        LwjglLauncher.launch(MovingRectangleDesktop.createOptions(), MovingRectangleDesktop::createScene);
    }

    /**
     * Private constructor.
     */
    private MovingRectangleLwjgl()
    {
        throw new UnsupportedOperationException();
    }
}
