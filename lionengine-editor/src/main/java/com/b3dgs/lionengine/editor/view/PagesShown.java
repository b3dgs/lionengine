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
package com.b3dgs.lionengine.editor.view;

import java.util.List;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The pages of a file at one revision, one of them opened on a screen of its own.
 */
final class PagesShown
{
    /**
     * Creates the pages and opens one.
     *
     * @param definition The pages read.
     * @param look What they are drawn with.
     * @param index The index of the page to open.
     * @return The pages, closed by the caller.
     */
    static PagesShown open(PagesDefinition definition, PagesLook look, int index)
    {
        final UiScreen screen = look.createScreen();
        boolean opened = false;
        try
        {
            final String id = definition.getPageIds().get(index);
            final Page page = definition.create(screen, look.createContent()).getPage(id);
            screen.open(page);
            opened = true;
            return new PagesShown(definition, screen, page, index);
        }
        finally
        {
            if (!opened)
            {
                screen.close();
            }
        }
    }

    /** The pages read. */
    private final PagesDefinition definition;
    /** The screen the page is opened on. */
    private final UiScreen screen;
    /** The page opened. */
    private final Page page;
    /** The index of the page opened. */
    private final int index;

    /**
     * Creates the pages.
     *
     * @param definition The pages read.
     * @param screen The screen.
     * @param page The page opened.
     * @param index The index of the page.
     */
    private PagesShown(PagesDefinition definition, UiScreen screen, Page page, int index)
    {
        super();

        this.definition = definition;
        this.screen = screen;
        this.page = page;
        this.index = index;
    }

    /**
     * Returns the pages read.
     *
     * @return The pages.
     */
    PagesDefinition getDefinition()
    {
        return definition;
    }

    /**
     * Returns the widgets of the page opened.
     *
     * @return The widgets, in the order of the file.
     */
    List<Widget> getWidgets()
    {
        return page.getWidgets();
    }

    /**
     * Returns the index of the page opened.
     *
     * @return The index in the file.
     */
    int getIndex()
    {
        return index;
    }

    /**
     * Draws the page as a game does.
     *
     * @param buffer The commands.
     */
    void render(CommandBuffer buffer)
    {
        screen.render(buffer, 0);
    }

    /**
     * Closes the screen.
     */
    void close()
    {
        screen.close();
    }
}
