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
package com.b3dgs.lionengine.examples.android;

import java.util.Collections;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.android.AndroidAudioBackend;
import com.b3dgs.lionengine.examples.audio.SoundCheck;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Plays {@link SoundCheck} on an Android device: a looping OGG Vorbis music and a WAV chime read from the assets of
 * the application, on the {@link AndroidAudioBackend}, with the Android platform and the OpenGL ES 2.0 renderer
 * (REQ-AUDIO-001, REQ-AUDIO-002, REQ-AUDIO-003, REQ-DOC-001, ADR-0117, ADR-0126).
 *
 * <p>
 * The scene is the one of the desktop example {@code SoundCheckDesktop}, unchanged, and so are its sounds: the task
 * {@code sharedAssets} of the build copies them into the assets of the application, under the folder
 * {@link SoundCheck#FOLDER}, and the scene decodes the OGG music with the same {@code OggVorbisDecoder} as on the
 * desktop. Only the wiring differs: an {@link AssetProvider} rooted at that folder serves the sounds under the same
 * keys, and the audio backend is an {@link AndroidAudioBackend} on the inbox of the loop, which holds the audio focus
 * while it plays. The volume keys control the media stream, the stream of the backend.
 * </p>
 *
 * <p>
 * Background: the activity pauses the output of the audio system when it is paused and resumes it when it is resumed
 * ({@link Audio#setMasterPaused(boolean)}, ADR-0117), so that nothing plays in the background and the backend gives
 * the audio focus up. It does so after {@code super.onPause()} and before {@code super.onResume()}, when the platform
 * has parked the loop on the GL thread, so that the audio system, used on the runtime thread, is never used by two
 * threads at once. The scene and the audio backend are released in {@code onDestroy}, once the loop has stopped.
 * </p>
 *
 * @since 11.0.0
 */
public final class SoundCheckAndroid extends Activity
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /** The scenes, the sound check being active once the loop has started. */
    private SceneManager scenes;
    /** The audio system of the scene. */
    private Audio audio;
    /** The audio backend, closed when the activity finishes. */
    private AndroidAudioBackend audioBackend;
    /** {@code true} while the activity paused the output of the audio system. */
    private boolean audioPaused;

    /**
     * Creates the activity.
     */
    public SoundCheckAndroid()
    {
        super();
    }

    /**
     * Creates the platform, its renderer, the loop, the audio backend on its inbox, the scene over the assets, and
     * starts the game.
     *
     * @param state The saved state, unused: the game starts again.
     */
    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        final Log log = new Log(new AndroidLogSink());
        final AndroidPlatform platform = new AndroidPlatform(this,
                                                             SoundCheck.WIDTH,
                                                             SoundCheck.HEIGHT,
                                                             new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                                                null,
                                                                                null,
                                                                                ScalingPolicy.FIT,
                                                                                Collections.emptyList()),
                                                             log.getSink());
        final Resources resources = new Resources(new AssetProvider(getAssets(), SoundCheck.FOLDER));
        final GlRenderBackend backend = new GlRenderBackend(platform, resources);
        platform.attach(backend);
        final CommandBuffer commands = new CommandBuffer(SoundCheck.WIDTH, SoundCheck.HEIGHT, COMMANDS);
        final SceneManager manager = new SceneManager();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, manager, (alpha, delta) ->
        {
            commands.clear();
            manager.render(alpha, delta);
            backend.present(commands);
        });
        audioBackend = new AndroidAudioBackend(this, loop.getInbox());
        audio = new Audio(audioBackend);
        manager.switchTo(new SoundCheck(audio, resources, backend.getTextureStore(), commands));
        scenes = manager;
        platform.start(loop, loop.getInbox());
    }

    /**
     * Pauses the output of the audio system once the platform has paused the loop.
     */
    @Override
    protected void onPause()
    {
        super.onPause();
        audio.setMasterPaused(true);
        audioPaused = true;
    }

    /**
     * Resumes the output of the audio system before the platform resumes the loop.
     */
    @Override
    protected void onResume()
    {
        if (audioPaused)
        {
            audio.setMasterPaused(false);
            audioPaused = false;
        }
        super.onResume();
    }

    /**
     * Exits the scene once the activity finishes, which stops the music and releases the sounds, then closes the audio
     * backend; the platform stopped the loop before.
     */
    @Override
    protected void onDestroy()
    {
        super.onDestroy();
        if (isFinishing())
        {
            scenes.clear();
            audioBackend.close();
        }
    }
}
