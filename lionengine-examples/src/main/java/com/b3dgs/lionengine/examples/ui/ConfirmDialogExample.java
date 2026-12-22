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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * A question over the page that asks it: the quit button of a title page opens a framed dialog, drawn over the page,
 * which stays visible under it (REQ-UI-001, REQ-UI-003, REQ-DOC-001, ADR-0222, ADR-0467).
 *
 * <p>
 * The dialog is a {@link Page} as any other, opened by the button: {@link Page#setFrame(int, int, int, int)} gives it
 * its panel, {@link Page#setOverlay(boolean)} keeps the page under it drawn, without focus nor press. The script opens
 * the dialog, answers no, which closes it and gives the focus back to the quit button, opens it again and answers yes.
 * One frame is drawn with the dialog open. The font and the theme are those of {@link MenuExample}. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class ConfirmDialogExample
{
    /** Layer of the fills of the title page; the dialog is drawn above it. */
    public static final int LAYER = 10;
    /** Id of the answer that stays. */
    public static final String NO = "no";
    /** Id of the answer that quits. */
    public static final String YES = "yes";
    /** Left edge of the dialog, in pixels of the frame. */
    public static final int DIALOG_X = 80;
    /** Top edge of the dialog, in pixels of the frame. */
    public static final int DIALOG_Y = 60;
    /** Width of the dialog, in pixels. */
    public static final int DIALOG_WIDTH = 160;
    /** Height of the dialog, in pixels. */
    public static final int DIALOG_HEIGHT = 64;

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Space between the edge of the dialog and its widgets, in pixels. */
    private static final int MARGIN = 8;
    /** Height of a widget, in pixels. */
    private static final int HEIGHT = 14;
    /** Space between two widgets, in pixels. */
    private static final int SPACING = 2;

    /**
     * Private constructor.
     */
    private ConfirmDialogExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the title page, whose quit button opens the dialog.
     *
     * @param screen The screen of the pages.
     * @return The title page, to open.
     */
    private static Page createPages(UiScreen screen)
    {
        final Page dialog = new Page(screen);
        dialog.setOverlay(true);
        dialog.setFrame(DIALOG_X, DIALOG_Y, DIALOG_WIDTH, DIALOG_HEIGHT);
        dialog.add(new Label("question", "QUIT THE GAME"));
        dialog.add(new Button(NO, "NO"));
        dialog.add(new Button(YES, "YES"));
        dialog.column(DIALOG_X + MARGIN, DIALOG_Y + MARGIN, DIALOG_WIDTH - 2 * MARGIN, HEIGHT, SPACING);

        final Page title = new Page(screen);
        title.add(new Button(MenuExample.QUIT, "QUIT", dialog));
        title.column(DIALOG_X, MARGIN, DIALOG_WIDTH, HEIGHT, SPACING);
        return title;
    }

    /**
     * Plays one step with {@code confirm} pressed.
     *
     * @param screen The screen.
     * @param input The input of the game.
     */
    private static void confirm(UiScreen screen, UiInput input)
    {
        input.setConfirmPressed(true);
        screen.update(input, STEP);
        input.setConfirmPressed(false);
    }

    /**
     * Plays the script, draws one frame while the dialog is open, then closes the screen and releases the font.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE}.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @return What the game did, in order: {@code move <id>} for a focus moved, {@code activate <id>} for a button.
     */
    public static List<String> run(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final List<String> events = new ArrayList<>();
        try (UiScreen screen = new UiScreen(TitleMenu.createTheme(sheets), cache, textures))
        {
            screen.setListener(new Answers(screen, events));
            screen.open(createPages(screen));
            final UiInput input = new UiInput();

            confirm(screen, input);
            screen.render(commands, LAYER);
            confirm(screen, input);
            confirm(screen, input);
            input.setHeld(Direction.DOWN, true);
            screen.update(input, STEP);
            input.setHeld(Direction.DOWN, false);
            confirm(screen, input);
        }
        sheets.release();
        return List.copyOf(events);
    }

    /**
     * The listener of the game: an answer closes the dialog; a game would stop its loop on {@link #YES}.
     */
    private static final class Answers implements UiListener
    {
        /** The screen. */
        private final UiScreen screen;
        /** What the game did, in order. */
        private final List<String> events;

        /**
         * Creates the listener.
         *
         * @param screen The screen.
         * @param events The events, filled.
         */
        Answers(UiScreen screen, List<String> events)
        {
            super();

            this.screen = screen;
            this.events = events;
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
            if (!MenuExample.QUIT.equals(widget.getId()))
            {
                screen.closePage();
            }
        }
    }
}
