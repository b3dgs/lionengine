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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The panel of a match (ADR-0272, "Panel"; REQ-UI-007, REQ-UI-008, ADR-0276, ADR-0281, ADR-0285): the play screen of
 * its own beside the menu's, in three {@link UiScreen}s that read one {@link UiInput} filled from the {@link Controls}
 * at each step, all with the font of the game.
 *
 * <ul>
 * <li>The <b>frame</b>: the top bar and the side panel drawn with the nine-slice frame of dark stone and bone, with the
 * texture of the HUD over it ({@link Assets#getHud()}), two
 * labels whose screen tells when the pointer is over them.</li>
 * <li>The <b>card</b>: the resources bar ({@link Tally}) and the selection area ({@link Card}), drawn without an image;
 * a click on an icon of several units selects that unit alone, a click on an icon of a queue cancels it.</li>
 * <li>The <b>deck</b>: the commands ({@link Deck}), 3 by 3 image buttons in the four looks of the buttons. The fixed
 * command keys are the shortcut codes of their buttons, so that a key and a click give the same order through the
 * screen; {@code ESC}, which the game keeps for leaving a targeting, acts on the panel when the page shown has a
 * command bound to it ({@link #escape()}).</li>
 * </ul>
 *
 * <p>
 * The update returns {@code true} while the pointer is over the panel or the top bar, or in a gesture of the panel:
 * the pointer then never reaches the world. The screens are created when a match is shown and closed with it, on the
 * runtime thread; they own their images and shapes until then.
 * </p>
 */
final class Panel implements UiListener
{
    /** Layer of the fills and icons of the card; its texts above, its tooltip on the two layers after. */
    static final int CARD_LAYER = Minimap.MARK_LAYER + 1;
    /** Layer of the fills and icons of the deck; its texts above, its tooltip on the two layers after. */
    static final int DECK_LAYER = CARD_LAYER + 4;
    /** The command keys, in the order of their codes. */
    private static final Action[] KEYS =
    {
        Controls.MOVE,
        Controls.STOP,
        Controls.ATTACK,
        Controls.ATTACK_MOVE,
        Controls.GATHER,
        Controls.RETURN,
        Controls.BUILD,
        Controls.HALL,
        Controls.FARM,
        Controls.BARRACKS,
        Controls.WORKER
    };
    /** The shortcut codes of the command keys: the character codes of their letters. */
    private static final int[] CODES =
    {
        'M', 'S', 'A', 'D', 'G', 'R', 'B', 'H', 'F', 'K', 'W'
    };

    /** The game. */
    private final Game game;
    /** The input of the screens, filled at each step. */
    private final UiInput input = new UiInput();
    /** The screen of the frame, while a match is shown. */
    private UiScreen frame;
    /** The screen of the resources bar and the selection area, while a match is shown. */
    private UiScreen cardScreen;
    /** The screen of the commands, while a match is shown. */
    private UiScreen deckScreen;
    /** The resources bar. */
    private Tally tally;
    /** The selection area. */
    private Card card;
    /** The commands. */
    private Deck deck;
    /** {@code true} to act on the command bound to {@code ESC} at the next update. */
    private boolean escape;
    /** {@code true} in a demo: the resources of both sides. */
    private boolean demo;
    /** The match of the update. */
    private Match match;
    /** The selection of the update. */
    private Selection selection;
    /** The orders of the update. */
    private Commands commands;

    /**
     * Creates the panel, closed.
     *
     * @param game The game.
     */
    Panel(Game game)
    {
        this.game = game;
    }

    /**
     * Creates the screens of a match and their pages, on the runtime thread.
     *
     * @param faction The faction of the player.
     */
    void open(Faction faction)
    {
        close();
        final Assets assets = game.getAssets();
        frame = new UiScreen(Looks.frameTheme(assets.getFont()), assets.getPanelCache(), game.getTextures());
        final Page bands = new Page(frame);
        final Label top = new Label("top", "");
        top.setBounds(0, 0, Game.WIDTH, Lens.Y);
        bands.add(top);
        final Label side = new Label("side", "");
        side.setBounds(0, Lens.Y, Lens.X, Lens.HEIGHT);
        bands.add(side);
        frame.open(bands);
        cardScreen = new UiScreen(Looks.cardTheme(assets.getFont()), assets.getPanelCache(), game.getTextures());
        cardScreen.setTooltipBounds(0, 0, Game.WIDTH, Game.HEIGHT);
        cardScreen.setListener(this);
        final Page area = new Page(cardScreen);
        tally = new Tally(area, game.getStrings());
        card = new Card(area, game.getStrings());
        cardScreen.open(area);
        deckScreen = new UiScreen(Looks.deckTheme(assets.getFont()), assets.getPanelCache(), game.getTextures());
        deckScreen.setTooltipBounds(0, 0, Game.WIDTH, Game.HEIGHT);
        deckScreen.setListener(this);
        deck = new Deck(deckScreen, faction, game.getStrings());
        escape = false;
    }

    /**
     * Closes the screens, on the runtime thread. Idempotent.
     */
    void close()
    {
        if (frame != null)
        {
            frame.close();
            cardScreen.close();
            deckScreen.close();
            frame = null;
            cardScreen = null;
            deckScreen = null;
        }
    }

    /**
     * Updates the screens with the pointer and the command keys of the step, on the match and the selection shown.
     *
     * @param shown The match.
     * @param chosen The selection of the player.
     * @param orders The orders of the player.
     * @param controls The input.
     * @param seconds The step, in seconds.
     * @return {@code true} while the pointer is over the panel or the top bar, or in a gesture of the panel.
     */
    boolean update(Match shown, Selection chosen, Commands orders, Controls controls, double seconds)
    {
        match = shown;
        selection = chosen;
        commands = orders;
        fill(controls);
        final boolean overFrame = frame.update(input, seconds);
        final boolean overCard = cardScreen.update(input, seconds);
        final boolean overDeck = deckScreen.update(input, seconds);
        input.clearShortcuts();
        escape = false;
        return overFrame || overCard || overDeck;
    }

    /**
     * Shows the match and the selection at the end of a step: the resources, the selection area and the page of the
     * commands, so that the next update and the frame read them.
     *
     * @param shown The match.
     * @param chosen The selection of the player.
     */
    void show(Match shown, Selection chosen)
    {
        final int player = shown.getPlayer();
        tally.show(shown.getSide(player), demo ? shown.getSide(Side.COUNT + 1 - player) : null, shown.getTime());
        card.show(shown, chosen, player);
        deck.show(shown, chosen, player);
    }

    /**
     * Fills the input of the screens: the pointer, its primary button, and the shortcut codes of the command keys
     * pressed, {@code ESC} first when asked, at most {@value UiInput#MAX_SHORTCUTS}. A finger lifted is flagged outside
     * the frame at the step of its release, so the pointer of that step is inside, where the finger left it, so that a
     * tap activates the widget under it (ADR-0290), as {@code MenuUi} does for the menus.
     *
     * @param controls The input of the game.
     */
    private void fill(Controls controls)
    {
        final boolean lifted = controls.wasReleased(Controls.CLICK);
        input.setPointer(controls.getPointerX(),
                         controls.getPointerY(),
                         controls.isPointerInside() || lifted,
                         !controls.isTouch());
        input.setPrimary(controls.wasPressed(Controls.CLICK),
                         controls.isDown(Controls.CLICK),
                         controls.wasReleased(Controls.CLICK));
        input.clearShortcuts();
        if (escape)
        {
            input.addShortcut(Deck.ESCAPE);
        }
        for (int i = 0; i < KEYS.length && input.getShortcutCount() < UiInput.MAX_SHORTCUTS; i++)
        {
            if (controls.wasPressed(KEYS[i]))
            {
                input.addShortcut(CODES[i]);
            }
        }
    }

    /**
     * Acts on the command bound to {@code ESC} at the next update, when the page shown has one: the back of the build
     * page, the cancel of a site.
     *
     * @return {@code true} if the panel takes the key.
     */
    boolean escape()
    {
        escape = deck != null && deck.hasEscape();
        return escape;
    }

    /**
     * Shows the resources of both sides, as a demo does (batch 5), or of the player only.
     *
     * @param both {@code true} for both sides.
     */
    void setDemo(boolean both)
    {
        demo = both;
    }

    /**
     * Draws the frame, the resources bar, the selection area and the commands with their tooltips.
     *
     * @param buffer The command buffer, the whole frame as its viewport.
     */
    void render(CommandBuffer buffer)
    {
        frame.render(buffer, View.FRAME_LAYER);
        final Image hud = game.getAssets().getHud();
        buffer.add(hud.getTexture(), hud.getTextureX(), hud.getTextureY(), hud.getWidth(), hud.getHeight())
              .position(0.0F, 0.0F)
              .layer(View.FRAME_LAYER);
        cardScreen.render(buffer, CARD_LAYER);
        deckScreen.render(buffer, DECK_LAYER);
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (widget.getPage().getScreen() == deckScreen)
        {
            deck.activate(widget, match, selection, commands);
        }
        else
        {
            final int unit = card.getUnitIndex(widget);
            final int slot = card.getQueueIndex(widget);
            if (unit >= 0)
            {
                selection.only(match, card.getUnit(unit));
            }
            else if (slot >= 0)
            {
                commands.cancelTrain(match, card.getBuilding(), slot);
            }
        }
    }

    /**
     * Returns the resources bar.
     *
     * @return The bar, {@code null} before the first match.
     */
    Tally getTally()
    {
        return tally;
    }

    /**
     * Returns the selection area.
     *
     * @return The area, {@code null} before the first match.
     */
    Card getCard()
    {
        return card;
    }

    /**
     * Returns the commands.
     *
     * @return The commands, {@code null} before the first match.
     */
    Deck getDeck()
    {
        return deck;
    }

    /**
     * Returns the screen of the commands.
     *
     * @return The screen, {@code null} while closed.
     */
    UiScreen getDeckScreen()
    {
        return deckScreen;
    }

    /**
     * Returns the screen of the resources bar and the selection area.
     *
     * @return The screen, {@code null} while closed.
     */
    UiScreen getCardScreen()
    {
        return cardScreen;
    }
}
