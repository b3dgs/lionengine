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

import java.util.Iterator;
import java.util.List;

import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * The options page of {@link MirroredMenuExample}, written once for every language, from the left (REQ-UI-011).
 */
final class MirroredMenuPage
{
    /** Left edge of the page as it is written, in pixels. */
    static final int LEFT = 12;
    /** Width of a row, in pixels. */
    static final int WIDTH = 200;

    /** Top edge of the first row, in pixels. */
    private static final int TOP = 12;
    /** Height of a row, in pixels. */
    private static final int ROW = 20;
    /** Space between two rows, in pixels. */
    private static final int SPACING = 2;
    /** Volume shown. */
    private static final int VOLUME = 30;
    /** Highest volume. */
    private static final int MAX_VOLUME = 100;

    /**
     * Creates the page and opens it.
     *
     * @param screen The screen.
     * @param texts The texts of the language: the choice and its two values, the slider, the button.
     * @return The choice of the difficulty.
     */
    static Choice open(UiScreen screen, String... texts)
    {
        final Iterator<String> text = List.of(texts).iterator();
        final Choice difficulty = new Choice("difficulty", text.next(), text.next(), text.next());
        final Slider music = new Slider("music", text.next(), 0, MAX_VOLUME);
        music.setValue(VOLUME);
        final Page page = new Page(screen);
        page.add(difficulty);
        page.add(music);
        page.add(new Button("back", text.next()));
        page.column(LEFT, TOP, WIDTH, ROW, SPACING);
        screen.open(page);
        return difficulty;
    }

    /**
     * Private constructor.
     */
    private MirroredMenuPage()
    {
        throw new UnsupportedOperationException();
    }
}
