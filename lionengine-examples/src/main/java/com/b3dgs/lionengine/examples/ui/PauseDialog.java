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
import com.b3dgs.lionengine.ui.ButtonAction;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * The pause dialog of {@link MenuDemoScene}: the page of a second screen drawn over the game, opened at each pause so
 * that the resume button takes the focus and closed when the game resumes, with the frame of the dialog
 * ({@link Page#setFrame(int, int, int, int)}, the frame image of its theme), a resume button and a button back to the
 * title menu, each with the action the scene gives it ({@link Button#setAction(ButtonAction)}), so that no listener
 * tells the buttons apart; {@code back} resumes too (REQ-UI-003, REQ-UI-005, REQ-UI-006, ADR-0222, ADR-0467, ADR-0477).
 */
final class PauseDialog implements UiListener
{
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

    /** The action of the resume button and of {@code back}. */
    private final ButtonAction resumeAction;
    /** The action of the button back to the title menu. */
    private final ButtonAction titleAction;

    /**
     * Creates the listener of the dialog.
     *
     * @param resume The action that resumes the game.
     * @param title The action that goes back to the title menu.
     */
    PauseDialog(ButtonAction resume, ButtonAction title)
    {
        super();

        resumeAction = resume;
        titleAction = title;
    }

    /**
     * Creates the page of the dialog.
     *
     * @param screen The screen of the dialog.
     * @return The page, to open.
     */
    Page createPage(UiScreen screen)
    {
        final Page page = new Page(screen);
        page.setFrame(X, Y, WIDTH, HEIGHT);
        final Button resumeButton = new Button(RESUME, "Resume");
        resumeButton.setAction(resumeAction);
        page.add(resumeButton);
        final Button titleButton = new Button(TITLE_MENU, "Title menu");
        titleButton.setAction(titleAction);
        page.add(titleButton);
        resumeButton.setBounds(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT);
        titleButton.setBounds(BUTTON_X, BUTTON_Y + BUTTON_HEIGHT + SPACING, BUTTON_WIDTH, BUTTON_HEIGHT);
        return page;
    }

    @Override
    public void onBack(Page page)
    {
        resumeAction.run();
    }
}
