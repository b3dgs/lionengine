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
package com.b3dgs.lionengine.launcher.android;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.android.AndroidAudioBackend;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.android.AndroidInput;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The activity of a game launched on Android (ADR-0487): the game extends it, gives its options and creates its first
 * scene, as with the launchers of the desktop, and the activity does the rest.
 *
 * <pre>
 * public final class MyGameActivity extends GameActivity
 * {
 *     &#64;Override
 *     protected LaunchOptions createOptions()
 *     {
 *         return LaunchOptions.of("My game", 320, 180)
 *                             .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
 *                             .withLog(new Log(new AndroidLogSink()));
 *     }
 *
 *     &#64;Override
 *     public Scene create(GameContext context)
 *     {
 *         return new MyScene(context, new Resources(new AssetProvider(getAssets(), "game")));
 *     }
 * }
 * </pre>
 *
 * <p>
 * In {@code onCreate} it creates the {@link AndroidPlatform} and its OpenGL ES renderer, the {@link AndroidInput} (the
 * keys and the touches as the built-in device, and the gamepads), the {@link AndroidAudioBackend}, silent when no track
 * opens, and the saves, then starts the game, which runs on the GL thread. The volume keys change the volume of the
 * music. The platform follows the lifecycle of the activity by itself, and finishes it when the game stops its loop. In
 * {@code onDestroy}, the loop ended by the platform, it leaves the scenes, stops the sounds, runs the release tasks of
 * the game, then closes the audio backend: also when the system destroys the activity to create it again, which starts
 * a new game.
 * </p>
 *
 * <p>
 * The options here: the title and the icon are not used, Android taking both from the manifest of the application; the
 * logical size, the loop and the log apply as they are; the display request is best effort, a window being the surface
 * inside the system bars; the saves are kept in the private files folder of the application, which is already that of
 * the game, whatever their name is, in memory without a name, and off ({@code SaveStore.isOff()}) when the system
 * gives no folder; the renderer reads the shaders of the custom output filters from the resources of the options
 * ({@link LaunchOptions#shaders()}, ADR-0490), here over the assets of the application, when the game registers them in
 * {@link #create(com.b3dgs.lionengine.composition.GameContext)}.
 * </p>
 *
 * <p>
 * The manifest declares {@code android:configChanges} for the changes the platform handles itself
 * ({@link AndroidPlatform}).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class GameActivity extends Activity implements GameFactory
{
    /** The launch, {@code null} until created. */
    private GameLaunch launch;
    /** The audio backend, silent without an audio track; {@code null} until created. */
    private AudioBackend audio;

    /**
     * Creates the activity.
     */
    protected GameActivity()
    {
        super();
    }

    /**
     * Creates the options of the game, called once in {@code onCreate}.
     *
     * @return The options (never {@code null}).
     */
    protected abstract LaunchOptions createOptions();

    /**
     * Creates everything from the options of the game, then the game, and starts it.
     *
     * @param state The saved state, unused: the game starts again.
     */
    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        final LaunchOptions options = createOptions();
        final Log log = options.log();
        final AndroidPlatform platform = new AndroidPlatform(this,
                                                             options.size().width(),
                                                             options.size().height(),
                                                             options.display(),
                                                             log.getSink());
        final GlRenderBackend renderer = new GlRenderBackend(platform, options.shaders());
        launch = new GameLaunch(options, platform, renderer, System::nanoTime);
        final Inbox inbox = launch.getInbox();
        final AndroidInput input = new AndroidInput(platform, inbox);
        launch.setDevice(input);
        launch.setGamepads(input);
        launch.openStorage((name, sink, readLimit) -> SaveStore.openOrOff(getFilesDir(), sink, readLimit));
        audio = AndroidAudioBackend.openOrSilent(this, inbox, log);
        launch.setAudioBackend(audio);
        launch.start(this);
    }

    /**
     * Releases the game, then closes the audio backend; the platform ended the loop before.
     */
    @Override
    protected void onDestroy()
    {
        super.onDestroy();
        try
        {
            if (launch != null)
            {
                launch.close();
            }
        }
        finally
        {
            if (audio != null)
            {
                audio.close();
            }
        }
    }
}
