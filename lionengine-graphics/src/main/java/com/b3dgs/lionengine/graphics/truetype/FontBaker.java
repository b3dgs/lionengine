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
package com.b3dgs.lionengine.graphics.truetype;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.BitmapFontBuilder;
import com.b3dgs.lionengine.graphics.FontGlyph;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SpriteSheet;

/**
 * Draws the characters of a font at a size, and gives their image and the font over it.
 */
final class FontBaker
{
    /** The space, which every font has. */
    private static final char SPACE = ' ';
    /** Half, to round to the nearest. */
    private static final double HALF = 0.5;

    /**
     * Rounds a measure to the nearest whole pixel.
     *
     * @param value The measure.
     * @return The pixels.
     */
    private static int round(double value)
    {
        return (int) Math.floor(value + HALF);
    }

    /** The font. */
    private final TrueTypeFont font;
    /** The pixels per unit of the font. */
    private final double scale;
    /** The characters drawn. */
    private final String characters;
    /** The glyph of each character in the font. */
    private final int[] glyphs;
    /** The pixels of each character. */
    private final int[][] pictures;
    /** The left edge of each character, in pixels from the pen. */
    private final int[] lefts;
    /** The top edge of each character, in pixels over the base line. */
    private final int[] tops;
    /** The width of each character. */
    private final int[] widths;
    /** The height of each character. */
    private final int[] heights;
    /** The places of the characters in the image. */
    private final GlyphPage page;

    /**
     * Draws the characters.
     *
     * @param font The font.
     * @param source The source of the font, for the errors.
     * @param settings The size, the characters and the edges.
     */
    FontBaker(TrueTypeFont font, String source, TrueTypeSettings settings)
    {
        super();

        this.font = font;
        scale = font.getScale(settings.size());
        characters = choose(settings.characters());
        final int count = characters.length();
        glyphs = new int[count];
        pictures = new int[count][];
        lefts = new int[count];
        tops = new int[count];
        widths = new int[count];
        heights = new int[count];
        if (font.getGlyph(SPACE) == CharacterMap.MISSING)
        {
            throw createError("No space character", source);
        }
        draw(new GlyphRaster(scale, settings.smooth()));
        page = new GlyphPage(widths, heights);
        if (!page.isPlaced())
        {
            throw createError(count + " characters of " + settings.size() + " pixels do not fit in an image of "
                              + GlyphPage.MAX_SIZE + " pixels a side",
                              source);
        }
    }

    /**
     * Creates an error about the whole file.
     *
     * @param message The message.
     * @param source The source of the font.
     * @return The error.
     */
    private static DefinitionException createError(String message, String source)
    {
        return new DefinitionException(message, source, 1, 1, null);
    }

    /**
     * Returns the characters to draw that the font has: the space first, then each one once, in order.
     *
     * @param asked The characters asked for.
     * @return The characters.
     */
    private String choose(String asked)
    {
        final boolean[] seen = new boolean[Character.MAX_VALUE + 1];
        final StringBuilder chosen = new StringBuilder().append(SPACE);
        seen[SPACE] = true;
        for (int i = 0; i < asked.length(); i++)
        {
            final char character = asked.charAt(i);
            final boolean known = seen[character] || Character.isISOControl(character);
            if (!known && font.getGlyph(character) != CharacterMap.MISSING)
            {
                chosen.append(character);
            }
            seen[character] = true;
        }
        return chosen.toString();
    }

    /**
     * Draws each character.
     *
     * @param raster The raster.
     */
    private void draw(GlyphRaster raster)
    {
        final GlyphPath path = new GlyphPath();
        for (int i = 0; i < glyphs.length; i++)
        {
            glyphs[i] = font.getGlyph(characters.charAt(i));
            font.readOutline(glyphs[i], path);
            pictures[i] = raster.draw(path);
            lefts[i] = raster.getLeft();
            tops[i] = raster.getTop();
            widths[i] = raster.getWidth();
            heights[i] = raster.getHeight();
        }
    }

    /**
     * Creates the image of the characters.
     *
     * @return The image.
     */
    PixelBuffer getImage()
    {
        return page.draw(pictures);
    }

    /**
     * Builds the font over the image, once it is the one of a sheet.
     *
     * @param sheet The sheet of the image.
     * @return The font.
     */
    BitmapFont build(SpriteSheet sheet)
    {
        final int base = (int) Math.ceil(font.getAscent() * scale);
        final int depth = (int) Math.ceil(font.getDescent() * scale);
        final int gap = round(font.getGap() * scale);
        final BitmapFontBuilder builder = new BitmapFontBuilder(Math.max(1, base + depth + gap));
        for (int i = 0; i < glyphs.length; i++)
        {
            builder.glyph(characters.charAt(i),
                          new FontGlyph(page.getLeft(i),
                                        page.getTop(i),
                                        widths[i],
                                        heights[i],
                                        lefts[i],
                                        base - tops[i],
                                        round(font.getAdvance(glyphs[i]) * scale)));
            if (font.isFirst(glyphs[i]))
            {
                addKerning(builder, i);
            }
        }
        return builder.build(sheet);
    }

    /**
     * Adds the kerning of the pairs that start with a character, but those rounded to zero.
     *
     * @param builder The builder.
     * @param first The index of the character.
     */
    private void addKerning(BitmapFontBuilder builder, int first)
    {
        for (int second = 0; second < glyphs.length; second++)
        {
            final int amount = round(font.getKerning(glyphs[first], glyphs[second]) * scale);
            if (amount != 0)
            {
                builder.kerning(characters.charAt(first), characters.charAt(second), amount);
            }
        }
    }
}
