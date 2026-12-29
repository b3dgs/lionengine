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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.Pages;
import com.b3dgs.lionengine.ui.file.PagesContent;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The pause page of a match (real-time-strategy.md, "Menus and settings"; ADR-0283): {@code RESUME} and {@code QUIT},
 * which goes back to the main menu, over the world dimmed, and between them {@code SURRENDER} (ADR-0286), which
 * defeats the side of the player at the next step. The options, their places and the keys of their texts are in the
 * page file {@code pages/pause.json} (ADR-0619), which the editor opens; its page is created each time the match
 * pauses, in the language of the player, on the runtime thread, its first option chosen, and closed when it resumes;
 * {@code ESC} or the key of the pause resumes.
 */
final class Pause implements UiListener
{
    /** The file of the page: its options, their places and their texts. */
    private static final ResourceKey PAGES = new ResourceKey("pages/pause.json");
    /** Id of the page in its file. */
    private static final String PAGE = "pause";
    /** Id of the option that leaves a match alone. */
    private static final String QUIT = "quit";
    /** Id of the option that leaves a network match. */
    private static final String LEAVE = "leave";
    /** Scale of the options. */
    private static final int SCALE = 2;
    /** Key of the text of the heading. */
    private static final String HEADING = "page.pause";
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 140;
    /** Color of the veil over the world. */
    private static final int VEIL = 0xA00A080E;
    /** Layer of the veil, over the world, under the texts. */
    private static final int VEIL_LAYER = Paint.TEXT_LAYER - 2;
    /** Layer of the fills of the options, under their texts. */
    private static final int MENU_LAYER = Paint.TEXT_LAYER - 1;

    /** The game. */
    private final Game game;
    /** The input of the screen. */
    private final MenuUi pad;
    /** The page, read from its file. */
    private final PagesDefinition definition;
    /** The screen, while a match is shown. */
    private UiScreen screen;

    /**
     * Creates the theme of the options, that the editor shows the page with too.
     *
     * @param font The font of the game.
     * @return The theme.
     */
    static UiTheme theme(BitmapFont font)
    {
        return MenuUi.theme(font, SCALE, Paint.BONE, Paint.DIM, Paint.EMBER);
    }

    /**
     * Creates the pause page.
     *
     * @param game The game.
     */
    Pause(Game game)
    {
        this.game = game;
        pad = new MenuUi(game.getControls().getInput(),
                         new UiActions(Controls.UP,
                                       Controls.DOWN,
                                       Controls.LEFT,
                                       Controls.RIGHT,
                                       Controls.CONFIRM,
                                       Controls.BACK,
                                       Controls.CLICK));
        definition = game.getAssets().loadPages(PAGES);
    }

    /**
     * Shows the pause page: {@code RESUME}, {@code SURRENDER}, {@code QUIT}; in network play {@code RESUME},
     * {@code SURRENDER}, {@code LEAVE}, the match going on behind it (ADR-0288).
     *
     * @param network {@code true} in network play.
     */
    void show(boolean network)
    {
        close();
        screen = new UiScreen(theme(game.getAssets().getFont()), game.getAssets().getCache(), game.getTextures());
        final Pages pages = definition.create(screen, new PagesContent().setStrings(game.getStrings().getTable()));
        pages.getWidget(QUIT, Widget.class).setVisible(!network);
        pages.getWidget(LEAVE, Widget.class).setVisible(network);
        final Page page = pages.getPage(PAGE);
        page.layout();
        screen.setListener(this);
        screen.open(page);
    }

    /**
     * Updates the page for a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        pad.update(screen, stepSeconds);
    }

    /**
     * Draws the page over the world.
     *
     * @param commands The command buffer, the whole frame as its viewport.
     * @param shapes The shapes.
     */
    void render(CommandBuffer commands, Shapes shapes)
    {
        shapes.color(VEIL).layer(VEIL_LAYER);
        shapes.fillRectangle(commands, Lens.X, Lens.Y, Lens.WIDTH, Lens.HEIGHT);
        final GameText text = game.getText();
        text.drawCentered(game.getStrings().get(HEADING), Lens.X + Lens.WIDTH / 2.0, HEADING_Y, 2, Paint.EMBER);
        screen.render(commands, MENU_LAYER);
    }

    /**
     * Returns the label of the option chosen, for the tests.
     *
     * @return The label, in the language of the player.
     */
    String getChosen()
    {
        final Page page = screen.getPage();
        return page == null ? "" : page.getFocus().getLabel().toString();
    }

    /**
     * Hides the page: closes its screen, on the runtime thread.
     */
    void close()
    {
        if (screen != null)
        {
            screen.close();
            screen = null;
        }
    }

    @Override
    public void onFocused(Widget widget)
    {
        game.getSounds().play(Soundboard.MENU_MOVE);
    }

    @Override
    public void onActivated(Widget widget)
    {
        game.getSounds().play(Soundboard.MENU_CHOICE);
        switch (widget.getId())
        {
            case "resume" -> game.getPlay().resume();
            case "surrender" -> game.getPlay().surrender();
            case QUIT, LEAVE -> game.showMenu();
            default -> throw new IllegalStateException("Option without action: " + widget.getId());
        }
    }

    @Override
    public void onBack(Page shown)
    {
        game.getSounds().play(Soundboard.MENU_BACK);
        game.getPlay().resume();
    }
}
