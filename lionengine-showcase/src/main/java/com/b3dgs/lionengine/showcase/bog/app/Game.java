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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.websocket.WebSockets;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Bog and Bone: a real-time strategy game of the showcase, the goblins of a bog town against the skeletons of a
 * barrow on a drowned marsh at dusk (ADR-0272).
 *
 * <p>
 * Seen from above on a map of 64 by 64 cells (grass, mud and moss, black water, crags, forests), each side starts with
 * its town hall and four workers, a gold mine near it and richer mines in the middle. The player selects its units
 * with the mouse (a click, a box, {@code SHIFT}, a double click, groups on the digits) and sends them with the right
 * button: a group takes its own destinations around the point ordered, finds its paths within a budget of each step
 * and walks there kept apart. The view scrolls with the keys and at the edges of the frame; the game hides the system
 * cursor and draws its own. The maps are Mire Crossing, Twin Barrows, or a random marsh made from a seed (ADR-0283).
 * Workers gather gold and wood and build, buildings train, soldiers fight under a fog of war until a side wins
 * (ADR-0284 to ADR-0286); the computer plays the other side at three levels, and the menu shows a demo of two
 * computers (ADR-0287); two players play over the local network or by address (ADR-0288); on Android, the game is
 * played by touch: taps select and order, a held finger draws a box, a moved one drags the view, and the panel shows
 * its tooltips to a held press (ADR-0290).
 * </p>
 *
 * <p>
 * The game owns its images, its maps, its sounds and its two scenes, a menu and a match. The first gamepad plays the
 * menu only: its D-pad chooses, its button {@code A} activates and its button {@code B} goes back.
 * </p>
 *
 * @since 11.0.0
 */
