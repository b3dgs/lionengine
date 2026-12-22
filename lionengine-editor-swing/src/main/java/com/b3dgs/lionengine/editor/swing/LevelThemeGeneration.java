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
package com.b3dgs.lionengine.editor.swing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.view.LevelThemePreview;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.ThemeGenerator;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The generator dialog of the level theme tab (REQ-RASTER-007, ADR-0441, features/themes.md "The generator"): the
 * palette image of the tileset, the four key colors, the contrast, the color depth, the line of the horizon of the sky
 * and the last level line of the gradation asked in turn, then the {@link ThemeGenerator} of {@code graphics} gives the
 * file, merged into the document as one group: the members {@code colorDepth}, {@code sky}, {@code gradation} and
 * {@code tints} it generates replace those of the document (added when it has none), the others ({@code steps},
 * {@code background}, {@code water}, the comment) stay. One group is one undo. A question cancelled changes nothing.
 * Thread: the Swing event thread.
 */
final class LevelThemeGeneration
{
    /** The question of the palette image. */
    static final String PALETTE = "Raster palette image of the tileset, its resource key";
    /** The question of the color of the top of the sky. */
    static final String SKY_TOP = "Color of the top of the sky, #rrggbb";
    /** The question of the color of the horizon of the sky. */
    static final String SKY_HORIZON = "Color of the horizon of the sky, #rrggbb";
    /** The question of the light. */
    static final String LIGHT = "Light, the color the tiles move toward at the top of the level, #rrggbb";
    /** The question of the shade. */
    static final String SHADE = "Shade, the color the tiles move toward at the bottom of the level, #rrggbb";
    /** The question of the contrast. */
    static final String CONTRAST = "Contrast, from 0 to 1";
    /** The question of the color depth. */
    static final String DEPTH = "Bits per component of the colors";
    /** The question of the lines of the sky. */
    static final String SKY_LINES = "Line of the horizon of the sky, from the top of the frame";
    /** The question of the lines of the gradation. */
    static final String LEVEL_LINES = "Last level line of the gradation, from the top of the level";
    /** The text before the message of a generation refused. */
    static final String NOT_GENERATED = "Not generated: ";
    /** The label of the group applied to the document. */
    static final String LABEL = "Generate theme";
    /** The sky top offered when the document has no sky. */
    static final int DEFAULT_SKY_TOP = 0x1C3C8C;
    /** The sky horizon offered when the document has no sky. */
    static final int DEFAULT_SKY_HORIZON = 0xC8E0F0;
    /** The light offered. */
    static final int DEFAULT_LIGHT = 0xFFF0C0;
    /** The shade offered. */
    static final int DEFAULT_SHADE = 0x302848;
    /** The level height offered, in frame heights, when no level is chosen. */
    static final int DEFAULT_LEVEL_FRAMES = 2;
    /** The questions, in the order they are asked; the depth is chosen in a list. */
    private static final String[] QUESTIONS =
    {
        PALETTE, SKY_TOP, SKY_HORIZON, LIGHT, SHADE, CONTRAST, DEPTH, SKY_LINES, LEVEL_LINES
    };
    /** The start of the pointer of a member of the theme. */
    private static final char POINTER = '/';
    /** The index of the palette in the answers. */
    private static final int PALETTE_INDEX = 0;
    /** The index of the color of the top of the sky in the answers. */
    private static final int SKY_TOP_INDEX = 1;
    /** The index of the color of the horizon of the sky in the answers. */
    private static final int SKY_HORIZON_INDEX = 2;
    /** The index of the light in the answers. */
    private static final int LIGHT_INDEX = 3;
    /** The index of the shade in the answers. */
    private static final int SHADE_INDEX = 4;
    /** The index of the contrast in the answers. */
    private static final int CONTRAST_INDEX = 5;
    /** The index of the color depth in the answers. */
    private static final int DEPTH_INDEX = 6;
    /** The index of the lines of the sky in the answers. */
    private static final int SKY_LINES_INDEX = 7;
    /** The index of the lines of the gradation in the answers. */
    private static final int LEVEL_LINES_INDEX = 8;
    /** The members of the file the generator does not generate. */
    private static final List<String> KEPT = List.of("format", "version");
    /** The bits per component asked, the file's first. */
    private static final String FULL = "8";
    /** The bits per component asked, the second. */
    private static final String LOW = "4";
    /** The length of the digits of a color. */
    private static final int DIGITS = 6;
    /** The radix of a color. */
    private static final int HEX = 16;
    /** The format of a color. */
    private static final String COLOR_FORMAT = "#%06X";

    /**
     * Asks the key colors and the sizes, generates the theme and merges it into the document.
     *
     * @param document The document of the theme file.
     * @param preview The preview of the tab, which gives the sizes offered.
     * @param resources The resources of the file, which serve the palette image.
     * @param dialogs The questions.
     * @return The group, {@code null} if a question was cancelled.
     * @throws IllegalArgumentException If an answer is not valid (a color that is not {@code #rrggbb}, a number that is
     *             not one, a contrast outside {@code [0, 1]}, a number of lines that is not positive).
     * @throws com.b3dgs.lionengine.resources.ResourceException If the palette image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the palette image cannot be decoded.
     * @throws com.b3dgs.lionengine.DefinitionException If the palette image is not a palette.
     */
    static OperationGroup ask(EditDocument document,
                              LevelThemePreview preview,
                              Resources resources,
                              InspectorDialogs dialogs)
    {
        final String[] answers = collect(document.getRoot(), preview, dialogs);
        OperationGroup group = null;
        if (answers != null)
        {
            final ThemeGenerator generator = new ThemeGenerator(parseColor(answers[SKY_TOP_INDEX]),
                                                                parseColor(answers[SKY_HORIZON_INDEX]),
                                                                parseColor(answers[LIGHT_INDEX]),
                                                                parseColor(answers[SHADE_INDEX]),
                                                                Double.parseDouble(answers[CONTRAST_INDEX].strip()),
                                                                Integer.parseInt(answers[DEPTH_INDEX]));
            final ResourceKey key = new ResourceKey(answers[PALETTE_INDEX].strip());
            final RasterPalette sources = new RasterPaletteLoader(resources).load(key);
            final int sky = Integer.parseInt(answers[SKY_LINES_INDEX].strip());
            final int level = Integer.parseInt(answers[LEVEL_LINES_INDEX].strip());
            group = merge(document, generator.generate(key, sources, sky, level));
        }
        return group;
    }

