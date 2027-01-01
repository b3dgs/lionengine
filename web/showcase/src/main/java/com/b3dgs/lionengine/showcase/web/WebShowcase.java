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
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.teavm.jso.JSBody;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.web.WebLauncher;
import com.b3dgs.lionengine.network.web.BrowserWebSockets;
import com.b3dgs.lionengine.platform.web.WebLogSink;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.ShowcaseSetup;
import com.b3dgs.lionengine.showcase.bog.app.Game;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;

/**
 * Runs the games of the showcase, unchanged, in a web page: the one the address names, {@code ?arg=fox-hop}, or
 * the launcher that shows them all when it names none (REQ-DOC-001, REQ-PLATFORM-009, ADR-0554, ADR-0634).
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
    /** Folder of the files of the launcher. */
    private static final String LAUNCHER = "launcher";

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
     * Leaves the page once the launcher is quit: back to the page that linked it, or the launcher again where none did.
     * The length of the history does not tell: it counts the games played from the launcher too.
     */
    @JSBody(script = "if (document.referrer) { history.back(); } else { location.reload(); }")
    private static native void leaveLauncher();

    /**
     * Opens the page of a game, the other parameters of the address kept. A browser may keep this page as it is, its
     * loop ended, and show it again when the player comes back from the game: it is loaded again then.
     *
     * @param game The identifier of the game.
     */
    @JSBody(params = "game",
            script = "window.addEventListener('pageshow', function(e) { if (e.persisted) { location.reload(); } });"
                     + "var page = new URL(location.href); page.searchParams.set('arg', game); location.assign(page.href);")
    private static native void open(String game);

    /**
     * Opens a page of another site in a new tab, or in this one when the browser refuses a new tab.
     *
     * @param address The address of the page.
     */
    @JSBody(params = "address",
            script = "var tab = window.open(address, '_blank');"
                     + "if (tab) { tab.opener = null; } else { location.assign(address); }")
    private static native void openPage(String address);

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
     * @param arguments The identifier of the game, none for the launcher, then the address of a host to join in Bog and
     *            Bone.
     * @throws IOException If the server does not give the files.
     */
    public static void main(String[] arguments) throws IOException
    {
        final CatalogGame game = arguments.length > 0 ? CatalogGame.find(arguments[0]) : null;
        if (game == null)
        {
            choose();
        }
        else
        {
            play(game, arguments.length > 1 ? arguments[1] : "");
        }
    }

    /**
     * Shows the launcher, then opens the page of the game chosen.
     *
     * @throws IOException If the server does not give the files.
     */
    private static void choose() throws IOException
    {
        final AtomicReference<com.b3dgs.lionengine.showcase.launcher.app.Game> launcher = new AtomicReference<>();
        launch(com.b3dgs.lionengine.showcase.launcher.app.Game.TITLE, LAUNCHER, (context, resources) ->
        {
            launcher.set(com.b3dgs.lionengine.showcase.launcher.app.Game.create(context,
                                                                                resources,
                                                                                List.of(CatalogGame.values())));
            launcher.get().setBrowser(WebShowcase::openPage);
            return launcher.get();
        });
        final CatalogGame chosen = launcher.get().getChosen();
        if (chosen == null)
        {
            leaveLauncher();
        }
        else
        {
            open(chosen.getIdentifier());
        }
    }

    /**
     * Runs a game, then leaves its page.
     *
     * @param game The game.
     * @param host The address of a host to join, empty for none.
     * @throws IOException If the server does not give the files.
     */
    private static void play(CatalogGame game, String host) throws IOException
    {
        launch(game.getTitle(), game.getFolder(), (context, resources) ->
        {
            final Showcase showcase = WebGames.create(game, context, resources);
            if (showcase instanceof Game bog)
            {
                bog.joinFromPage(new BrowserWebSockets(), host, isSecure());
            }
            return showcase;
        });
        leave();
    }

    /**
     * Loads the files of a game or of the launcher and runs it until it ends.
     *
     * @param title The title of the page.
     * @param folder The folder of its files.
     * @param factory Creates it.
     * @throws IOException If the server does not give the files.
     */
    private static void launch(String title, String folder, Factory factory) throws IOException
    {
        final WebFiles files = openFiles(folder);
        final WebFiles common = openFiles(COMMON);
        common.preload(WebLauncher::showProgress);
        files.preload(WebLauncher::showProgress);

        final LaunchOptions options = LaunchOptions.of(title, WebGames.WIDTH, WebGames.HEIGHT)
                                                   .withStorage(ShowcaseSetup.STORAGE)
                                                   .withShaders(new Resources(common))
                                                   .withLog(new Log(new WebLogSink()));
        WebLauncher.launch(options, context ->
        {
            final Showcase showcase = factory.create(context, new Resources(files, common));
            if (isTouchFirst())
            {
                showcase.enableTouch();
            }
            return ShowcaseSetup.prepare(showcase, context);
        });
    }

    /**
     * Opens the files of a folder of the page.
     *
     * @param folder The folder.
     * @return The files.
     * @throws IOException If the server does not give their list.
     */
    private static WebFiles openFiles(String folder) throws IOException
    {
        return WebFiles.open("assets/" + folder);
    }

    /**
     * Private constructor.
     */
    private WebShowcase()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates what the page runs.
     */
    @FunctionalInterface
    private interface Factory
    {
        /**
         * Creates the game or the launcher.
         *
         * @param context What the page gives.
         * @param resources The files of the game or of the launcher, then the common ones.
         * @return It.
         */
        Showcase create(GameContext context, Resources resources);
    }
}
