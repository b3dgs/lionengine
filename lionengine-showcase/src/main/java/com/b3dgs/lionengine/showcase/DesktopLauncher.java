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

import java.util.function.BooleanSupplier;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.awt.AwtLauncher;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;

/**
 * Runs a game of the showcase on the desktop: a window, the keyboard and the mouse, and Java Sound, on the LWJGL
 * platform, drawn with OpenGL, or on the AWT platform where OpenGL is not available (REQ-DOC-001, ADR-0104, ADR-0112,
 * ADR-0138, ADR-0523).
 *
 * <p>
 * {@link AwtLauncher} and {@link LwjglLauncher} own the launch: the window with the title and the icon of the game
 * ({@link GameIcon}, ADR-0187), its renderer, the devices, Java Sound, silent without a sound device, and the close
 * (ADR-0487). This class chooses between them, gives them the options every game shares (a
 * full window over the desktop, which the settings file of the game replaces when it holds a choice), and has
 * {@link ShowcaseSetup} give the game what the launcher opened. The game then runs until the window is closed or the
 * player quits.
 * </p>
 *
 * <p>
 * The settings of the game are kept between two runs in the per-user data folder {@link ShowcaseSetup#STORAGE}: the
 * game reads them before it starts and saves them when the player leaves a page of its menu after a change and when the
 * window loses the application focus (REQ-SAVE-006, ADR-0193). A folder that cannot be created is logged, and the game
 * then keeps its settings in memory for the session.
 * </p>
 *
 * <p>
 * Without argument the game runs on the LWJGL platform, a GLFW window drawn with OpenGL, when
 * {@link LwjglPlatform#isAvailable(com.b3dgs.lionengine.LogSink)} says it can, else on the AWT platform, whose window
 * is drawn by Java 2D; the reason is logged. {@value #LWJGL_ARGUMENT} and {@value #AWT_ARGUMENT} choose one, without
 * fallback. Both read the gamepads of SDL ({@link Showcase#attachGamepads(java.util.List)},
 * hot-plug included), a machine without the SDL natives playing without gamepads, and both offer the standard CRT in
 * the settings of the games ({@link Showcase#enableCrt()}), on the GPU on LWJGL and on the CPU on AWT. The LWJGL
 * platform runs the loop on the thread that starts the game, the main thread: on macOS, launch with the JVM option
 * {@code -XstartOnFirstThread}, without which the game runs on AWT.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesktopLauncher
{
    /** Launch argument of the AWT platform. */
    public static final String AWT_ARGUMENT = "--awt";
    /** Launch argument of the LWJGL platform, the default where it is available. */
    public static final String LWJGL_ARGUMENT = "--lwjgl";
    /** Launch argument of the development builds: a game that has a debug overlay enables it (ADR-0215). */
    public static final String DEBUG_ARGUMENT = "--debug";
    /**
     * System property the native launchers of a packaged game set (ADR-0310: {@code jpackage} gives its launcher the
     * path of the application), the way a game tells that it runs from a package.
     */
    public static final String PACKAGE_PROPERTY = "jpackage.app-path";

    /** Error start: unknown launch argument. */
    private static final String ERROR_ARGUMENT = "Unknown launch argument, expected --awt, --lwjgl or --debug: ";

    /**
     * Creates the options of a game on the desktop: a full window over the desktop
     * ({@link DisplayOptions#desktopRequest(int, int)}), its settings in the per-user data folder of the showcase
     * ({@link ShowcaseSetup#STORAGE}).
     *
     * @param title The title of the window, the name of the game.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param icon The icon of the window, {@link GameIcon#load(Class)}.
     * @return The options.
     */
    public static LaunchOptions createOptions(String title, int width, int height, WindowIcon icon)
    {
        return LaunchOptions.of(title, width, height)
                            .withIcon(icon)
                            .withDisplay(DisplayOptions.desktopRequest(width, height))
                            .withStorage(ShowcaseSetup.STORAGE);
    }

    /**
     * Opens the window and runs a game on the platform the arguments choose.
     *
     * @param arguments The launch arguments: {@value #LWJGL_ARGUMENT} or {@value #AWT_ARGUMENT}, none for the LWJGL
     *            platform with the AWT one as its fallback, and {@value #DEBUG_ARGUMENT} for a development build.
     * @param options The options of the game, {@link #createOptions(String, int, int, WindowIcon)}.
     * @param factory The creation of the game.
     * @throws IllegalArgumentException If an argument is none of the three.
     * @throws IllegalStateException If the environment has no display, or no OpenGL or GLFW with
     *             {@value #LWJGL_ARGUMENT}.
     */
    public static void launch(String[] arguments, LaunchOptions options, Factory factory)
    {
        final GameFactory game = context -> ShowcaseSetup.prepare(factory.create(context), context);
        if (isLwjgl(() -> LwjglPlatform.isAvailable(options.log().getSink()), arguments))
        {
            LwjglLauncher.launch(options, game);
        }
        else
        {
            AwtLauncher.launch(options, game);
        }
    }

    /**
     * Tells which platform runs the game: the one the launch arguments choose, the last one named, else the LWJGL
     * platform when it is available.
     *
     * @param available Tells whether the LWJGL platform is available, asked only when no argument chooses.
     * @param arguments The launch arguments.
     * @return {@code true} for the LWJGL platform, {@code false} for the AWT one.
     * @throws IllegalArgumentException If an argument is none of the three.
     */
    static boolean isLwjgl(BooleanSupplier available, String... arguments)
    {
        String platform = null;
        for (final String argument : arguments)
        {
            if (LWJGL_ARGUMENT.equals(argument) || AWT_ARGUMENT.equals(argument))
            {
                platform = argument;
            }
            else if (!DEBUG_ARGUMENT.equals(argument))
            {
                throw new IllegalArgumentException(ERROR_ARGUMENT + argument);
            }
        }
        return platform == null ? available.getAsBoolean() : LWJGL_ARGUMENT.equals(platform);
    }

    /**
     * Tells whether the launch arguments ask for the development build of a game: the debug overlay, for a game that
     * has one (Fox Hop). Every game accepts the argument; the others ignore it.
     *
     * @param arguments The launch arguments, as given to {@link #launch}.
     * @return {@code true} if {@value #DEBUG_ARGUMENT} is among them.
     */
    public static boolean isDebug(String... arguments)
    {
        for (final String argument : arguments)
        {
            if (DEBUG_ARGUMENT.equals(argument))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Tells whether the game runs from a package of ADR-0310, started by a native launcher of {@code jpackage}.
     *
     * @return {@code true} if the system property {@value #PACKAGE_PROPERTY} is set.
     */
    public static boolean isPackaged()
    {
        return System.getProperty(PACKAGE_PROPERTY) != null;
    }

    /**
     * Private constructor.
     */
    private DesktopLauncher()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates a game for the launcher of a platform.
     *
     * @since 11.0.0
     */
    @FunctionalInterface
    public interface Factory
    {
        /**
         * Creates the game.
         *
         * @param context What the launcher gives the game, its wiring not started.
         * @return The game.
         */
        Showcase create(GameContext context);
    }
}
