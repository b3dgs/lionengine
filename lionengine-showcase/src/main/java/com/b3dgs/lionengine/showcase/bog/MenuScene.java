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
package com.b3dgs.lionengine.showcase.bog;

import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuActions;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuLook;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.StandardOptions;

/**
 * The menu, over the picture of the marsh at dusk: play, the options and quit, chosen with the arrows, the D-pad of a
 * gamepad or the mouse (ADR-0272, "Menus, options and settings"; {@link ShowcaseMenu}).
 *
 * <p>
 * The main page holds the settings of a match above play, after one empty row: the faction of the player, the computer
 * and the map (Mire Crossing, Twin Barrows or a random one). The options page holds the fog (off, explored, full), then
 * the standard options of the other games: the display, the resolution, the volumes, the language, the CRT where
 * the platform offers it and the keys. It leads to the page of the keys of a match (the scroll and the pause), each
 * chosen by pressing it, and to the page of the CRT filter. Played by touch, the page of the keys is not offered. The
 * pages of network play are those of the {@link Lobby} (ADR-0288). The first gamepad plays the menu (the D-pad,
 * {@code A} to activate, {@code B} to go back). The menu theme plays, and the game draws its arrow over the menu.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Bone white, the color of the texts. */
    static final int BONE = 0xFFE6DEC6;
    /** Ember, the color of what is chosen. */
    static final int EMBER = 0xFFE8A040;
    /** Ash, the color of the headings and the help. */
    static final int ASH = 0xFF8C8698;
    /** Color of an option that does not apply. */
    static final int DIM = 0xFF5C566A;
    /** Options page. */
    static final int OPTIONS = 1;
    /** Keys page. */
    static final int KEYS = 2;
    /** CRT page, offered with the CRT. */
    static final int CRT = 3;
    /** The page of network play (ADR-0288). */
    static final int NETWORK = 4;
    /** The page of the games found on the local network (ADR-0288). */
    static final int JOIN = 5;
    /** The lobby of a network match (ADR-0288). */
    static final int ROOM = 6;

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 3;
    /** Keys of the texts of the headings of the pages. */
    private static final String[] HEADINGS =
    {
        "page.main", "page.options", "page.keys", "page.crt", "page.network", "page.join", "page.lobby"
    };
    /** Key of the text of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the text of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** The help line while a line is typed (ADR-0288). */
    private static final String HELP_TYPING = "lobby.help_typing";
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 104, 19, 160, 480);
    /** Key of the text of the help line of the game: the keys of the slots are its arguments. */
    private static final String PLAY_KEYS = "menu.play";
    /** Capacity of the help line of the game. */
    private static final int LINE_CAPACITY = 128;
    /** Top of the title image, in pixels. */
    private static final int TITLE_Y = 26;
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 84;
    /** Height of the help line of the game, in pixels. */
    private static final int KEYS_Y = 322;
    /** Height of the help line of the menu, in pixels. */
    private static final int HELP_Y = 338;
    /** Layer of the backdrop. */
    private static final int BACK_LAYER = 1;
    /** Layer of the title. */
    private static final int TITLE_LAYER = 2;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the frame behind the heading and the options. */
    private static final int FRAME_COLOR = 0xFF16131E;
    /** Opacity of the frame. */
    private static final float FRAME_ALPHA = 0.6F;
    /** Layer of the frame, over the background and under the fills of the options. */
    private static final int FRAME_LAYER = Assets.TEXT_LAYER - 2;

    /**
     * Lists the options of every page: the CRT row and its page are offered where the platform has the CRT, the keys
     * row and its page with a keyboard, which the launcher tells after the creation of the game.
     *
     * @return The options of each page.
     */
    private static List<List<MenuOption<Game>>> pages()
    {
        final MenuOption<Game> back = StandardOptions.back();
        final MenuOption<Game> play = MenuOption.action("option.play", g -> g.getPlay().start(false));
        final MenuOption<Game> keysPage = MenuOption.page("option.keys", KEYS);
        return List.of(List.of(MenuOption.value("option.faction",
                                                g -> g.getStrings().get(g.getSettings().getFaction().getKey()),
                                                (g, step) -> g.getSettings().toggleFaction()),
                               MenuOption.value("option.computer",
                                                g -> g.getStrings().get(g.getSettings().getComputer().getKey()),
                                                (g, step) -> g.getSettings().changeComputer(step)),
                               MenuOption.value("option.map",
                                                g -> g.getStrings().get(g.getSettings().getMap().getKey()),
                                                (g, step) -> g.getSettings().changeMap(step)),
                               play.withGap(),
                               MenuOption.action("option.demo", g -> g.getPlay().start(true)),
                               MenuOption.page("option.network", NETWORK),
                               MenuOption.page("option.options", OPTIONS),
                               MenuOption.action("option.quit", Game::quit)),
                       List.of(MenuOption.value("option.fog",
                                                g -> g.getStrings().get(g.getSettings().getFog().getKey()),
                                                (g, step) -> g.getSettings().changeFog(step)),
                               StandardOptions.display(),
                               StandardOptions.resolution(),
                               MenuOption.value("option.music",
                                                g -> Settings.label(g.getSettings().getMusic()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().changeMusic(step);
                                                    g.applyVolumes();
                                                }),
                               MenuOption.value("option.effects",
                                                g -> Settings.label(g.getSettings().getEffects()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().changeEffects(step);
                                                    g.applyVolumes();
                                                }),
                               StandardOptions.language(),
                               StandardOptions.crt(CRT),
                               keysPage.offeredWhen(g -> !g.getControls().isTouch()),
                               back),
                       List.of(MenuOption.key("option.scroll_up", MenuScene::keys, Settings.UP),
                               MenuOption.key("option.scroll_down", MenuScene::keys, Settings.DOWN),
                               MenuOption.key("option.scroll_left", MenuScene::keys, Settings.LEFT),
                               MenuOption.key("option.scroll_right", MenuScene::keys, Settings.RIGHT),
                               MenuOption.key("option.pause", MenuScene::keys, Settings.PAUSE),
                               back),
                       StandardOptions.crtPage(back),
                       Lobby.network(back),
                       Lobby.join(back),
                       Lobby.room(back));
    }

    /**
     * Returns the keys of the game.
     *
     * @param game The game.
     * @return The keys of its settings.
     */
    private static KeySlots keys(Game game)
    {
        return game.getSettings().getKeys();
    }

    /** The pages of network play. */
    private final Lobby lobby;
    /** The help line of the game, with the keys of a match. */
    private final StringBuilder line = new StringBuilder(LINE_CAPACITY);
    /** The keys of a match, by slot, as shown in the help line of the game. */
    private final String[] playKeys = new String[Settings.KEY_COUNT];
    /** The revision of the texts of the help line of the game. */
    private int revision;

    /**
     * Creates the menu, on its main page once it is entered.
     *
     * @param game The game.
     */
    MenuScene(Game game)
    {
        super(game,
              game.getControls().getInput(),
              new MenuActions(Controls.UP,
                              Controls.DOWN,
                              Controls.LEFT,
                              Controls.RIGHT,
                              Controls.CONFIRM,
                              Controls.BACK,
                              Controls.CLICK),
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, BONE, DIM, EMBER),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, FRAME_COLOR, FRAME_ALPHA, FRAME_LAYER),
              pages(),
              PLAY_ROW);

        lobby = new Lobby(game);
        describe();
    }

    /**
     * Writes the help line of the game from the keys of a match, in the language of the player.
     */
    private void describe()
    {
        final Game game = getGame();
        final KeySlots keys = game.getSettings().getKeys();
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            playKeys[slot] = keys.getLabel(slot);
        }
        line.setLength(0);
        game.getStrings().append(line, PLAY_KEYS, playKeys);
        revision = game.getStrings().getRevision();
    }

    @Override
    protected void play(Cue cue)
    {
        final int sound = switch (cue)
        {
            case MOVE -> Soundboard.MENU_MOVE;
            case CHOICE -> Soundboard.MENU_CHOICE;
            default -> Soundboard.MENU_BACK;
        };
        getGame().getSounds().play(sound);
    }

    /**
     * Leaves a page: the search stops with the page of the games found, and the lobby is left with its page.
     */
    @Override
    protected void onLeave(int left)
    {
        if (left == JOIN)
        {
            lobby.stopSearch();
        }
        else if (left == ROOM)
        {
            lobby.leave();
        }
    }

    @Override
    protected void onKeyBound()
    {
        final Game game = getGame();
        game.getControls().apply(game.getSettings());
        describe();
    }

    @Override
    public void enter()
    {
        super.enter();
        getGame().getSounds().playMenuMusic();
    }

    @Override
    public void update(double stepSeconds)
    {
        refresh();
        if (!lobby.update(stepSeconds, getPage()))
        {
            advance(stepSeconds);
        }
        getGame().getSounds().update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        final CommandBuffer commands = game.getCommands();
        final Assets assets = game.getAssets();
        final Image backdrop = assets.getBackdrop();
        commands.add(backdrop.getTexture(),
                     backdrop.getTextureX(),
                     backdrop.getTextureY(),
                     backdrop.getWidth(),
                     backdrop.getHeight())
                .position(0.0F, 0.0F)
                .layer(BACK_LAYER);
        final Image title = assets.getTitle();
        final int left = (Game.WIDTH - title.getWidth()) / 2;
        commands.add(title.getTexture(),
                     title.getTextureX(),
                     title.getTextureY(),
                     title.getWidth(),
                     title.getHeight())
                .position((float) left, TITLE_Y)
                .layer(TITLE_LAYER);
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        final GameStrings strings = game.getStrings();
        final int page = getPage();
        text.drawCentered(strings.get(HEADINGS[page]), center, HEADING_Y, 1, ASH);
        drawFrame(assets.getSprites().getSpeck());
        drawOptions(MENU_LAYER);
        lobby.render(text, page);
        if (page == MAIN && !game.getControls().isTouch())
        {
            if (revision != strings.getRevision())
            {
                describe();
            }
            text.drawCentered(line, center, KEYS_Y, 1, BONE);
        }
        String help = page == MAIN ? HELP_MAIN : HELP;
        if (lobby.isTyping())
        {
            help = HELP_TYPING;
        }
        text.drawCentered(getHelp(help), center, HELP_Y, 1, isCapturing() ? EMBER : ASH);
        final Controls controls = game.getControls();
        game.getPointer()
            .render(commands,
                    assets.getSprites().getCursor(),
                    Pointer.ARROW,
                    controls.getPointerX(),
                    controls.getPointerY(),
                    controls.isPointerInside());
    }

    /**
     * Returns the pages of network play.
     *
     * @return The lobby.
     */
    Lobby getLobby()
    {
        return lobby;
    }
}
