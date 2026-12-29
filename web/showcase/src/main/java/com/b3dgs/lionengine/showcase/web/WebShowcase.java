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
package com.b3dgs.lionengine.showcase.web;

import java.io.IOException;

import org.teavm.jso.JSBody;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.web.WebLauncher;
import com.b3dgs.lionengine.network.web.BrowserWebSockets;
import com.b3dgs.lionengine.platform.web.WebLogSink;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.ShowcaseSetup;
import com.b3dgs.lionengine.showcase.bog.app.Game;

/**
 * Runs the games of the showcase, unchanged, in a web page: the one the address names, {@code ?arg=fox-hop}, or Fox Hop
 * (REQ-DOC-001, REQ-PLATFORM-009, ADR-0554).
 *
 * <p>
 * Only the wiring is of the web: {@link WebLauncher} opens the canvas, the devices and the sound, and the files of the
 * game are beside the page. The buttons of the touch screen show where the first pointer of the device is a finger.
 * </p>
 *
 * <p>
 * Bog and Bone joins the match of a computer over WebSocket (ADR-0580): {@code ?arg=bog-and-bone&arg=wss://host} opens
 * it with the address of its host.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebShowcase
{
    /** Folder of the files shared by every game. */
    private static final String COMMON = "common";

    /**
     * Tells whether the page is used with a finger first.
     *
     * @return {@code true} on a phone or a tablet.
     */
    @JSBody(script = "return window.matchMedia('(pointer: coarse)').matches;")
    private static native boolean isTouchFirst();

    /**
     * Leaves the page once the game is quit: back to the page the player came from, or the menu of the game again in a
     * tab opened for it.
     */
    @JSBody(script = "if (history.length > 1) { history.back(); } else { location.reload(); }")
    private static native void leave();

    /**
     * Tells whether the page is read over an encrypted connection.
     *
     * @return {@code true} over {@code https://}.
     */
    @JSBody(script = "return location.protocol === 'https:';")
    private static native boolean isSecure();

    /**
     * Starts the page.
     *
     * @param arguments The name of the game, none for Fox Hop, then the address of a host to join in Bog and Bone.
     * @throws IOException If the server does not give the files.
     */
    public static void main(String[] arguments) throws IOException
    {
        final WebGame game = WebGame.find(arguments.length > 0 ? arguments[0] : "");
        final WebFiles files = open(game.getFolder());
        final WebFiles common = open(COMMON);
        common.preload(WebLauncher::showProgress);
        files.preload(WebLauncher::showProgress);

        final LaunchOptions options = LaunchOptions.of(game.getTitle(), WebGame.WIDTH, WebGame.HEIGHT)
                                                   .withStorage(ShowcaseSetup.STORAGE)
                                                   .withShaders(new Resources(common))
                                                   .withLog(new Log(new WebLogSink()));
        WebLauncher.launch(options, context ->
        {
            final String host = arguments.length > 1 ? arguments[1] : "";
            return create(game, context, new Resources(files, common), host);
        });
        leave();
    }

    /**
     * Opens the files of a folder of the page.
     *
     * @param folder The folder.
     * @return The files.
     * @throws IOException If the server does not give their list.
     */
    private static WebFiles open(String folder) throws IOException
    {
        return WebFiles.open("assets/" + folder);
    }

    /**
     * Creates a game and gives it what the launcher opened.
     *
     * @param game The game.
     * @param context What the launcher gives.
     * @param resources The files of the game.
     * @param host The address of a host to join, empty for none.
     * @return Its first scene.
     */
    private static Scene create(WebGame game, GameContext context, Resources resources, String host)
    {
        final Showcase showcase = game.create(context, resources);
        if (showcase instanceof Game bog)
        {
            bog.joinFromPage(new BrowserWebSockets(), host, isSecure());
        }
        if (isTouchFirst())
        {
            showcase.enableTouch();
        }
        return ShowcaseSetup.prepare(showcase, context);
    }

    /**
     * Private constructor.
     */
    private WebShowcase()
    {
        throw new UnsupportedOperationException();
    }
}
