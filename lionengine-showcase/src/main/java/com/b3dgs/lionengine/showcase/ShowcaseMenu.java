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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The menu of a game of the showcase: pages of options ({@link MenuOption}) played with the directions, a gamepad,
 * the mouse or a finger (REQ-UI-001 to REQ-UI-005, ADR-0225).
 *
 * <p>
 * The directions choose an option and change its value, a held direction repeats, the confirmation activates it and
 * the way back returns to the previous page, or quits from the main page ({@link #MAIN}); the mouse chooses the option
 * under the pointer and a click activates it. A key option waits for the next key pressed (the way back cancels). An
 * option that does not apply is dimmed and skipped, one the platform does not offer is not shown. The options are the
 * widgets of a {@code ui} screen ({@link MenuWidgets}), made when the menu is entered, and again when a language chosen
 * is written with another font ({@link ScriptFonts}). The settings of the game are
 * saved each time a page is left.
 * </p>
 *
 * <p>
 * In a language read from right to left ({@link Language#isRightToLeft()}) the screen and its frame are mirrored
 * (REQ-UI-011, ADR-0627): the labels at the right, the values at the left, and the left direction goes to the next
 * value. The option of the language keeps its directions, so that a player who goes through the languages is not sent
 * back by the first of these.
 * </p>
 *
 * <p>
 * A game extends this class with its pages and its look, and draws its menu: its background and title, then
 * {@link #drawFrame(Image)}, {@link #drawOptions(int)} and the text of {@link #getHelp(String)}. It plays its sounds
 * in {@link #play(Cue)}. Runtime thread only.
 * </p>
 *
 * @param <G> The type of the game.
 * @since 11.0.0
 */
public abstract class ShowcaseMenu<G extends ShowcaseGame> implements Scene, UiListener
{
    /** The main page: the first one, shown when the menu is entered; the way back quits from it. */
    public static final int MAIN = 0;

    /** Key of the text of the help line while a key is captured, the label of the key option its argument. */
    private static final String CAPTURE = "menu.capture";

    /** The game. */
    private final G game;
    /** The input of the game. */
    private final MenuInput input;
    /** The input of the screen. */
    private final MenuUi pad;
    /** The look of the options. */
    private final MenuLook look;
    /** The frame behind the heading and the options. */
    private final MenuFrame frame;
    /** The options of each page. */
    private final List<List<MenuOption<G>>> rows;
    /** The rank of the option of the main page chosen when the menu is entered. */
    private final int first;
    /** The screen of the options, created when the menu is entered, on the runtime thread, closed with the scene. */
    private UiScreen screen;
    /** The widgets of the pages. */
    private MenuWidgets<G, MenuOption<G>> pages;
    /** The font of the script of the screen, {@code null} for the one of the look. */
    private BitmapFont script;
    /** Page shown. */
    private int page = MAIN;
    /** Help line while a key is captured, built when the capture starts. */
    private String prompt = "";

    /**
     * Creates the menu, on its main page once it is entered.
     *
     * @param game The game.
     * @param input The input of the game.
     * @param actions The actions that play the menu.
     * @param look The look of the options.
     * @param frame The frame behind the heading and the options.
     * @param rows The options of each page, in their order on screen, the main page first.
     * @param first The rank of the option of the main page chosen when the menu is entered.
     */
    protected ShowcaseMenu(G game,
                           MenuInput input,
                           UiActions actions,
                           MenuLook look,
                           MenuFrame frame,
                           List<List<MenuOption<G>>> rows,
                           int first)
    {
        super();

        this.game = game;
        this.input = input;
        pad = new MenuUi(input, actions);
        this.look = look;
        this.frame = frame;
        this.rows = rows;
        this.first = first;
    }

    /**
     * Plays the sound of an event of the menu.
     *
     * @param cue The event.
     */
    protected abstract void play(Cue cue);

    /**
     * Called when a page is left, by the way back or because another page is shown. Does nothing by default.
     *
     * @param left The rank of the page left.
     */
    protected void onLeave(int left)
    {
        // Nothing to stop by default
    }

    /**
     * Called when a key option has bound the key pressed: the game takes its bindings again. Does nothing by default.
     */
    protected void onKeyBound()
    {
        // No bindings to take again by default
    }

    /**
     * Binds the key pressed at this step, if any, to the slot of the key option that waits for it.
     *
     * @param captured The input, capturing.
     * @param keys The keys of the settings of the game.
     * @param slot The key slot of the option.
     * @return {@code true} if a key was bound.
     */
    protected boolean capture(MenuInput captured, KeySlots keys, int slot)
    {
        return captured.capture(keys, slot);
    }

    /**
     * Opens a page, its first option chosen.
     *
     * @param next The rank of the page.
     */
    public final void open(int next)
    {
        game.saveSettings();
        screen.open(pages.get(next));
        page = next;
    }

    /**
     * Goes back to the page the current one was opened from, its option that opened this page chosen, or quits from
     * the main page.
     */
    public final void back()
    {
        game.saveSettings();
        onLeave(page);
        if (page == MAIN)
        {
            game.quit();
        }
        else
        {
            screen.closePage();
            page = pages.getIndex(screen.getPage());
        }
    }

    /**
     * Waits for the next key pressed, to bind it to a key option.
     *
     * @param option The key option.
     */
    public final void startCapture(MenuRow<G> option)
    {
        prompt = game.getStrings().append(new StringBuilder(), CAPTURE, option.getLabel(game)).toString();
        input.startCapture();
    }

    /**
     * Tells whether a key option waits for the next key pressed: it is the one chosen, while a key is captured.
     *
     * @param option The option.
     * @return {@code true} if it shows {@code ...}.
     */
    public final boolean isWaiting(MenuOption<G> option)
    {
        return option.key() != null && input.isCapturing() && option.equals(getSelected());
    }

    @Override
    public void enter()
    {
        script = getScript();
        create();
        screen.setListener(this);
        page = MAIN;
        pages.open(screen, MAIN, rows.get(MAIN).get(first));
    }

    /**
     * Returns the font of the script of the current language.
     *
     * @return The font, {@code null} for the one of the look.
     */
    private BitmapFont getScript()
    {
        final GameText text = game.getText();
        return text == null ? null : text.getMenuFont(game.getStrings().getLanguage(), look.layout().scale());
    }

    /**
     * Creates the screen and its pages, none opened, with the font of the current language.
     */
    private void create()
    {
        final MenuLayout layout = look.layout();
        final BitmapFont font = script == null ? look.font() : script;
        final int scale = script == null ? layout.scale() : 1;
        screen = new UiScreen(MenuUi.theme(font, scale, look.normal(), look.dim(), look.marker()),
                              look.cache(),
                              game.getTextures());
        pages = new MenuWidgets<>(game, screen, layout, layout.getTop(look.font()), rows, this::isWaiting);
        followDirection();
    }

    /**
     * Mirrors the screen in a language read from right to left, and only there.
     */
    private void followDirection()
    {
        final boolean mirrored = game.getStrings().getLanguage().isRightToLeft();
        if (mirrored && !screen.isMirrored())
        {
            screen.setMirror(game.getCommands().getLogicalWidth());
        }
        else if (!mirrored && screen.isMirrored())
        {
            screen.removeMirror();
        }
    }

    /**
     * Creates the screen again when the current language is written with another font, on the page and the option it
     * showed.
     */
    private void followScript()
    {
        final BitmapFont wanted = getScript();
        if (screen != null && wanted != script)
        {
            script = wanted;
            final MenuOption<G> home = pages.getOption(pages.get(MAIN).getFocus());
            final MenuOption<G> chosen = getSelected();
            screen.close();
            create();
            pad.prime(screen);
            pages.open(screen, MAIN, home);
            if (page != MAIN)
            {
                pages.open(screen, page, chosen);
            }
            screen.setListener(this);
        }
    }

    @Override
    public void update(double stepSeconds)
    {
        refresh();
        advance(stepSeconds);
    }

    /**
     * Shows the game in the options: those the platform offers and those that apply.
     */
    protected final void refresh()
    {
        pages.refresh();
    }

    /**
     * Plays the menu for a step: binds the key pressed while a key option waits for it, else moves the choice,
     * changes a value or activates an option from the input.
     *
     * @param stepSeconds The step, in seconds.
     */
    protected final void advance(double stepSeconds)
    {
        if (input.isCapturing())
        {
            final MenuOption<G> selected = getSelected();
            final MenuOption.Key<G> key = selected == null ? null : selected.key();
            if (key != null && capture(input, key.keys().apply(game), key.slot()))
            {
                onKeyBound();
                play(Cue.CHOICE);
            }
        }
        else
        {
            pad.update(screen, stepSeconds);
            final int now = pages.getIndex(screen.getPage());
            if (now != page)
            {
                game.saveSettings();
                play(Cue.BACK);
                onLeave(page);
                page = now;
            }
            followScript();
            if (screen != null)
            {
                followDirection();
            }
        }
    }

    @Override
    public final void onFocused(Widget widget)
    {
        play(Cue.MOVE);
    }

    @Override
    public final void onActivated(Widget widget)
    {
        play(Cue.CHOICE);
        final MenuOption<G> option = pages.getOption(widget);
        if (option.action() != null)
        {
            option.action().accept(game, this);
        }
        else if (option.key() != null)
        {
            startCapture(option);
        }
    }

    @Override
    public final void onStepped(Widget widget, int direction)
    {
        play(Cue.MOVE);
        final MenuOption<G> option = pages.getOption(widget);
        if (pad.isActivation() && option.action() != null)
        {
            option.action().accept(game, this);
        }
        else
        {
            option.change().accept(game, isTurned(option) ? -direction : direction);
        }
    }

    /**
     * Tells whether the direction of a change, exchanged by the mirror, is exchanged back.
     *
     * @param option The option changed.
     * @return {@code true} on the option of the language, when a direction and not an activation changes it.
     */
    private boolean isTurned(MenuOption<G> option)
    {
        return screen.isMirrored() && !pad.isActivation() && StandardOptions.isLanguage(option);
    }

    @Override
    public final void onBack(Page shown)
    {
        back();
    }

    @Override
    public void exit()
    {
        game.saveSettings();
        if (screen != null)
        {
            screen.close();
            screen = null;
        }
    }

    /**
     * Draws the frame behind the heading and the options of the page shown.
     *
     * @param white The image of a white pixel, tinted and stretched.
     */
    protected final void drawFrame(Image white)
    {
        frame.draw(game.getCommands(), white, getFrameLeft(), pages.getBottom(page));
    }

    /**
     * Draws the frame behind the heading and the options of the page shown, with the first cell of a sheet of white
     * pixels.
     *
     * @param white The sheet.
     */
    protected final void drawFrame(SpriteSheet white)
    {
        frame.draw(game.getCommands(), white, getFrameLeft(), pages.getBottom(page));
    }

    /**
     * Returns the left edge of the frame as it is drawn.
     *
     * @return The left edge, in pixels.
     */
    private int getFrameLeft()
    {
        return mirrorX(frame.getLeft(), frame.getRight() - frame.getLeft());
    }

    /**
     * Returns where a menu draws what it places beside its options.
     *
     * @param x The left edge in a language read from left to right, in pixels.
     * @param width The width, {@code 0} for a point, in pixels.
     * @return The left edge on the other side of the frame in a language read from right to left, else {@code x}.
     */
    protected final int mirrorX(int x, int width)
    {
        return screen.mirrorX(x, width);
    }

    /**
     * Draws the options of the page shown.
     *
     * @param layer The layer of the fills of the options, under their texts on the layer above.
     */
    protected final void drawOptions(int layer)
    {
        screen.render(game.getCommands(), layer);
    }

    /**
     * Returns the help line to draw: what to press while a key is captured, else the text of a key.
     *
     * @param key The key of the text of the help line of the page shown.
     * @return The text, in the language of the player.
     */
    protected final String getHelp(String key)
    {
        return input.isCapturing() ? prompt : game.getStrings().get(key);
    }

    /**
     * Tells whether a key option waits for the next key pressed.
     *
     * @return {@code true} while a key is captured.
     */
    protected final boolean isCapturing()
    {
        return input.isCapturing();
    }

    /**
     * Returns the game.
     *
     * @return The game.
     */
    protected final G getGame()
    {
        return game;
    }

    /**
     * Returns the page shown.
     *
     * @return The rank of the page.
     */
    public final int getPage()
    {
        return page;
    }

    /**
     * Returns the option the choice is on.
     *
     * @return The option, {@code null} while the menu is not entered or shows no page.
     */
    public final MenuOption<G> getSelected()
    {
        MenuOption<G> selected = null;
        if (screen != null)
        {
            final Page top = screen.getPage();
            if (top != null)
            {
                selected = pages.getOption(top.getFocus());
            }
        }
        return selected;
    }

    /**
     * Returns the label of the option the choice is on.
     *
     * @return The label, in the language of the player, empty while no option is chosen.
     */
    public final String getChosen()
    {
        final MenuOption<G> selected = getSelected();
        return selected == null ? "" : selected.getLabel(game);
    }

    /**
     * Returns the rank of the option the choice is on, among the options shown.
     *
     * @return The rank on screen, negative while no option is chosen.
     */
    public final int getChosenRank()
    {
        final MenuOption<G> selected = getSelected();
        int rank = -1;
        for (int i = 0; selected != null && i < size(); i++)
        {
            if (pages.getOption(pages.get(page, i)) == selected)
            {
                rank = i;
            }
        }
        return rank;
    }

    /**
     * Returns the number of options shown.
     *
     * @return The number of options of the page on screen.
     */
    public final int size()
    {
        return pages.size(page);
    }

    /**
     * Returns the vertical bounds of an option shown.
     *
     * @param index The rank of the option on screen.
     * @return The top and the bottom of its widget, in pixels.
     */
    public final int[] getBounds(int index)
    {
        final Widget widget = pages.get(page, index);
        return new int[]
        {
            widget.getY(), widget.getY() + widget.getHeight()
        };
    }

    /**
     * Returns the edges of the frame of the page shown.
     *
     * @return The left, top, right and bottom edges, in pixels.
     */
    public final int[] getFrame()
    {
        final int left = getFrameLeft();
        return new int[]
        {
            left, frame.getTop(), left + frame.getRight() - frame.getLeft(), frame.getBottom(pages.getBottom(page))
        };
    }

    /**
     * Returns the label of an option shown.
     *
     * @param index The rank of the option on screen.
     * @return The label, in the language of the player.
     */
    public final String getLabel(int index)
    {
        return pages.get(page, index).getLabel().toString();
    }

    /**
     * Returns the value of an option shown.
     *
     * @param index The rank of the option on screen.
     * @return The value, empty for an option that only acts.
     */
    public final String getValue(int index)
    {
        return pages.get(page, index).getValueText().toString();
    }

    /**
     * Tells whether an option shown can be chosen.
     *
     * @param index The rank of the option on screen.
     * @return {@code true} if it is not dimmed.
     */
    public final boolean isActive(int index)
    {
        return pages.get(page, index).isEnabled();
    }

    /**
     * The events of the menu that play a sound.
     *
     * @since 11.0.0
     */
    public enum Cue
    {
        /** The choice moved to another option, or a value changed. */
        MOVE,
        /** An option was activated, or a key was bound. */
        CHOICE,
        /** The page shown changed without an option. */
        BACK
    }
}
