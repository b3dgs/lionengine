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
package com.b3dgs.lionengine.showcase.android;

import java.util.Arrays;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.android.AndroidAudioBackend;
import com.b3dgs.lionengine.input.android.AndroidInput;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.android.ApplicationStorage;
import com.b3dgs.lionengine.resources.android.AssetProvider;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.Showcase;

/**
 * Runs a game of the showcase on an Android device: the wiring of {@code DesktopLauncher} for Android (REQ-DOC-001,
 * ADR-0117, ADR-0145, ADR-0153).
 *
 * <p>
 * Each game has its activity, a subclass naming its asset folder, its logical frame and its creation. In
 * {@code onCreate}: the platform in a full window, the frame filling the screen at the largest scale that keeps its
 * aspect in either orientation ({@link DisplayOptions#initialRequest(ScreenMode, int, int)}, ADR-0317), its
 * OpenGL ES renderer, which the game attaches to the platform, the game over an {@link AssetProvider} rooted at the
 * folder of the game, whose files the task {@code showcaseAssets} copied from the desktop resources, an
 * {@link AndroidInput} attached to the input state of the game with its first two gamepad slots as the gamepads of the
 * players, the settings of the game kept in the private files folder of the application
 * ({@link ApplicationStorage#forFilesFolder(android.content.Context)}), the touch controls and the CRT setting of the game, and the {@link AndroidAudioBackend} on the inbox of the
 * loop; without an audio track the game plays silently. The game then runs on the GL thread; the back key goes back in
 * the menus and quits from the main menu, the game stopping its loop, which finishes the activity.
 * </p>
 *
 * <p>
 * Background: the activity overrides neither {@code onPause} nor {@code onResume}; the game wires its audio system with
 * the background audio pause of {@code composition} ({@code GameWiring.attachAudio}, ADR-0147, ADR-0153) and keeps its
 * settings file up to date ({@link Showcase#keepSettings(SaveStore)}, ADR-0193), which the platform tells on the GL
 * thread before {@code onPause} returns and after the resume: the settings are saved, if an option changed, within the
 * 200 ms of ADR-0147 (about 4 ms, ADR-0192). No game of the showcase uses the
 * network, so none holds the multicast lock (ADR-0117 decision 1). The game is released and the audio backend closed in
 * {@code onDestroy}, once the loop has stopped.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ShowcaseActivity extends Activity
{
    /** Asset folder of Neon Rally. */
    public static final String RALLY = "rally";
    /** Asset folder of Pearl Puff. */
    public static final String REEF = "reef";
    /** Asset folder of Fox Hop. */
    public static final String MEADOW = "meadow";
    /** Asset folder of Star Moth. */
    public static final String NEBULA = "nebula";
    /** Asset folder of Grim Hollow. */
    public static final String HOLLOW = "hollow";
    /** Asset folder of Copper Coast. */
    public static final String COAST = "coast";
    /** Asset folder of the files shared by every game, such as the common strings files. */
    public static final String COMMON = "common";

    /** Message logged when the files folder is not available. */
    private static final String NO_SAVES = "No folder for the settings, the game keeps them in memory:";
    /** Message logged without an audio track. */
    private static final String NO_SOUND = "No audio track, the game plays silently:";

    /** The asset folder of the game. */
    private final String folder;
    /** The logical frame width, in pixels. */
    private final int width;
    /** The logical frame height, in pixels. */
    private final int height;
    /** The game, once created. */
    private Showcase game;
    /** The audio backend, {@code null} without an audio track. */
    private AndroidAudioBackend audio;

    /**
     * Creates the activity of a game.
     *
     * @param folder The asset folder of the game.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     */
    protected ShowcaseActivity(String folder, int width, int height)
    {
        super();
        this.folder = folder;
        this.width = width;
        this.height = height;
    }

    /**
     * Creates the game.
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param resources The resources serving the files of the game from the assets, then the files shared by every
     *            game.
     * @param log The log of the game.
     * @return The game.
     */
    protected abstract Showcase create(Platform platform, RenderBackend renderer, Resources resources, Log log);

    /**
     * Creates the platform, its renderer, the game, its input and its audio, and starts the game.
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
                                                             width,
                                                             height,
                                                             DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW,
                                                                                           width,
                                                                                           height),
                                                             log.getSink());
        final Resources resources = new Resources(new AssetProvider(getAssets(), folder),
                                                  new AssetProvider(getAssets(), COMMON));
        final GlRenderBackend renderer = new GlRenderBackend(platform, resources);
        final Showcase created = create(platform, renderer, resources, log);
        keepSettings(created, log);
        final AndroidInput input = new AndroidInput(platform, created.getInbox());
        input.attach(created.getInput());
        created.attachBuiltIn(input);
        created.attachGamepads(Arrays.asList(input.getGamepad(0), input.getGamepad(1)));
        created.enableTouch();
        created.enableCrt();
        audio = openAudio(created.getInbox(), log);
        created.attach(audio);
        game = created;
        created.start();
    }

    /**
     * Keeps the settings of the game in the files folder of the application, read now and saved when the application
     * goes to the background and when a page of the menu is left after a change.
     *
     * @param created The game.
     * @param log The log of the game.
     */
    private void keepSettings(Showcase created, Log log)
    {
        try
        {
            created.keepSettings(new SaveStore(ApplicationStorage.forFilesFolder(this)));
        }
        catch (final IllegalArgumentException exception)
        {
            log.log(LogLevel.WARNING, NO_SAVES, exception);
        }
    }

    /**
     * Opens the audio output.
     *
     * @param inbox The inbox of the loop.
     * @param log The log of the game.
     * @return The audio backend, {@code null} without an audio track.
     */
    private AndroidAudioBackend openAudio(Inbox inbox, Log log)
    {
        AndroidAudioBackend backend = null;
        try
        {
            backend = new AndroidAudioBackend(this, inbox);
        }
        catch (final IllegalStateException exception)
        {
            log.log(LogLevel.WARNING, NO_SOUND, exception);
        }
        return backend;
    }



    /**
     * Releases the game once the activity finishes, which stops its music and releases its images and sounds, then
     * closes the audio backend; the platform stopped the loop before.
     */
    @Override
    protected void onDestroy()
    {
        super.onDestroy();
        if (isFinishing())
        {
            game.close();
            if (audio != null)
            {
                audio.close();
            }
        }
    }

    /**
     * Returns the game, for the device tests.
     *
     * @return The game, once created.
     */
    final Showcase getGame()
    {
        return game;
    }
}
