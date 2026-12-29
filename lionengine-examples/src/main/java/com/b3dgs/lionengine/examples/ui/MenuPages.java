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

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.ui.ListRows;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.file.Pages;
import com.b3dgs.lionengine.ui.file.PagesContent;
import com.b3dgs.lionengine.ui.file.PagesLoader;

/**
 * The pages of {@link PagesExample}, read from their file with what the game gives them.
 */
final class MenuPages
{
    /** The key of the pages. */
    private static final ResourceKey PAGES = new ResourceKey("pages/menu.json");
    /** The key of the strings. */
    private static final ResourceKey STRINGS = new ResourceKey("pages/strings-en.json");
    /** Id of the list of the best scores. */
    private static final String BEST = "best";
    /** The scores shown. */
    private static final int[] SCORES =
    {
        12_400, 9_800, 7_150
    };

    /**
     * Creates the pages on a screen.
     *
     * @param screen The screen.
     * @param resources The resources that hold the file and the strings.
     * @return The pages, none opened.
     */
    static Pages create(UiScreen screen, Resources resources)
    {
        // #region pages
        final PagesContent content = new PagesContent().setStrings(new StringTableLoader(resources).load(STRINGS))
                                                       .setRows(BEST, new Scores());
        return new PagesLoader(resources).load(PAGES).create(screen, content);
        // #endregion pages
    }

    /**
     * Private constructor.
     */
    private MenuPages()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The rows of the best scores.
     */
    private static final class Scores implements ListRows
    {
        /**
         * Creates the rows.
         */
        Scores()
        {
            super();
        }

        @Override
        public int size()
        {
            return SCORES.length;
        }

        @Override
        public void get(int index, StringBuilder builder)
        {
            builder.append(index + 1).append(". ").append(SCORES[index]);
        }
    }
}
