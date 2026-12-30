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
import java.util.Locale;

/**
 * The languages of the showcase games: English, French, Spanish, German, Portuguese and Italian in every game
 * ({@link #EVERY_GAME}, ADR-0204), and Arabic, Hebrew and Hindi in a game that has a font for them
 * {@link ScriptFonts}, ADR-0621).
 *
 * <p>
 * Each language has its tag, which names its strings files ({@code strings/fr.json}), and its name in its own
 * language, shown by the menus whatever the current language, so that a player finds their own. On the first run the
 * game takes the language of the system when it is one of those it offers, English otherwise ({@link #fromSystem()}).
 * </p>
 *
 * @since 11.0.0
 */
public enum Language
{
    /** English, the language the games are written in and the fallback of the others. */
    ENGLISH("en", "ENGLISH"),
    /** French. */
    FRENCH("fr", "FRANÇAIS"),
    /** Spanish. */
    SPANISH("es", "ESPAÑOL"),
    /** German. */
    GERMAN("de", "DEUTSCH"),
    /** Portuguese. */
    PORTUGUESE("pt", "PORTUGUÊS"),
    /** Italian. */
    ITALIAN("it", "ITALIANO"),
    /** Arabic, whose letters join and which is read from right to left. */
    ARABIC("ar", "العربية"),
    /** Hebrew, which is read from right to left. */
    HEBREW("he", "עברית"),
    /** Hindi, whose signs change with their neighbours. */
    HINDI("hi", "हिन्दी");

    /** The languages of every game: those the bitmap fonts of the games write. */
    public static final List<Language> EVERY_GAME = List.of(ENGLISH, FRENCH, SPANISH, GERMAN, PORTUGUESE, ITALIAN);

    /**
     * Returns the language of a tag, the language part only ({@code fr} for {@code fr-CA}), any case.
     *
     * @param tag The tag, may be {@code null}.
     * @return The language, {@link #ENGLISH} when the tag is {@code null} or of another language.
     */
    public static Language fromTag(String tag)
    {
        Language found = ENGLISH;
        if (tag != null)
        {
            final String lower = tag.toLowerCase(Locale.ROOT);
            for (final Language language : values())
            {
                if (lower.equals(language.tag) || lower.startsWith(language.tag + '-')
                    || lower.startsWith(language.tag + '_'))
                {
                    found = language;
                }
            }
        }
        return found;
    }

    /**
     * Returns the language of the system, the default of a first run: the language of the default locale of the JVM
     * on the desktop, of the device on Android.
     *
     * @return The language, {@link #ENGLISH} when the system language is none of these.
     */
    public static Language fromSystem()
    {
        return fromTag(Locale.getDefault().getLanguage());
    }

    /** The language tag. */
    private final String tag;
    /** The name of the language in that language, in capitals. */
    private final String label;

    /**
     * Creates a language.
     *
     * @param tag The language tag.
     * @param label The name of the language in that language, in capitals.
     */
    Language(String tag, String label)
    {
        this.tag = tag;
        this.label = label;
    }

    /**
     * Tells whether the language is written with {@link ScriptFonts}, its letters outside the bitmap fonts.
     *
     * @return {@code true} for Arabic, Hebrew and Hindi.
     */
    public boolean isShaped()
    {
        return !EVERY_GAME.contains(this);
    }

    /**
     * Tells whether the language is read from right to left: its menus are mirrored (ADR-0627).
     *
     * @return {@code true} for Arabic and Hebrew.
     */
    public boolean isRightToLeft()
    {
        return this == ARABIC || this == HEBREW;
    }

    /**
     * Returns the language tag, which names the strings files.
     *
     * @return The tag, such as {@code fr}.
     */
    public String getTag()
    {
        return tag;
    }

    /**
     * Returns the name of the language in that language, shown by the menus.
     *
     * @return The name, such as {@code DEUTSCH}.
     */
    public String getLabel()
    {
        return label;
    }
}