    /**
     * Merges a generated theme into a document: one operation for each member generated, other than the format and the
     * version.
     *
     * @param document The document of the theme file.
     * @param generated The theme file generated.
     * @return The group, which replaces the members the document has and adds the others.
     */
    static OperationGroup merge(EditDocument document, byte[] generated)
    {
        final JsonObject theme = new JsonReader().read(generated, "generated theme").asObject();
        final JsonObject root = document.getRoot();
        final List<Operation> operations = new ArrayList<>();
        for (int i = 0; i < theme.size(); i++)
        {
            final String name = theme.getKey(i);
            if (!KEPT.contains(name))
            {
                final String path = POINTER + name;
                final JsonValue value = theme.getValue(i);
                operations.add(root.has(name) ? Operation.replace(path, value) : Operation.add(path, value));
            }
        }
        return new OperationGroup(operations, LABEL);
    }

    /**
     * Asks the questions in turn, each offering a value taken from the document or the preview.
     *
     * @param root The root of the document.
     * @param preview The preview of the tab.
     * @param dialogs The questions.
     * @return The answers, in the order of the {@code *_INDEX} constants, {@code null} if a question was cancelled.
     */
    private static String[] collect(JsonObject root, LevelThemePreview preview, InspectorDialogs dialogs)
    {
        final String[] offered =
        {
            getPalette(root),
            format(LevelThemeGrid.readSky(root), true, DEFAULT_SKY_TOP),
            format(LevelThemeGrid.readSky(root), false, DEFAULT_SKY_HORIZON),
            format(new int[0], true, DEFAULT_LIGHT),
            format(new int[0], true, DEFAULT_SHADE),
            String.valueOf(ThemeGenerator.DEFAULT_CONTRAST),
            null,
            String.valueOf(preview.getFrameHeight()),
            String.valueOf(getLevelLines(preview))
        };
        final String[] answers = new String[QUESTIONS.length];
        boolean complete = true;
        for (int i = 0; i < answers.length && complete; i++)
        {
            answers[i] = i == DEPTH_INDEX ? dialogs.choose(DEPTH, getDepths(root))
                                          : dialogs.askText(QUESTIONS[i], offered[i]);
            complete = answers[i] != null;
        }
        return complete ? answers : null;
    }

    /**
     * Writes the first or the last of colors as {@code #rrggbb}.
     *
     * @param colors The colors.
     * @param first {@code true} for the first, {@code false} for the last.
     * @param none The color when there is none.
     * @return The text.
     */
    private static String format(int[] colors, boolean first, int none)
    {
        int color = none;
        if (colors.length > 0)
        {
            color = first ? colors[0] : colors[colors.length - 1];
        }
        return String.format(Locale.ROOT, COLOR_FORMAT, Integer.valueOf(color));
    }

    /**
     * Reads a color typed as {@code #rrggbb}.
     *
     * @param answer The answer.
     * @return The color, {@code 0xRRGGBB}.
     * @throws IllegalArgumentException If the answer is not a color.
     */
    private static int parseColor(String answer)
    {
        final String text = answer.strip();
        if (text.length() != DIGITS + 1 || text.charAt(0) != '#')
        {
            throw new IllegalArgumentException("Not a color #rrggbb: " + answer);
        }
        return Integer.parseInt(text.substring(1), HEX);
    }

    /**
     * Returns the palette image the document names.
     *
     * @param root The root of the document.
     * @return The key, empty for none.
     */
    private static String getPalette(JsonObject root)
    {
        String key = "";
        final JsonValue gradation = root.get("gradation");
        if (gradation != null && gradation.getKind() == JsonValue.Kind.OBJECT)
        {
            final JsonValue palette = gradation.asObject().get("palette");
            if (palette != null && palette.getKind() == JsonValue.Kind.STRING)
            {
                key = palette.asString();
            }
        }
        return key;
    }

    /**
     * Returns the color depths offered, the one of the document first.
     *
     * @param root The root of the document.
     * @return The depths.
     */
    private static List<String> getDepths(JsonObject root)
    {
        final JsonValue depth = root.get("colorDepth");
        final boolean isLong = depth != null && depth.getKind() == JsonValue.Kind.LONG;
        final boolean low = isLong && Integer.toString(depth.asInt()).equals(LOW);
        return low ? List.of(LOW, FULL) : List.of(FULL, LOW);
    }

    /**
     * Returns the last level line offered: the height of the level chosen, else some frames.
     *
     * @param preview The preview.
     * @return The line, positive.
     */
    private static int getLevelLines(LevelThemePreview preview)
    {
        return preview.getLevelHeight() > 0 ? preview.getLevelHeight()
                                            : preview.getFrameHeight() * DEFAULT_LEVEL_FRAMES;
    }

    /**
     * Private constructor.
     */
    private LevelThemeGeneration()
    {
        throw new UnsupportedOperationException();
    }
}
