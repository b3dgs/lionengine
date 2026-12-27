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
package com.b3dgs.lionengine.launcher.lwjgl;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.glfw.GlfwInput;
import com.b3dgs.lionengine.input.sdl.SdlGamepads;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Launches a game in a GLFW window drawn with OpenGL (ADR-0487, ADR-0490): the whole {@code main} of a desktop game.
 *
 * <pre>
 * public static void main(String[] args)
 * {
 *     LwjglLauncher.launch(LaunchOptions.of("My game", 320, 180), context -&gt; new MyScene(context));
 * }
 * </pre>
 *
 * <p>
 * It gives the game the keyboard and the mouse of the window, the gamepads of SDL, Java Sound, silent without a sound
 * device, and its saves; a machine without the SDL natives plays without gamepads, as does a game whose options leave
 * them out ({@link LaunchOptions#withGamepads(boolean)}), and SDL is then not loaded. When the window is closed or the
 * game stops its loop, it leaves the scenes, stops the sounds, runs the release tasks of the game, then closes the
 * sound output and the gamepads.
 * </p>
 *
 * <p>
 * The options here: the title and the icon are those of the window (the icon is ignored where the system has none per
 * window, macOS and Wayland); the logical size, the loop and the log apply as they are; the display request is best
 * effort, a standard output filter always being drawn; the name of the saves is the folder of
 * {@link SaveStore#openOrOff(String, Log, int)}, off when it cannot be used; the renderer reads the shaders of the
 * custom output filters from {@link LaunchOptions#shaders()} (ADR-0490), when the game registers them in its factory.
 * </p>
 *
 * <p>
 * On macOS, start the JVM with {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class LwjglLauncher
{
    /**
     * Opens the window and runs the game until it ends, on the calling thread, which must be the main thread: this call
     * returns once the window is closed and everything is released.
     *
     * @param options The options of the game (never {@code null}).
     * @param factory The factory of the game (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If GLFW or OpenGL cannot start: no display, natives missing for the system, or on
     *             macOS a thread that is not the first one.
     * @throws RuntimeException The failure of the game, in its factory or in its loop, once everything is released.
     */
    public static void launch(LaunchOptions options, GameFactory factory)
    {
        if (options == null || factory == null)
        {
            throw new IllegalArgumentException("Options and factory must not be null");
        }
        final Log log = options.log();
        final LwjglPlatform platform = new LwjglPlatform(options.size().width(),
                                                         options.size().height(),
                                                         options.display(),
                                                         log.getSink());
        final GlRenderBackend renderer = new GlRenderBackend(platform, options.shaders());
        final GameLaunch launch = new GameLaunch(options, platform, renderer, System::nanoTime);
        final Inbox inbox = launch.getInbox();
        launch.setDevice(new GlfwInput(platform, inbox));
        launch.openStorage(SaveStore::openOrOff);
        try (SdlGamepads gamepads = openGamepads(options, platform, inbox);
             AudioBackend audio = JavaSoundBackend.openOrSilent(inbox, log);
             launch)
        {
            if (gamepads != null)
            {
                launch.setGamepads(gamepads);
            }
            launch.setAudioBackend(audio);
            launch.start(factory);
        }
    }

    /**
     * Opens the gamepads the options ask for. Without them, no class of the SDL adapter is loaded.
     *
     * @param options The options of the game.
     * @param platform The platform, told the focus changes.
     * @param inbox The inbox of the loop.
     * @return The gamepads, {@code null} when the options leave them out.
     * @throws IllegalArgumentException If the gamepads are asked for without a platform or an inbox.
     */
    static SdlGamepads openGamepads(LaunchOptions options, Platform platform, Inbox inbox)
    {
        return options.gamepads() ? SdlGamepads.openOrNone(platform, inbox, options.log()) : null;
    }

    /**
     * Private constructor.
     */
    private LwjglLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
