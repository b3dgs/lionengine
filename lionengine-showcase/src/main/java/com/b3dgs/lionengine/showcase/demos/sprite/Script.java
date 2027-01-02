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
package com.b3dgs.lionengine.showcase.demos.sprite;

import java.util.Locale;

import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The samples of the demo of fonts, one by script. They show how a script is drawn, whatever the language of the
 * player, so they are not in the files of the texts.
 *
 * @since 11.0.0
 */
enum Script
{
    /** The Latin letters with their accents. */
    LATIN("fonts/free-sans.ttf", TextAlign.LEFT,
          "Welcome to LionEngine! One font file, any size, any accent: façade, Straße, Ångström, Łódź, "
          + "señor, coração, perché. Each line ends where the next word no longer fits."),
    /** Arabic, from right to left, with joined letters: a welcome, then how this text is written. */
    ARABIC(Script.NOTO, TextAlign.RIGHT,
          "أهلا بكم في LIONENGINE! هذا الكلام مكتوب من اليمين إلى اليسار وحروفه مرتبطة. "
          + "وكل سطر ينتهي حيث لا تتسع الكلمة التالية."),
    /** Hebrew, from right to left: a welcome, then how this text is written. */
    HEBREW(Script.NOTO, TextAlign.RIGHT,
          "ברוכים הבאים אל LIONENGINE! הטקסט הזה נכתב מימין לשמאל, "
          + "וכל שורה נגמרת במקום שבו המילה הבאה כבר לא נכנסת."),
    /** Hindi, whose letters join and change their order: a welcome, then how this text is written. */
    HINDI(Script.NOTO, TextAlign.LEFT,
          "LIONENGINE में स्वागत है! यह पाठ दिखाता है कि अक्षर एक दूसरे से जुड़ते हैं. "
          + "हर पंक्ति वहीं पूरी होती है जहाँ अगला शब्द नहीं समाता.");

    /** The file of the scripts other than the Latin one. */
    private static final String NOTO = "fonts/noto-sans-scripts.ttf";

    /** The name of its text in the strings files. */
    private final String word = name().toLowerCase(Locale.ROOT);
    /** The file of the font. */
    private final ResourceKey font;
    /** The side where a line starts. */
    private final TextAlign align;
    /** The text. */
    private final String sample;

    /**
     * Creates a sample.
     *
     * @param font The file of the font.
     * @param align The side where a line starts.
     * @param sample The text.
     */
    Script(String font, TextAlign align, String sample)
    {
        this.font = new ResourceKey(font);
        this.align = align;
        this.sample = sample;
    }

    /**
     * Returns the file of the font.
     *
     * @return The file.
     */
    ResourceKey getFont()
    {
        return font;
    }

    /**
     * Returns the side where a line starts.
     *
     * @return The side.
     */
    TextAlign getAlign()
    {
        return align;
    }

    /**
     * Returns the text.
     *
     * @return The text.
     */
    String getSample()
    {
        return sample;
    }

    /**
     * Returns the name of the text that names the script.
     *
     * @return The name.
     */
    String getWord()
    {
        return word;
    }
}
