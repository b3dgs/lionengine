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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.android.AndroidAudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.audio.SoundCheck;
import com.b3dgs.lionengine.launcher.android.GameActivity;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Plays {@link SoundCheck} on an Android device: a looping OGG Vorbis music and a WAV chime read from the assets of
 * the application, on the {@link AndroidAudioBackend}, with the Android platform and the OpenGL ES 2.0 renderer
 * (REQ-AUDIO-001, REQ-AUDIO-002, REQ-AUDIO-003, REQ-AUDIO-011, REQ-DOC-001, ADR-0117, ADR-0126, ADR-0146).
 *
 * <p>
 * The scene is the one of the desktop example {@code SoundCheckDesktop}, unchanged, and so are its sounds: the task
 * {@code sharedAssets} of the build copies them into the assets of the application, under the folder {@link
 * SoundCheck#FOLDER}, and the scene decodes the OGG music with the same {@code OggVorbisDecoder} as on the desktop.
 * Only the wiring differs: an {@link AssetProvider} rooted at that folder serves the sounds under the same keys, and
 * the audio backend of {@link GameActivity} is an {@link AndroidAudioBackend} on the inbox of the loop, which holds the
 * audio focus while it plays, or a silent backend if the device gives no audio track. The volume keys control the media
 * stream, the stream of the backend.
 * </p>
 *
 * <p>
 * Background: the launch pauses the output of the audio system when the application goes to the background and resumes
 * it when it comes back ({@link Audio#setMasterPaused(boolean)}, ADR-0117, ADR-0146), so that nothing plays in the
 * background and the backend gives the audio focus up. The pause is a lifecycle listener of the platform, told on the
 * GL thread, the thread of the audio system: the activity overrides neither {@code onPause} nor {@code onResume}. The
 * launch leaves the scene and closes the audio backend in {@code onDestroy}, once the loop has stopped.
 * </p>
 *
 * @since 11.0.0
 */
public final class SoundCheckAndroid extends GameActivity
{
    /**
     * Creates the activity.
     */
    public SoundCheckAndroid()
    {
        super();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine - sound check", SoundCheck.WIDTH, SoundCheck.HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withLog(new Log(new AndroidLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        final Resources resources = new Resources(new AssetProvider(getAssets(), SoundCheck.FOLDER));
        return new SoundCheck(context.getAudio(),
                              resources,
                              context.getRenderer().getTextureStore(),
                              context.getWiring().getCommands());
    }
}
