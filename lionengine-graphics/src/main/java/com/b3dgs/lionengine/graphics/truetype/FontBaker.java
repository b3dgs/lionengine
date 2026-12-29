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

import java.util.BitSet;
import java.util.stream.IntStream;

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

    /** The font. */
    private final TrueTypeFont font;
    /** The pixels per unit of the font. */
    private final double scale;
    /** The characters drawn. */
    private final String characters;
    /** The rules of the scripts whose letters change, {@code null} without one. */
    private final TrueTypeShaper shaper;
    /** The glyph of each character in the font, then those that only the rules give. */
    private final int[] glyphs;
    /** The pixels of the glyphs. */
    private final GlyphPictures pictures;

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
        final FontScripts scripts = new FontScripts(font, characters);
        final BitSet ruled = scripts.getGlyphs(font);
        final GlyphMap numbers = new GlyphMap();
        glyphs = choose(ruled, numbers);
        shaper = ruled.isEmpty() ? null : new TrueTypeShaper(scripts, numbers, scale);
        if (font.getGlyph(SPACE) == CharacterMap.MISSING)
        {
            throw createError("No space character", source);
        }
        pictures = new GlyphPictures(font, glyphs, ruled, scale, settings.smooth());
        if (!pictures.isPlaced())
        {
            throw createError(glyphs.length + " glyphs of " + settings.size() + " pixels do not fit in an image of "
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
     * Returns the glyphs to draw: the one of each character, then the others that the rules may give.
     *
     * @param ruled The glyphs that the rules may give.
     * @param numbers The number of each glyph, filled.
     * @return The glyphs of the file, by number.
     */
    private int[] choose(BitSet ruled, GlyphMap numbers)
    {
        final IntStream.Builder chosen = IntStream.builder();
        int count = 0;
        for (int i = 0; i < characters.length(); i++)
        {
            final int glyph = font.getGlyph(characters.charAt(i));
            numbers.put(glyph, count);
            chosen.add(glyph);
            count++;
        }
        for (int glyph = ruled.nextSetBit(0); glyph >= 0; glyph = ruled.nextSetBit(glyph + 1))
        {
            if (numbers.get(glyph) == GlyphMap.NONE)
            {
                numbers.put(glyph, count);
                chosen.add(glyph);
                count++;
            }
        }
        return chosen.build().toArray();
    }

    /**
     * Creates the image of the characters.
     *
     * @return The image.
     */
    PixelBuffer getImage()
    {
        return pictures.createImage();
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
        final int gap = GlyphPictures.round(font.getGap() * scale);
        final BitmapFontBuilder builder = new BitmapFontBuilder(Math.max(1, base + depth + gap));
        for (int i = 0; i < glyphs.length; i++)
        {
            final FontGlyph glyph = pictures.createGlyph(i, base);
            if (i < characters.length())
            {
                builder.glyph(characters.charAt(i), glyph);
            }
            else
            {
                builder.addGlyph(glyph);
            }
            if (i < characters.length() && font.isFirst(glyphs[i]))
            {
                addKerning(builder, i);
            }
        }
        return builder.shaper(shaper).build(sheet);
    }

    /**
     * Adds the kerning of the pairs that start with a character, but those rounded to zero.
     *
     * @param builder The builder.
     * @param first The index of the character.
     */
    private void addKerning(BitmapFontBuilder builder, int first)
    {
        for (int second = 0; second < characters.length(); second++)
        {
            final int amount = GlyphPictures.round(font.getKerning(glyphs[first], glyphs[second]) * scale);
            if (amount != 0)
            {
                builder.kerning(characters.charAt(first), characters.charAt(second), amount);
            }
        }
    }
}
