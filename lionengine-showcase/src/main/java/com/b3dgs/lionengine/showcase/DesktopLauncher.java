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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Runs a game of the showcase on the desktop: a window, the keyboard and the mouse, and Java Sound, on the AWT platform
 * by default or on the LWJGL platform with the launch argument {@value #LWJGL_ARGUMENT} (REQ-DOC-001, ADR-0104,
 * ADR-0112, ADR-0138).
 *
 * <p>
 * The wiring of a desktop game: create the platform with the logical frame size and the first display request (a
 * window twice the frame, {@link DisplayOptions#initialRequest(int, int)}), give the window the title and
 * the icon of the game ({@link GameIcon}, ADR-0187), attach its render backend, create the game,
 * attach the input of the platform to its input state, and open Java Sound on the loop's inbox; without a sound device
 * the game plays silently. The game then runs until the window is closed or the player quits.
 * </p>
 *
 * <p>
 * On the AWT platform ({@value #AWT_ARGUMENT}, the default) the window is drawn by Java 2D, with the keyboard and the
 * mouse of AWT. On the LWJGL platform the window is a GLFW window drawn with OpenGL, with the keyboard and the mouse of
 * GLFW and the gamepads of SDL ({@link Showcase#attachGamepads(java.util.List)}, hot-plug included); a machine
 * without the SDL natives plays without gamepads. Both platforms offer the standard CRT in the settings of the games
 * ({@link Showcase#enableCrt()}), on the GPU on LWJGL and on the CPU on AWT. The LWJGL
 * platform runs the loop on the thread that starts the game, the main thread: launch with the JVM options
 * {@code --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow}, and on macOS
 * {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesktopLauncher
{
    /** Launch argument of the AWT platform, the default. */
    public static final String AWT_ARGUMENT = "--awt";
    /** Launch argument of the LWJGL platform. */
    public static final String LWJGL_ARGUMENT = "--lwjgl";

    /** Message logged without a sound device. */
    private static final String NO_SOUND = "No sound device, the game plays silently:";
    /** Error start: unknown launch argument. */
    private static final String ERROR_ARGUMENT = "Unknown launch argument, expected --awt or --lwjgl: ";

    /**
     * Opens the window and runs a game on the platform the arguments choose.
     *
     * @param arguments The launch arguments: {@value #AWT_ARGUMENT} (the default, also without any argument) or
     *            {@value #LWJGL_ARGUMENT}.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param title The title of the window, the name of the game.
     * @param icon The icon of the window, {@link GameIcon#load(Class)}.
     * @param factory The creation of the game.
     * @throws IllegalArgumentException If an argument is not one of the two.
     * @throws IllegalStateException If the environment has no display, or on LWJGL no OpenGL or GLFW.
     */
    public static void launch(String[] arguments, int width, int height, String title, WindowIcon icon, Factory factory)
    {
        final boolean lwjgl = isLwjgl(arguments);
        final Log log = new Log();
        if (lwjgl)
        {
            LwjglDesktop.run(width, height, title, icon, factory, log);
        }
        else
        {
            AwtDesktop.run(width, height, title, icon, factory, log);
        }
    }

    /**
     * Gives the window of a platform the title and the icon of the game, before the platform starts.
     *
     * @param platform The platform, with the window appearance capability on the desktop.
     * @param title The title of the game.
     * @param icon The icon of the game.
     */
    static void setAppearance(Platform platform, String title, WindowIcon icon)
    {
        final WindowAppearance appearance = platform.getCapability(WindowAppearance.class);
        if (appearance != null)
        {
            appearance.setTitle(title);
            appearance.setIcon(icon);
        }
    }

    /**
     * Tells which platform the launch arguments choose.
     *
     * @param arguments The launch arguments.
     * @return {@code true} for the LWJGL platform, {@code false} for the AWT one.
     * @throws IllegalArgumentException If an argument is not one of the two.
     */
    static boolean isLwjgl(String... arguments)
    {
        boolean lwjgl = false;
        for (final String argument : arguments)
        {
            if (LWJGL_ARGUMENT.equals(argument))
            {
                lwjgl = true;
            }
            else if (!AWT_ARGUMENT.equals(argument))
            {
                throw new IllegalArgumentException(ERROR_ARGUMENT + argument);
            }
        }
        return lwjgl;
    }

    /**
     * Offers the CRT in the settings of the game, opens the sound output, runs the game until it ends and closes the
     * sound output.
     *
     * @param game The game, its input attached.
     * @param log The log of the game.
     */
    static void play(Showcase game, Log log)
    {
        game.enableCrt();
        final JavaSoundBackend audio = openAudio(game.getInbox(), log);
        game.attach(audio);
        try
        {
            game.run();
        }
        finally
        {
            if (audio != null)
            {
                audio.close();
            }
        }
    }

    /**
     * Opens the default sound output.
     *
     * @param inbox The inbox of the loop.
     * @param log The log of the game.
     * @return The audio backend, {@code null} without a sound device.
     */
    private static JavaSoundBackend openAudio(Inbox inbox, Log log)
    {
        JavaSoundBackend audio = null;
        try
        {
            audio = new JavaSoundBackend(inbox);
        }
        catch (final IllegalStateException exception)
        {
            log.log(LogLevel.WARNING, NO_SOUND, exception);
        }
        return audio;
    }

    /**
     * Private constructor.
     */
    private DesktopLauncher()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates a game on a platform.
     *
     * @since 11.0.0
     */
    @FunctionalInterface
    public interface Factory
    {
        /**
         * Creates the game.
         *
         * @param platform The platform, not started; the game attaches the render backend to it.
         * @param renderer The render backend of the platform.
         * @param log The log of the game.
         * @return The game.
         */
        Showcase create(Platform platform, RenderBackend renderer, Log log);
    }
}
