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
package com.b3dgs.lionengine.launcher.desktop;

import java.util.function.BooleanSupplier;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.awt.AwtLauncher;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;

/**
 * Launches a game on the desktop: in the OpenGL window of {@link LwjglLauncher} where OpenGL is available, else in the
 * window of {@link AwtLauncher}, drawn by Java 2D (ADR-0487, ADR-0523). The whole {@code main} of a desktop game.
 *
 * <pre>
 * public static void main(String[] args)
 * {
 *     DesktopLauncher.launch(LaunchOptions.of("My game", 320, 180), context -&gt; new MyScene(context), args);
 * }
 * </pre>
 *
 * <p>
 * The choice is made before the game is created: {@link LwjglPlatform#isAvailable(LogSink)} opens and closes a hidden
 * window, and logs the reason when it refuses. The launch argument {@value #AWT_ARGUMENT} takes the AWT window without
 * asking. The game then gets what the chosen launcher gives, and its failure never starts it a second time.
 * </p>
 *
 * <p>
 * On macOS, start the JVM with {@code -XstartOnFirstThread}: without it OpenGL is not available and the game runs in
 * the AWT window.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesktopLauncher
{
    /** Launch argument of the AWT window, chosen without asking whether OpenGL is available. */
    public static final String AWT_ARGUMENT = "--awt";

    /**
     * Opens the window and runs the game until it ends: this call returns once the window is closed and everything is
     * released. To call on the main thread, which runs the game in the OpenGL window.
     *
     * @param options The options of the game (never {@code null}).
     * @param factory The factory of the game (never {@code null}).
     * @param arguments The launch arguments of the application: {@value #AWT_ARGUMENT} for the AWT window; the others
     *            are ignored.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the environment has no display.
     * @throws RuntimeException The failure of the game, in its factory or in its loop, once everything is released.
     */
    public static void launch(LaunchOptions options, GameFactory factory, String... arguments)
    {
        if (options == null || factory == null)
        {
            throw new IllegalArgumentException("Options and factory must not be null");
        }
        if (isOpenGl(options, arguments))
        {
            LwjglLauncher.launch(options, factory);
        }
        else
        {
            AwtLauncher.launch(options, factory);
        }
    }

    /**
     * Tells which window {@link #launch(LaunchOptions, GameFactory, String...)} opens with these arguments on this
     * machine, for a game that shows it or logs it. Without {@value #AWT_ARGUMENT}, each call asks the machine again,
     * on the main thread, before a window of the game is open.
     *
     * @param options The options of the game, whose log receives the reason why OpenGL is not available (never
     *            {@code null}).
     * @param arguments The launch arguments of the application: {@value #AWT_ARGUMENT} for the AWT window; the others
     *            are ignored.
     * @return {@code true} for the OpenGL window, {@code false} for the AWT one.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static boolean isOpenGl(LaunchOptions options, String... arguments)
    {
        if (options == null || arguments == null)
        {
            throw new IllegalArgumentException("Options and arguments must not be null");
        }
        return isOpenGl(() -> LwjglPlatform.isAvailable(options.log().getSink()), arguments);
    }

    /**
     * Tells which window the arguments and the machine choose.
     *
     * @param available Tells whether OpenGL is available, asked only when no argument chooses.
     * @param arguments The launch arguments.
     * @return {@code true} for the OpenGL window, {@code false} for the AWT one.
     */
    static boolean isOpenGl(BooleanSupplier available, String... arguments)
    {
        for (final String argument : arguments)
        {
            if (AWT_ARGUMENT.equals(argument))
            {
                return false;
            }
        }
        return available.getAsBoolean();
    }

    /**
     * Private constructor.
     */
    private DesktopLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
