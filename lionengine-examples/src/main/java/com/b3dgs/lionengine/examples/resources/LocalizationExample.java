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
package com.b3dgs.lionengine.examples.resources;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Shows the texts of a game in the language of the player, with plural forms and a fallback language (REQ-L10N-001 to
 * REQ-L10N-003, ADR-0200).
 *
 * <p>
 * The game ships one strings file per language, {@code "format": "lionengine.strings"}, under keys of its choice
 * (here {@code strings/en.json} and {@code strings/fr.json}), and loads them with {@link StringTableLoader}. It chooses
 * the language itself, from its settings or from {@code java.util.Locale.getDefault().getLanguage()}, and reads the
 * keys the translation lacks from the language it is written in ({@link StringTable#withFallback(StringTable)}). A
 * plural entry gives a form per category of the language: French says {@code 0 vie}, English {@code 0 lives}. Each
 * frame, the game formats its texts into one {@link StringBuilder} it keeps, which allocates nothing, and draws it
 * with a bitmap font, which takes a {@link CharSequence}. A test of the game checks that each translation is complete
 * with {@link StringTable#findMissing(StringTable)}. Headless: the files are written to a memory provider in place of
 * the game data; {@link #main(String[])} logs the texts.
 * </p>
 *
 * @since 11.0.0
 */
public final class LocalizationExample
{
    /** Tag of English. */
    public static final String EN = "en";
    /** Tag of French. */
    public static final String FR = "fr";
    /** Key of the English strings file, the language the game is written in. */
    public static final ResourceKey ENGLISH = new ResourceKey("strings/en.json");
    /** Key of the French strings file. */
    public static final ResourceKey FRENCH = new ResourceKey("strings/fr.json");
    /** English strings file, as stored in the game data. */
    public static final String ENGLISH_FILE = """
        {
          "format": "lionengine.strings",
          "version": 1,
          "language": "en",
          "strings": {
            "menu.start": "Start",
            "menu.quit": "Quit",
            "hud.score": "Score: {0}",
            "hud.lives": {"one": "{n} life left", "other": "{n} lives left"}
          }
        }""";
    /** French strings file, as stored in the game data: {@code menu.quit} is not translated yet. */
    public static final String FRENCH_FILE = """
        {
          "format": "lionengine.strings",
          "version": 1,
          "language": "fr",
          "strings": {
            "comment": "Translation in progress.",
            "menu.start": "Commencer",
            "hud.score": "Score : {0}",
            "hud.lives": {"one": "{n} vie restante", "other": "{n} vies restantes"}
          }
        }""";

    /** Separator of the lines in the log. */
    private static final String SEPARATOR = " | ";
    /** Counts of lives shown by the example. */
    private static final int[] LIVES =
    {
        0, 1, 2
    };

    /**
     * Private constructor.
     */
    private LocalizationExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Stores the strings files as the game data would, then loads the table of a language with English as fallback.
     *
     * @param language The language chosen by the game, {@code en} or {@code fr}.
     * @return The table of the language, falling back on English.
     * @throws IllegalArgumentException If the language is neither {@code en} nor {@code fr}.
     */
    public static StringTable load(String language)
    {
        final Resources resources = new Resources(new MemoryProvider());
        write(resources, ENGLISH, ENGLISH_FILE);
        write(resources, FRENCH, FRENCH_FILE);

        final StringTableLoader loader = new StringTableLoader(resources);
        final StringTable english = loader.load(ENGLISH);
        if (EN.equals(language))
        {
            return english;
        }
        if (FR.equals(language))
        {
            return loader.load(FRENCH).withFallback(english);
        }
        throw new IllegalArgumentException("Language not shipped: " + language);
    }

    /**
     * Formats the head-up display and the menu of a table, as a game does each frame into the builder it keeps.
     *
     * @param table The table.
     * @param score The score.
     * @return The lines: the score, the lives for 0, 1 and 2, the two menu entries.
     */
    public static List<String> lines(StringTable table, CharSequence score)
    {
        final StringBuilder text = new StringBuilder(64);
        final List<String> lines = new ArrayList<>();
        text.setLength(0);
        lines.add(table.append(text, "hud.score", score).toString());
        for (final int lives : LIVES)
        {
            text.setLength(0);
            lines.add(table.appendPlural(text, "hud.lives", lives).toString());
        }
        lines.add(table.get("menu.start"));
        lines.add(table.get("menu.quit"));
        return lines;
    }

    /**
     * Runs the example: logs the texts in the language given, or in English then French, and the keys French lacks.
     *
     * @param args The language to show, {@code en} or {@code fr}; both when absent.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final String score = "120";
        if (args.length > 0)
        {
            log.log(LogLevel.INFO, args[0] + ": " + String.join(SEPARATOR, lines(load(args[0]), score)));
            return;
        }
        final StringTable english = load(EN);
        final StringTable french = load(FR);
        log.log(LogLevel.INFO, "English: " + String.join(SEPARATOR, lines(english, score)));
        log.log(LogLevel.INFO, "French: " + String.join(SEPARATOR, lines(french, score)));
        log.log(LogLevel.INFO, "Keys French lacks: " + String.join(", ", french.findMissing(english)));
    }

    /**
     * Writes a strings file to the resources, as the game data holds it.
     *
     * @param resources The resources.
     * @param key The key.
     * @param file The file.
     * @throws ResourceException If the file cannot be written.
     */
    private static void write(Resources resources, ResourceKey key, String file)
    {
        try (OutputStream output = resources.openWrite(key))
        {
            output.write(file.getBytes(StandardCharsets.UTF_8));
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }
}
