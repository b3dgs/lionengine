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
package com.b3dgs.lionengine.examples.ui;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * The theme, the pages and the listener of the title menu of {@link MenuExample}: the font of the game with the
 * focused label in gold, a title page of three buttons whose second one
 * opens an options page of three buttons, the last of which goes back. The listener writes down what a game would do
 * with each event (a move sound, an action, a question before quitting) and closes the options page on its return
 * button.
 */
final class TitleMenu implements UiListener
{
    /** Left edge of the buttons, in pixels of the frame. */
    private static final int LEFT = 110;
    /** Top edge of the first button, in pixels of the frame. */
    private static final int TOP = 50;
    /** Width of a button, in pixels. */
    private static final int WIDTH = 100;
    /** Height of a button, in pixels. */
    private static final int HEIGHT = 14;
    /** Space between two buttons, in pixels. */
    private static final int SPACING = 4;
    /** Size of a glyph cell in pixels. */
    private static final int CELL = 8;
    /** Horizontal advance of a character in pixels. */
    private static final int ADVANCE = 6;

    /** The screen of the menu. */
    private final UiScreen screen;
    /** What the game did, in order. */
    private final List<String> events = new ArrayList<>();

    /**
     * Creates the listener of a screen.
     *
     * @param screen The screen of the menu.
     */
    TitleMenu(UiScreen screen)
    {
        super();

        this.screen = screen;
    }

    /**
     * Creates the theme of the menu: the font of {@link MenuExample#FONT_IMAGE}, the focused label in
     * {@link MenuExample#GOLD}, the other defaults of {@link UiTheme}.
     *
     * @param sheets The sheets of the game, which release the font image.
     * @return The theme.
     */
    static UiTheme createTheme(SheetGroup sheets)
    {
        final BitmapFont font = new BitmapFont(sheets.add(MenuExample.FONT,
                                                          MenuExample.FONT_IMAGE,
                                                          new SheetGrid(CELL, CELL)),
                                               MenuExample.CHARACTERS,
                                               ADVANCE);
        return new UiTheme(font).withTextColor(WidgetState.FOCUSED, MenuExample.GOLD);
    }

    /**
     * Creates the options page, then the title page whose options button opens it.
     *
     * @return The title page, to open first.
     */
    Page createPages()
    {
        final Page options = new Page(screen);
        final Button music = new Button(MenuExample.MUSIC, "MUSIC");
        music.setValueText("ON");
        options.add(music);
        final Button sound = new Button(MenuExample.SOUND, "SOUND");
        sound.setValueText("OFF");
        options.add(sound);
        options.add(new Button(MenuExample.RETURN, "RETURN"));
        options.setWrap(false);
        options.column(LEFT, TOP, WIDTH, HEIGHT, SPACING);

        final Page title = new Page(screen);
        title.add(new Button(MenuExample.NEW_GAME, "NEW GAME"));
        title.add(new Button(MenuExample.OPTIONS, "OPTIONS", options));
        title.add(new Button(MenuExample.QUIT, "QUIT"));
        title.column(LEFT, TOP, WIDTH, HEIGHT, SPACING);
        return title;
    }

    /**
     * Returns what the game did.
     *
     * @param clickTaken {@code true} if the click of the script was the menu's.
     * @return The events, in order, then {@code click taken} when the click was the menu's.
     */
    List<String> getEvents(boolean clickTaken)
    {
        if (clickTaken)
        {
            events.add("click taken");
        }
        return List.copyOf(events);
    }

    @Override
    public void onFocused(Widget widget)
    {
        events.add("move " + widget.getId());
    }

    @Override
    public void onActivated(Widget widget)
    {
        events.add("activate " + widget.getId());
        if (MenuExample.RETURN.equals(widget.getId()))
        {
            screen.closePage();
        }
    }

    @Override
    public void onBack(Page page)
    {
        events.add("back");
    }
}
