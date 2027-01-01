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
package com.b3dgs.lionengine.showcase.hollow.app;

import java.util.List;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuLook;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.StandardOptions;
import com.b3dgs.lionengine.ui.UiActions;

/**
 * The menu, over the picture of the hollow: play, the options and quit, chosen with the arrows, the D-pad of a gamepad
 * or the mouse ({@link ShowcaseMenu}).
 *
 * <p>
 * The main page holds the monsters to slay and the hollow hunted in (the one drawn for the game or a random one) above
 * play, after one empty row. The options page holds the share of the loot, the weather, the display and the volumes
 * (ADR-0188). It leads to the page of the keys of the hunt, each chosen by pressing it (a notch of the mouse wheel for
 * the zoom in and the zoom out too, ADR-0352), and to the page of the CRT filter where the platform offers one. Played
 * by touch, the page of the keys is not offered: there is no key to press. The first gamepad plays the menu (the
 * D-pad, {@code A} to activate, {@code B} to go back).
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Options page. */
    static final int OPTIONS = 1;
    /** Keys page. */
    static final int KEYS = 2;
    /** CRT page, offered with the CRT. */
    static final int CRT = 3;

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 2;
    /** Keys of the texts of the headings of the pages. */
    private static final String[] HEADINGS =
    {
        "page.main", "page.options", "page.keys", "page.crt"
    };
    /** Key of the text of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the text of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 104, 19, 160, 480);
    /** Key of the text of the help line of the game: the keys of the slots are {@code {0}} to {@code {6}}. */
    private static final String HUNT_KEYS = "menu.hunt";
    /** Key of the text of the help line of the shield, above the help line of the game. */
    private static final String GUARD_KEYS = "menu.guard";
    /**
     * Key of the text of the help line of the zoom, above the help line of the shield: its keys are {@code {0}} and
     * {@code {1}}.
     */
    private static final String ZOOM_KEYS = "menu.zoom";
    /** Capacity of the help line of the game. */
    private static final int LINE = 96;
    /** Start of the title, in the first color. */
    private static final String TITLE_START = "GRIM ";
    /** End of the title, in the second color. */
    private static final String TITLE_END = "HOLLOW";
    /** Scale of the title. */
    private static final int TITLE_SCALE = 6;
    /** Top edge of the title, in pixels. */
    private static final int TITLE_Y = 24;
    /** Offset of the shadow of the title, in pixels. */
    private static final int SHADOW = 3;
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 84;
    /** Height of the help line of the zoom, in pixels. */
    private static final int ZOOM_Y = 294;
    /** Height of the help line of the shield, in pixels. */
    private static final int GUARD_Y = 310;
    /** Height of the help line of the game, in pixels. */
    private static final int KEYS_Y = 326;
    /** Height of the help line of the menu, in pixels. */
    private static final int HELP_Y = 342;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF5C5648;
    /** Layer of the backdrop. */
    private static final int BACK_LAYER = 1;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the frame behind the heading and the options. */
    private static final int FRAME_COLOR = 0xFF14100C;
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
        final MenuOption<Game> keysPage = MenuOption.page("option.keys", KEYS);
        return List.of(List.of(MenuOption.value("option.monsters",
                                                g -> Settings.label(g.getSettings().getFoes()),
                                                (g, step) -> g.getSettings().changeFoes(step)),
                               MenuOption.value("option.map",
                                                g -> g.getStrings().get(g.getSettings().getMapKey()),
                                                (g, step) -> g.getSettings().toggleMap()),
                               MenuOption.<Game>action("option.play", Game::showMatch).withGap(),
                               MenuOption.page("option.options", OPTIONS),
                               MenuOption.action("option.quit", Game::quit)),
                       List.of(MenuOption.value("option.loot",
                                                g -> g.getStrings().get(g.getSettings().getLootKey()),
                                                (g, step) -> g.getSettings().changeLoot(step)),
                               MenuOption.value("option.weather",
                                                g -> g.getStrings().get(g.getSettings().getWeatherKey()),
                                                (g, step) -> g.getSettings().toggleWeather()),
                               MenuOption.value("option.hour",
                                                g -> g.getStrings().get(g.getSettings().getHourKey()),
                                                (g, step) -> g.getSettings().toggleNight()),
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
                               StandardOptions.crt(CRT),
                               StandardOptions.language(),
                               keysPage.offeredWhen(g -> !g.getControls().isTouch()),
                               back),
                       List.of(MenuOption.key("option.walk_up", MenuScene::keys, Settings.UP),
                               MenuOption.key("option.walk_down", MenuScene::keys, Settings.DOWN),
                               MenuOption.key("option.walk_left", MenuScene::keys, Settings.LEFT),
                               MenuOption.key("option.walk_right", MenuScene::keys, Settings.RIGHT),
                               MenuOption.key("option.run", MenuScene::keys, Settings.RUN),
                               MenuOption.key("option.swing", MenuScene::keys, Settings.SWING),
                               MenuOption.key("option.bag", MenuScene::keys, Settings.BAG),
                               MenuOption.key("option.zoom_in", MenuScene::keys, Settings.ZOOM_IN),
                               MenuOption.key("option.zoom_out", MenuScene::keys, Settings.ZOOM_OUT),
                               back),
                       StandardOptions.crtPage(back));
    }

    /**
     * Returns the keys of the hunt.
     *
     * @param game The game.
     * @return The keys of its settings.
     */
    private static KeySlots keys(Game game)
    {
        return game.getSettings().getKeys();
    }

    /** The help line of the game, with the keys of the hunt. */
    private final StringBuilder hunt = new StringBuilder(LINE);
    /** The keys of the hunt, by slot, as shown in the help line of the game. */
    private final String[] huntKeys = new String[Settings.KEY_COUNT];
    /** The help line of the zoom, with its keys. */
    private final StringBuilder zoom = new StringBuilder(LINE);
    /** The keys of the zoom in and of the zoom out, as shown in the help line of the zoom. */
    private final String[] zoomKeys = new String[2];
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
              new UiActions(Controls.UP,
                            Controls.DOWN,
                            Controls.LEFT,
                            Controls.RIGHT,
                            Controls.CONFIRM,
                            Controls.BACK,
                            Controls.CLICK),
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, Palette.BONE, DIM,
                           Palette.EMBER),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, FRAME_COLOR, FRAME_ALPHA, FRAME_LAYER),
              pages(),
              PLAY_ROW);

        describe();
    }

    /**
     * Writes the help lines of the game and of the zoom from the keys of the hunt, in the language of the player.
     */
    private void describe()
    {
        final Game game = getGame();
        final KeySlots keys = keys(game);
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            huntKeys[slot] = keys.getLabel(slot);
        }
        hunt.setLength(0);
        game.getStrings().append(hunt, HUNT_KEYS, huntKeys);
        zoomKeys[0] = keys.getLabel(Settings.ZOOM_IN);
        zoomKeys[1] = keys.getLabel(Settings.ZOOM_OUT);
        zoom.setLength(0);
        game.getStrings().append(zoom, ZOOM_KEYS, zoomKeys);
        revision = game.getStrings().getRevision();
    }

    @Override
    protected void play(Cue cue)
    {
        getGame().getSounds().playMenu();
    }

    @Override
    protected void onKeyBound()
    {
        final Game game = getGame();
        game.getControls().apply(game.getSettings());
        describe();
    }

    /**
     * Binds the key pressed, or a notch of the mouse wheel turned while a key of the zoom is captured: the zoom slots
     * take the wheel besides the keys, the others only keys, as a notch is never held (ADR-0352).
     */
    @Override
    protected boolean capture(MenuInput input, KeySlots keys, int slot)
    {
        final int code = input.getState().getPressedCode();
        final boolean zoomSlot = slot == Settings.ZOOM_IN || slot == Settings.ZOOM_OUT;
        final boolean wheel = zoomSlot && KeySlots.isWheel(code);
        if (wheel)
        {
            keys.set(slot, code);
            input.stopCapture();
        }
        return wheel || super.capture(input, keys, slot);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        final CommandBuffer commands = game.getCommands();
        final Assets assets = game.getAssets();
        assets.getBackdrop().draw(commands).position(0.0F, 0.0F).layer(BACK_LAYER);
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START,
                       TITLE_END,
                       center + SHADOW,
                       (double) TITLE_Y + SHADOW,
                       TITLE_SCALE,
                       FRAME_COLOR,
                       FRAME_COLOR);
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, Palette.BONE, Palette.BLOOD);
        final GameStrings strings = game.getStrings();
        final int page = getPage();
        text.drawCentered(strings.get(HEADINGS[page]), center, HEADING_Y, 1, Palette.ASH);
        drawFrame(assets.getWhite());
        drawOptions(MENU_LAYER);
        if (page == MAIN && !game.getControls().isTouch())
        {
            if (revision != strings.getRevision())
            {
                describe();
            }
            text.drawCentered(zoom, center, ZOOM_Y, 1, Palette.BONE);
            text.drawCentered(strings.get(GUARD_KEYS), center, GUARD_Y, 1, Palette.BONE);
            text.drawCentered(hunt, center, KEYS_Y, 1, Palette.BONE);
        }
        final int color = isCapturing() ? Palette.EMBER : Palette.ASH;
        text.drawCentered(getHelp(page == MAIN ? HELP_MAIN : HELP), center, HELP_Y, 1, color);
        game.renderCursor(Cursor.ARROW);
    }
}