public final class Game extends ShowcaseGame
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = Lens.FRAME_WIDTH;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = Lens.FRAME_HEIGHT;

    /** Name of the game: its package, the folder of its settings file. */
    private static final String NAME = "bog";

    /**
     * Creates the theme of the page files of the game, that of its pause page: the editor launcher of the game gives it
     * to the editor, which shows the pages with it (ADR-0619).
     *
     * @param sheets The sheets to load the font into.
     * @param resources The resources of the game.
     * @return The theme.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the font cannot be read.
     * @since 11.0.0
     */
    public static UiTheme createPagesTheme(SheetGroup sheets, Resources resources)
    {
        return Pause.theme(Assets.loadFont(sheets, resources));
    }

    /**
     * Returns the actions the game declares, those of its default bindings: the editor launcher of the game gives them
     * to the editor, which checks a bindings file of the game against them (ADR-0342).
     *
     * @return The actions.
     * @since 11.0.0
     */
    public static List<Action> getActions()
    {
        return Controls.bindings(new Settings()).getActions();
    }

    /**
     * Returns the tile count of the tileset of each auto-tiling rules file of the game, as the game reads its rules:
     * those of a layer for the tileset of that layer in Mire Crossing, those of the fog for the grid of its sheets. The
     * editor launcher of the game gives them to the editor, which checks the rules files against them (ADR-0342).
     *
     * @param resources The resources of the game.
     * @param textures The texture store that receives the tileset images loaded to count their tiles, released before
     *            the return.
     * @return The tile counts, by the key of the rules file.
     * @since 11.0.0
     */
    public static Map<ResourceKey, Integer> getTileCounts(Resources resources, TextureStore textures)
    {
        return TileCounts.read(resources, textures);
    }

    /**
     * Creates the game with its packaged resources.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @return The game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public static Game create(GameContext context)
    {
        return create(context, Assets.createResources());
    }

    /**
     * Creates the game.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources.
     * @return The game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public static Game create(GameContext context, Resources resources)
    {
        return create(context, resources, context.getClock().nanoTime());
    }

    /**
     * Creates the game with a seed, so that a test plays the same matches each time.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources.
     * @param seed The seed of the matches: a match takes it plus the count of matches played.
     * @return The game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public static Game create(GameContext context, Resources resources, long seed)
    {
        final Game game = new Game(context, resources);
        game.seed = seed;
        game.menu = new MenuScene(game);
        game.play = new PlayScene(game, seed);
        final Runnable input = game.controls::advance;
        game.open(input, game.menu, game.play);
        return game;
    }

    /** The settings. */
    private final Settings settings = new Settings();
    /** The controls. */
    private final Controls controls = new Controls(settings);
    /** The images, the sheets and the maps. */
    private final Assets assets;
    /** The sounds. */
    private final Soundboard sounds;
    /** The cursor. */
    private final Pointer pointer;
    /** The log. */
    private final Log log;
    /** The platform, whose multicast lock a host holds. */
    private final Platform platform;
    /** The time of the sessions: the clock of the loop. */
    private final Clock time;
    /** The line of the chat the player types. */
    private final ChatLine chatLine;
    /** The transports of network play. */
    private Lan lan;
    /** The network session, {@code null} out of network play. */
    private Session session;
    /** The seed of the game. */
    private long seed;
    /** The menu. */
    private MenuScene menu;
    /** The match. */
    private PlayScene play;

    /**
     * Creates the game.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources.
     */
    private Game(GameContext context, Resources resources)
    {
        super(context, resources);
        log = context.getOptions().log();
        platform = context.getPlatform();
        lan = Lan.udp(log);
        time = context.getClock();
        assets = new Assets(resources, getTextures());
        sounds = new Soundboard(resources);
        pointer = new Pointer(platform);
        chatLine = ChatLine.create(this, platform);
        controls.setKeyboard(platform.getCapability(HardwareKeyboard.class));
        setFont(assets.getFont(), Paint.TEXT_LAYER);
    }

    @Override
    public InputState getInput()
    {
        return controls.getInput().getState();
    }

    @Override
    public void enableTouch()
    {
        controls.enableTouch();
    }

    @Override
    public void keepSettings(SaveStore store)
    {
        keep(store, NAME, settings);
        controls.apply(settings);
    }

    /**
     * Attaches the first gamepad slot to the menu: its D-pad chooses, its button {@code A} activates and its button
     * {@code B} goes back. A match takes no gamepad.
     *
     * @param slots The gamepad slots, in order; the first one plays the menu, the others are left unattached.
     */
    @Override
    public void attachGamepads(List<InputDevice> slots)
    {
        if (!slots.isEmpty())
        {
            slots.get(0).attach(getInput());
        }
    }

    @Override
    public void attach(AudioBackend backend)
    {
        sounds.attach(backend);
        attachAudio(sounds.getAudio());
        applyVolumes();
    }

    @Override
    protected void release()
    {
        closeSession();
        sounds.release();
        assets.release();
    }

    /**
     * Applies the volumes of the settings.
     */
    void applyVolumes()
    {
        sounds.setVolumes(settings.getMusic(), settings.getEffects(), Settings.MAX_VOLUME);
    }

    /**
     * Returns the settings.
     *
     * @return The settings.
     */
    Settings getSettings()
    {
        return settings;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    Controls getControls()
    {
        return controls;
    }

    /**
     * Returns the images, the sheets and the maps.
     *
     * @return The assets.
     */
    Assets getAssets()
    {
        return assets;
    }

    /**
     * Returns the sounds.
     *
     * @return The sounds.
     */
    Soundboard getSounds()
    {
        return sounds;
    }

    /**
     * Returns the cursor.
     *
     * @return The cursor.
     */
    Pointer getPointer()
    {
        return pointer;
    }

    /**
     * Returns the log.
     *
     * @return The log.
     */
    Log getLog()
    {
        return log;
    }

    /**
     * Hosts a network match on the default port (ADR-0288): the session of the lobby, its setup from the settings.
     *
     * @return The session.
     * @throws com.b3dgs.lionengine.network.NetworkException If the port cannot be opened.
     */
    Session host()
    {
        closeSession();
        session = Session.host(lan, time, platform, assets.getMaps(), settings, seed);
        return session;
    }

    /**
     * Joins a network match (ADR-0288).
     *
     * @param address The address of the host.
     * @return The session, connecting.
     * @throws com.b3dgs.lionengine.network.NetworkException If no transport can be opened.
     */
    Session join(NetAddress address)
    {
        closeSession();
        session = Session.join(lan, time, assets.getMaps(), settings, address);
        return session;
    }

    /**
     * Closes the network session, if any, and the line of its chat.
     */
    void closeSession()
    {
        chatLine.close();
        if (session != null)
        {
            session.close();
            session = null;
        }
    }

    /**
     * Returns the line of the chat the player types.
     *
     * @return The line, closed out of network play.
     */
    ChatLine getChatLine()
    {
        return chatLine;
    }

    /**
     * Returns the network session.
     *
     * @return The session, {@code null} out of network play.
     */
    Session getSession()
    {
        return session;
    }

    /**
     * Plays the network matches from a web page, which joins a host over WebSocket and cannot host (ADR-0580).
     *
     * @param sockets The connections of the page.
     * @param host The address of the host the page was opened with, empty for none.
     * @param secure {@code true} for a page read over {@code https://}, which reaches encrypted hosts only.
     */
    public void joinFromPage(WebSockets sockets, String host, boolean secure)
    {
        lan = Lan.page(sockets, host, secure, time);
    }

    /**
     * Tells whether the player can type a line: with a keyboard, which a web page played by touch is without.
     *
     * @return {@code true} if a line may be opened.
     */
    boolean canType()
    {
        return controls.canType() && (lan.isLocal() || !controls.isTouch());
    }

    /**
     * Tells whether the network play is offered.
     *
     * @return {@code true} unless the player can neither host nor give the address of a host.
     */
    boolean hasNetwork()
    {
        return lan.isLocal() || canType() || !lan.getLink().isEmpty();
    }

    /**
     * Sets the transports of network play: the UDP sockets of the machine by default, a loopback network in the tests.
     *
     * @param transports The transports.
     */
    void setLan(Lan transports)
    {
        lan = transports;
    }

    /**
     * Returns the transports of network play.
     *
     * @return The transports.
     */
    Lan getLan()
    {
        return lan;
    }

    /**
     * Returns the time of the sessions.
     *
     * @return The clock of the loop.
     */
    Clock getTime()
    {
        return time;
    }

    /**
     * Returns the menu.
     *
     * @return The menu scene.
     */
    MenuScene getMenu()
    {
        return menu;
    }

    /**
     * Returns the match.
     *
     * @return The match scene.
     */
    PlayScene getPlay()
    {
        return play;
    }
}
