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
package com.b3dgs.lionengine.launcher.web;

import java.util.Locale;

import org.teavm.jso.JSBody;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.web.WebAudioBackend;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.web.WebInput;
import com.b3dgs.lionengine.platform.web.WebPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.resources.web.WebSaves;

/**
 * Launches a game in a web page drawn with WebGL (REQ-PLATFORM-009, ADR-0487, ADR-0545): the whole {@code main} of a
 * web game.
 *
 * <pre>
 * public static void main(String[] args) throws IOException
 * {
 *     final WebFiles files = WebFiles.open("assets");
 *     files.preload(WebLauncher::showProgress);
 *     WebLauncher.launch(LaunchOptions.of("My game", 320, 180), context -&gt; new MyScene(context, files));
 * }
 * </pre>
 *
 * <p>
 * It gives the game the keyboard, the mouse, the touches and the gamepads of the page, the sound output, silent where
 * there is none, and its saves. The page is the one of {@code web/gradle/page}: its canvas is {@value #CANVAS}, and its
 * progress bar {@value #PROGRESS} is taken away when the game starts. When the game stops its loop, the launcher leaves
 * the scenes, stops the sounds, runs the release tasks of the game, then closes the sound output and the devices; the
 * canvas keeps the last frame.
 * </p>
 *
 * <p>
 * The options here: the title and the icon are those of the tab; the logical size, the loop and the log apply as they
 * are; the display request is best effort, the full screen waiting for an action of the player; the name of the saves
 * is the one of {@link WebSaves#openOrOff(String, com.b3dgs.lionengine.Log, int)}, off where the browser keeps nothing;
 * the gamepads are left out as on the desktop.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebLauncher
{
    /** Identifier of the canvas in the page. */
    public static final String CANVAS = "game";
    /** Identifier of the progress bar in the page. */
    public static final String PROGRESS = "progress";

    /**
     * Moves the progress bar of the page, if it has one.
     *
     * @param id The identifier of the bar.
     * @param value The value.
     * @param max The value at the end.
     */
    @JSBody(params =
    {
        "id", "value", "max"
    }, script = "var bar = document.getElementById(id); if (bar) { bar.max = max; bar.value = value; }")
    private static native void setProgress(String id, int value, int max);

    /**
     * Takes an element away, if the page has it.
     *
     * @param id The identifier of the element.
     */
    @JSBody(params = "id", script = "var element = document.getElementById(id); if (element) { element.remove(); }")
    private static native void remove(String id);

    /**
     * Returns the language the player reads the pages in.
     *
     * @return Its code, such as {@code fr}, without the region.
     */
    @JSBody(script = "return (navigator.language || 'en').split('-')[0];")
    private static native String getLanguage();

    /**
     * Shows the files that came in the progress bar of the page, for
     * {@link WebFiles#preload(WebFiles.ProgressListener)}.
     *
     * @param loaded The number of files in memory.
     * @param count The number of files.
     */
    public static void showProgress(int loaded, int count)
    {
        setProgress(PROGRESS, loaded, count);
    }

    /**
     * Runs the game until it ends, on the calling Java thread: this call returns once the loop stopped and everything
     * is released. The default locale is first set to the language of the browser, as the system gives it elsewhere.
     *
     * @param options The options of the game (never {@code null}).
     * @param factory The factory of the game (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the page has no canvas {@value #CANVAS}, or the browser no WebGL.
     * @throws RuntimeException The failure of the game, in its factory or in its loop, once everything is released and
     *             it is written in the log.
     */
    public static void launch(LaunchOptions options, GameFactory factory)
    {
        if (options == null || factory == null)
        {
            throw new IllegalArgumentException("Options and factory must not be null");
        }
        Locale.setDefault(Locale.of(getLanguage()));
        final WebPlatform platform = new WebPlatform(CANVAS,
                                                     options.size().width(),
                                                     options.size().height(),
                                                     options.display(),
                                                     options.log().getSink());
        final GlRenderBackend renderer = new GlRenderBackend(platform, options.shaders());
        final GameLaunch launch = new GameLaunch(options, platform, renderer, System::nanoTime);
        final Inbox inbox = launch.getInbox();
        launch.openStorage(WebSaves::openOrOff);
        try (WebInput input = new WebInput(platform, inbox);
             AudioBackend audio = WebAudioBackend.openOrSilent(inbox, options.log());
             launch)
        {
            launch.setDevice(input);
            if (options.gamepads())
            {
                launch.setGamepads(input);
            }
            launch.setAudioBackend(audio);
            remove(PROGRESS);
            launch.start(factory);
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            // A browser shows nothing of a Java exception that leaves the page.
            options.log().log(LogLevel.ERROR, "The game failed", exception);
            throw exception;
        }
    }

    /**
     * Private constructor.
     */
    private WebLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
