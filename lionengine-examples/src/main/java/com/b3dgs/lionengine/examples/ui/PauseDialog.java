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

import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pause dialog of {@link MenuDemoScene}: a page of a second screen drawn over the game, opened over an empty page
 * at each pause so that the resume button takes the focus, holding a disabled label without text drawn as the frame of
 * the dialog (the disabled image of its theme), then a resume button and a button back to the title menu; {@code back}
 * closes the page, which resumes too (REQ-UI-003, REQ-UI-006, ADR-0222).
 */
final class PauseDialog implements UiListener
{
    /** Id of the frame of the dialog. */
    static final String FRAME = "dialog";
    /** Id of the resume button. */
    static final String RESUME = "resume";
    /** Id of the button back to the title menu. */
    static final String TITLE_MENU = "title-menu";
    /** Left edge of the dialog, in pixels of the frame. */
    static final int X = 90;
    /** Top edge of the dialog, in pixels of the frame. */
    static final int Y = 46;
    /** Width of the dialog. */
    static final int WIDTH = 140;
    /** Height of the dialog. */
    static final int HEIGHT = 80;
    /** Left edge of the buttons. */
    static final int BUTTON_X = 110;
    /** Top edge of the first button. */
    static final int BUTTON_Y = 74;
    /** Width of a button. */
    static final int BUTTON_WIDTH = 100;
    /** Height of a button. */
    static final int BUTTON_HEIGHT = 16;
    /** Space between the buttons. */
    static final int SPACING = 4;

    /** The choice of the player: {@code 0} none, {@code 1} resume, {@code 2} back to the title menu. */
    private int choice;

    /**
     * Creates the listener of the dialog.
     */
    PauseDialog()
    {
        super();
    }

    /**
     * Creates the page of the dialog.
     *
     * @param screen The screen of the dialog.
     * @return The page, to open.
     */
    static Page createPage(UiScreen screen)
    {
        final Page page = new Page(screen);
        final Label frame = new Label(FRAME, "");
        frame.setEnabled(false);
        page.add(frame);
        final Button resume = new Button(RESUME, "Resume");
        page.add(resume);
        final Button title = new Button(TITLE_MENU, "Title menu");
        page.add(title);
        frame.setBounds(X, Y, WIDTH, HEIGHT);
        resume.setBounds(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT);
        title.setBounds(BUTTON_X, BUTTON_Y + BUTTON_HEIGHT + SPACING, BUTTON_WIDTH, BUTTON_HEIGHT);
        return page;
    }

    /**
     * Takes the request to resume.
     *
     * @return {@code true} once after the player asked to resume.
     */
    boolean takeResume()
    {
        return take(1);
    }

    /**
     * Takes the request to go back to the title menu.
     *
     * @return {@code true} once after the player asked for the title menu.
     */
    boolean takeTitle()
    {
        return take(2);
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (RESUME.equals(widget.getId()))
        {
            choice = 1;
        }
        else if (TITLE_MENU.equals(widget.getId()))
        {
            choice = 2;
        }
    }

    /**
     * Takes a choice.
     *
     * @param expected The choice.
     * @return {@code true} if it was the choice of the player, which is forgotten then.
     */
    private boolean take(int expected)
    {
        final boolean taken = choice == expected;
        if (taken)
        {
            choice = 0;
        }
        return taken;
    }
}
