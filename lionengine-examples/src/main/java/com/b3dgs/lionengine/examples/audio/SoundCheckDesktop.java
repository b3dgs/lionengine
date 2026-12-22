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
package com.b3dgs.lionengine.examples.audio;

import java.util.Collections;
import java.util.function.Function;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Plays {@link SoundCheck} in a desktop window: a looping OGG Vorbis music and a WAV chime read from the files packaged
 * with the classes, on the Java Sound backend, with the AWT platform and renderer (REQ-AUDIO-002, REQ-DOC-001,
 * ADR-0070, ADR-0073, ADR-0126).
 *
 * <p>
 * The sounds are packaged in the folder {@link SoundCheck#FOLDER} next to the scene class; a stream provider serves
 * each one under its key ({@code SoundFiles}). The audio backend is opened on the inbox of the loop, so that the ends
 * of the voices are delivered on the runtime thread; it is closed once the loop has stopped and the scene has released
 * its sounds. The Android example {@code SoundCheckAndroid} runs the same scene and the same files with
 * {@code AndroidAudioBackend} and the assets of the application instead. Close the window to stop the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class SoundCheckDesktop
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /**
     * Private constructor.
     */
    private SoundCheckDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game: a platform with its renderer attached, the Java Sound backend on the inbox of the loop, the
     * scene and the loop, ready to run.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display; without sound line the game is silent.
     */
    public static Game create(Log log)
    {
        return create(log, inbox -> JavaSoundBackend.openOrSilent(inbox, log));
    }

    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        create(new Log()).run();
    }

    /**
     * Creates the game on an audio backend, for the tests.
     *
     * @param log The log of the game.
     * @param audio Opens the audio backend on the inbox of the loop.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    static Game create(Log log, Function<Inbox, AudioBackend> audio)
    {
        final AwtPlatform platform = new AwtPlatform(SoundCheck.WIDTH,
                                                     SoundCheck.HEIGHT,
                                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                                        null,
                                                                        null,
                                                                        ScalingPolicy.FIT,
                                                                        Collections.emptyList()),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        return Game.wire(platform, backend, log, audio);
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The desktop platform, with the renderer attached.
     * @param loop The game loop.
     * @param scenes The scenes, the sound check being active once the loop has started.
     * @param scene The scene of the sound check.
     * @param audio The audio backend, closed by {@link #run()}.
     * @since 11.0.0
     */
    public record Game(AwtPlatform platform, GameLoop loop, SceneManager scenes, SoundCheck scene, AudioBackend audio)
    {
        /**
         * Wires the game on a platform and its renderer: the scene draws into a command buffer that the render
         * callback clears, fills and presents each frame, and plays on the audio backend opened on the inbox of the
         * loop.
         *
         * @param platform The desktop platform.
         * @param backend The renderer attached to the platform.
         * @param log The log of the game.
         * @param opener Opens the audio backend on the inbox of the loop.
         * @return The game.
         */
        static Game wire(AwtPlatform platform, RenderBackend backend, Log log, Function<Inbox, AudioBackend> opener)
        {
            final CommandBuffer commands = new CommandBuffer(SoundCheck.WIDTH, SoundCheck.HEIGHT, COMMANDS);
            final SceneManager scenes = new SceneManager();
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, scenes, (alpha, delta) ->
            {
                commands.clear();
                scenes.render(alpha, delta);
                backend.present(commands);
            });
            final AudioBackend audio = opener.apply(loop.getInbox());
            final SoundCheck scene = new SoundCheck(new Audio(audio),
                                                    SoundFiles.createResources(),
                                                    backend.getTextureStore(),
                                                    commands);
            scenes.switchTo(scene);
            return new Game(platform, loop, scenes, scene, audio);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then exits the scene, which stops the music and
         * releases the sounds, and closes the audio backend. The scene is cleared on the calling thread once the
         * runtime thread has ended.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            scenes.clear();
            audio.close();
        }
    }
}
