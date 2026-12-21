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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuActions;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.showcase.MenuWidgets;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pause page of a match (ADR-0272, "Menus, options and settings"; ADR-0283): {@code RESUME} and {@code QUIT},
 * which goes back to the main menu, over the world dimmed, and between them {@code SURRENDER} (ADR-0286), which
 * defeats the side of the player at the next step. The page is a
 * {@code ui} screen of the menu helpers of the showcase (ADR-0225), created each time the match pauses, on the runtime
 * thread, its first option chosen, and closed when it resumes; {@code ESC} or the key of the pause resumes.
 */
final class Pause implements UiListener
{
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 168, 19, 330, 450);
    /** Key of the text of the heading. */
    private static final String HEADING = "page.pause";
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 140;
    /** Color of the veil over the world. */
    private static final int VEIL = 0xA00A080E;
    /** Layer of the veil, over the world, under the texts. */
    private static final int VEIL_LAYER = Assets.TEXT_LAYER - 2;
    /** Layer of the fills of the options, under their texts. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;

    /** The game. */
    private final Game game;
    /** The input of the screen. */
    private final MenuUi pad;
    /** The options of the page. */
    private final List<List<MenuOption<Game>>> rows;
    /** The screen, while a match is shown. */
    private UiScreen screen;
    /** The widgets of the page. */
    private MenuWidgets<Game, MenuOption<Game>> pages;

    /**
     * Creates the pause page.
     *
     * @param game The game.
     */
    Pause(Game game)
    {
        this.game = game;
        pad = new MenuUi(game.getControls().getInput(),
                         new MenuActions(Controls.UP,
                                         Controls.DOWN,
                                         Controls.LEFT,
                                         Controls.RIGHT,
                                         Controls.CONFIRM,
                                         Controls.BACK,
                                         Controls.CLICK));
        final MenuOption<Game> resume = MenuOption.action("option.resume", g -> g.getPlay().resume());
        final MenuOption<Game> surrender = MenuOption.action("option.surrender", g -> g.getPlay().surrender());
        rows = List.of(List.of(resume, surrender, MenuOption.action("option.quit", Game::showMenu)),
                       List.of(resume, surrender, MenuOption.action("option.leave", g -> g.getPlay().leave())));
    }

    /**
     * Shows the page, its first option chosen: creates its screen, on the runtime thread.
     */
    void show()
    {
        show(false);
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
        screen = new UiScreen(MenuUi.theme(game.getAssets().getFont(),
                                           LAYOUT.scale(),
                                           MenuScene.BONE,
                                           MenuScene.DIM,
                                           MenuScene.EMBER),
                              game.getAssets().getCache(),
                              game.getTextures());
        pages = new MenuWidgets<>(game, screen, LAYOUT, LAYOUT.getTop(game.getAssets().getFont()), rows,
                                  option -> false);
        screen.setListener(this);
        screen.open(pages.get(network ? 1 : 0));
    }

    /**
     * Updates the page for a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        pages.refresh();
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
        text.drawCentered(game.getStrings().get(HEADING), Lens.X + Lens.WIDTH / 2.0, HEADING_Y, 2, MenuScene.EMBER);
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
        return page == null ? "" : pages.getOption(page.getFocus()).getLabel(game);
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
        pages.getOption(widget).action().accept(game, game.getMenu());
    }

    @Override
    public void onBack(Page shown)
    {
        game.getSounds().play(Soundboard.MENU_BACK);
        game.getPlay().resume();
    }
}
