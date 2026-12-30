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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Shows one options page in English, then in Hebrew, read from right to left, with the interface mirrored
 * ({@link UiScreen#setMirror(int)}, REQ-UI-011, ADR-0626).
 *
 * <p>
 * The page is written once, from the left. For a language read from right to left the game gives the width of its frame
 * to the screen: the page goes to the right of the frame, each label ends at the right of its row with the value at the
 * left, the track of the slider starts from the right, and the left key goes to the next value, which the marker at the
 * left of the value shows. The game tells which languages these are, here with a flag beside the texts; it calls {@link
 * UiScreen#removeMirror()} when the player comes back to another one.
 * </p>
 *
 * @since 11.0.0
 */
public final class MirroredMenuExample
{
    /** Logical frame width, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Logical frame height, in pixels. */
    public static final int FRAME_HEIGHT = 90;

    /** Texts in English: the choice and its two values, the slider, the button. */
    private static final String[] ENGLISH =
    {
        "Difficulty", "Easy", "Hard", "Music", "Back"
    };
    /** The same texts in Hebrew. */
    private static final String[] HEBREW =
    {
        "רמת קושי", "קל", "קשה", "מוזיקה", "חזרה"
    };
    /** Digits and value markers, in every language. */
    private static final String COMMON = "0123456789<> ";
    /** Key of the font of Hebrew. */
    private static final ResourceKey HEBREW_FONT = new ResourceKey("fonts/noto-sans-hebrew.ttf");
    /** Key of the font of English. */
    private static final ResourceKey ENGLISH_FONT = new ResourceKey("fonts/free-sans.ttf");
    /** Size of the letters, in pixels per em. */
    private static final int SIZE = 14;
    /** Padding of a row, in pixels, room left for the value markers. */
    private static final int PADDING = 14;
    /** Color of the value markers: light blue. */
    private static final int MARKER = 0xFF80C0FF;
    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Private constructor.
     */
    private MirroredMenuExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns every character the page draws in a language.
     *
     * @param rightToLeft {@code true} for Hebrew, {@code false} for English.
     * @return The letters of the texts, the digits and the value markers.
     */
    static String getCharacters(boolean rightToLeft)
    {
        return COMMON + String.join("", rightToLeft ? HEBREW : ENGLISH);
    }

    /**
     * Loads the font of a language.
     *
     * @param resources The resources holding the folder {@code fonts}.
     * @param sheets The group that owns the sheet of the font.
     * @param rightToLeft {@code true} for Hebrew, {@code false} for English.
     * @return The font, with the characters of the page.
     */
    static BitmapFont loadFont(Resources resources, SheetGroup sheets, boolean rightToLeft)
    {
        final ResourceKey file = rightToLeft ? HEBREW_FONT : ENGLISH_FONT;
        final TrueTypeSettings settings = new TrueTypeSettings(SIZE, getCharacters(rightToLeft));
        return new TrueTypeLoader(resources).load(sheets, file, file, settings);
    }

    /**
     * Opens the page in a language, presses a direction on the choice, draws one frame, then closes the screen and
     * releases the font.
     *
     * @param resources The resources holding the folder {@code fonts} ({@code ScriptTextExample.ROOT}).
     * @param cache The image cache of the game.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @param rightToLeft {@code true} for Hebrew, {@code false} for English.
     * @param held The direction the player presses.
     * @return The rank of the difficulty after the press.
     */
    public static int run(Resources resources,
                          ImageCache cache,
                          TextureStore textures,
                          CommandBuffer commands,
                          boolean rightToLeft,
                          Direction held)
    {
        final String[] texts = rightToLeft ? HEBREW : ENGLISH;
        final SheetGroup sheets = new SheetGroup(cache);
        final BitmapFont font = loadFont(resources, sheets, rightToLeft);
        final UiTheme theme = new UiTheme(font).withPadding(PADDING).withMarkers(true, MARKER);
        final int chosen;
        try (UiScreen screen = new UiScreen(theme, cache, textures))
        {
            // #region mirror
            if (rightToLeft)
            {
                screen.setMirror(FRAME_WIDTH);
            }
            final Choice difficulty = MirroredMenuPage.open(screen, texts);
            // #endregion mirror
            final UiInput input = new UiInput();
            input.setHeld(held, true);
            screen.update(input, STEP);
            screen.render(commands, 0);
            chosen = difficulty.getIndex();
        }
        sheets.release();
        return chosen;
    }
}
