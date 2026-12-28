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
package com.b3dgs.lionengine.launcher.ios;

import java.io.File;

import org.robovm.apple.dispatch.DispatchQueue;
import org.robovm.apple.foundation.NSPathUtilities;
import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIApplicationDelegateAdapter;
import org.robovm.apple.uikit.UISceneConfiguration;
import org.robovm.apple.uikit.UISceneConnectionOptions;
import org.robovm.apple.uikit.UISceneSession;
import org.robovm.apple.uikit.UIWindow;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.ios.IosAudioBackend;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.ios.IosInput;
import com.b3dgs.lionengine.platform.ios.IosPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Application of a game on iOS: a game extends it, gives its options and its first scene, and is launched with the iOS
 * platform, the OpenGL ES renderer, the touches, keys and gamepads, the sound and its saves (REQ-PLATFORM-008, ADR-0487,
 * ADR-0543).
 *
 * <pre>
 * public final class MyGame extends GameApplication
 * {
 *     public static void main(String[] arguments)
 *     {
 *         launch(arguments, MyGame.class);
 *     }
 *
 *     &#64;Override
 *     protected LaunchOptions createOptions()
 *     {
 *         return LaunchOptions.of("My game", 320, 180)
 *                             .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW));
 *     }
 *
 *     &#64;Override
 *     public Scene create(GameContext context)
 *     {
 *         return new MyScene(context);
 *     }
 * }
 * </pre>
 *
 * <p>
 * The options here: the title and the icon are those of the property list of the application, the gamepads come with
 * the device whatever the options say, and the saves are in the folder {@code Library/Application Support} of the
 * application, which the system backs up. An iOS application never ends itself: when the game stops its loop, it is
 * released and starts again from its first scene. Main thread.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class GameApplication extends UIApplicationDelegateAdapter implements GameFactory
{
    /** Folder of the saves in the folder of the application. */
    private static final String SAVES = "Library/Application Support";

    /**
     * Gives the main thread to iOS, which creates the game and launches it; does not return.
     *
     * @param <T> The type of the game.
     * @param arguments The arguments of the program.
     * @param game The class of the game, with a public constructor without parameter.
     */
    public static <T extends GameApplication> void launch(String[] arguments, Class<T> game)
    {
        UIApplication.main(arguments, null, game);
    }

    /** Window of the game, {@code null} until opened. */
    private UIWindow window;
    /** Platform, {@code null} while no game runs. */
    private IosPlatform platform;
    /** Input. */
    private IosInput input;
    /** Sound. */
    private AudioBackend audio;
    /** Launch of the game. */
    private GameLaunch game;

    /**
     * Creates the application, by the system.
     */
    protected GameApplication()
    {
        super();
    }

    /**
     * Returns the options of the game, asked at each launch.
     *
     * @return The options (never {@code null}).
     */
    protected abstract LaunchOptions createOptions();

    /**
     * Starts the game in a window.
     *
     * @param opened The window.
     */
    final void launch(UIWindow opened)
    {
        window = opened;
        final LaunchOptions options = createOptions();
        final Log log = options.log();
        platform = new IosPlatform(options.size().width(), options.size().height(), options.display(), log.getSink());
        platform.setEndListener(() -> DispatchQueue.getMainQueue().async(this::restart));
        game = new GameLaunch(options,
                              platform,
                              new GlRenderBackend(platform, options.shaders()),
                              System::nanoTime);
        final Inbox inbox = game.getInbox();
        input = new IosInput(platform, inbox);
        game.setDevice(input);
        game.setGamepads(input);
        final File folder = new File(NSPathUtilities.getHomeDirectory(), SAVES);
        game.openStorage((name, sink, readLimit) -> SaveStore.openOrOff(folder, sink, readLimit));
        audio = IosAudioBackend.openOrSilent(inbox, log);
        game.setAudioBackend(audio);
        window.setRootViewController(platform.getController());
        window.makeKeyAndVisible();
        System.out.println("TRACE starting");
        try
        {
            game.start(this);
            System.out.println("TRACE started");
        }
        catch (final Throwable error)
        {
            final java.io.StringWriter text = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(text, true));
            System.out.println("TRACE start failed " + text);
            System.exit(1);
        }
    }

    /**
     * Releases the game, then starts it again.
     */
    private void restart()
    {
        if (platform != null)
        {
            end();
            launch(window);
        }
    }

    /**
     * Releases the game: its scenes and sounds, its input, its sound output, then the platform; no effect if none runs.
     */
    final void end()
    {
        if (platform != null)
        {
            try
            {
                game.close();
            }
            finally
            {
                input.close();
                audio.close();
                platform.close();
                platform = null;
            }
        }
    }

    @Override
    public UISceneConfiguration getConfigurationForConnectingSceneSession(UIApplication application,
                                                                          UISceneSession session,
                                                                          UISceneConnectionOptions options)
    {
        final UISceneConfiguration configuration = new UISceneConfiguration(null, session.getRole());
        configuration.setDelegateClass(GameScene.class);
        return configuration;
    }

    @Override
    public void willTerminate(UIApplication application)
    {
        end();
    }
}
