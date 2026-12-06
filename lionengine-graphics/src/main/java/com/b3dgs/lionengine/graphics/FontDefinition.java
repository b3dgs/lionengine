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
package com.b3dgs.lionengine.graphics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Content of a BMFont text file, read and checked by {@link FontLoader}, and the check of its page image once loaded
 * (REQ-TEXT-002, ADR-0195).
 *
 * <p>
 * Lines end at {@code \n}, a {@code \r} right before it being dropped; blank lines are ignored. The first line must
 * have the tag {@code info}. The lines {@code common}, {@code page}, {@code char} and {@code kerning} are read; every
 * other line is ignored past its tag, and so is every other key of the lines read. Every check is done before the page
 * image is loaded, but the size of the image, so that the font built from the result never refuses it.
 * </p>
 */
final class FontDefinition implements SheetContent
{
    /** Tag of the first line. */
    private static final String TAG_INFO = "info";
    /** Tag of the common line. */
    private static final String TAG_COMMON = "common";
    /** Tag of the page line. */
    private static final String TAG_PAGE = "page";
    /** Tag of a character line. */
    private static final String TAG_CHAR = "char";
    /** Tag of a kerning line. */
    private static final String TAG_KERNING = "kerning";

    /** Key of the line height. */
    private static final String LINE_HEIGHT = "lineHeight";
    /** Key of the page width. */
    private static final String SCALE_W = "scaleW";
    /** Key of the page height. */
    private static final String SCALE_H = "scaleH";
    /** Key of the number of pages. */
    private static final String PAGES = "pages";
    /** Key of an id. */
    private static final String ID = "id";
    /** Key of the page file. */
    private static final String FILE = "file";
    /** Key of the left edge of a glyph. */
    private static final String X = "x";
    /** Key of the top edge of a glyph. */
    private static final String Y = "y";
    /** Key of the width of a glyph. */
    private static final String WIDTH = "width";
    /** Key of the height of a glyph. */
    private static final String HEIGHT = "height";
    /** Key of the horizontal offset of a glyph. */
    private static final String XOFFSET = "xoffset";
    /** Key of the vertical offset of a glyph. */
    private static final String YOFFSET = "yoffset";
    /** Key of the advance of a glyph. */
    private static final String XADVANCE = "xadvance";
    /** Key of the first character of a kerning pair. */
    private static final String FIRST = "first";
    /** Key of the second character of a kerning pair. */
    private static final String SECOND = "second";
    /** Key of the amount of a kerning pair. */
    private static final String AMOUNT = "amount";
    /** Separator of the path and of the folders of a key. */
    private static final char SLASH = '/';
    /** Separator of the path of an error. */
    private static final char DOT = '.';
    /** The space, which the file must list. */
    private static final int SPACE = ' ';
    /** Shift of the first character in the key of a kerning pair. */
    private static final int PAIR_SHIFT = 16;
    /** Number of character codes. */
    private static final int CODES = Character.MAX_VALUE + 1;
    /** Error message of a file of another form. */
    private static final String ERROR_FORM = "Not a BMFont text file (the XML and binary forms are not read)";
    /** Error message of a line given twice. */
    private static final String ERROR_LINE_TWICE = "Line given twice: ";
    /** Error message of a missing line. */
    private static final String ERROR_LINE_MISSING = "Missing line: ";
    /** Error message of a value below 0. */
    private static final String ERROR_NEGATIVE = "Value below 0";
    /** Error message of a value below 1. */
    private static final String ERROR_POSITIVE = "Value below 1";
    /** Error message of several pages. */
    private static final String ERROR_PAGES = "Several pages: ";
    /** End of the error message of several pages. */
    private static final String ERROR_PAGES_END = "; one page is read";
    /** Error message of a page other than {@code 0}. */
    private static final String ERROR_PAGE = "Page other than 0: ";
    /** Error message of an empty page file. */
    private static final String ERROR_FILE = "Empty page file";
    /** Error message of a glyph outside the page. */
    private static final String ERROR_OUTSIDE = "Glyph outside the page of ";
    /** Error message of a character listed twice. */
    private static final String ERROR_CHAR_TWICE = "Character listed twice: ";
    /** Error message of a missing space. */
    private static final String ERROR_SPACE = "No space character (id=32)";
    /** Error message of a kerning pair listed twice. */
    private static final String ERROR_PAIR_TWICE = "Kerning pair listed twice: ";
    /** Error message of a page image smaller than the page. */
    private static final String ERROR_IMAGE = "Page image smaller than ";
    /** Separator of the sizes of the messages. */
    private static final String BY = " by ";
    /** Unit of the messages. */
    private static final String PIXELS = " pixels";

    /**
     * Tells whether a character code is a {@code char} value.
     *
     * @param code The code.
     * @return {@code true} from {@code 0} to {@code 65535}.
     */
    private static boolean isChar(int code)
    {
        return code >= 0 && code <= Character.MAX_VALUE;
    }

    /**
     * Tells whether a line is blank.
     *
     * @param text The text of the file.
     * @param start The index of the first character of the line.
     * @param end The index after the last character of the line.
     * @return {@code true} if the line holds only spaces and tabs.
     */
    private static boolean isBlank(String text, int start, int end)
    {
        return FontLine.skipBlanks(text, start, end) == end;
    }

    /** The source of the file, for the errors. */
    private final String source;
    /** The first line. */
    private FontLine info;
    /** The common line. */
    private FontLine common;
    /** The page line. */
    private FontLine page;
    /** The character lines, in the order of the file. */
    private final List<FontLine> chars = new ArrayList<>();
    /** The kerning lines, in the order of the file. */
    private final List<FontLine> kernings = new ArrayList<>();
    /** The height of a line. */
    private int lineHeight;
    /** The width of the page. */
    private int pageWidth;
    /** The height of the page. */
    private int pageHeight;
    /** The key of the page image. */
    private ResourceKey image;
    /** The characters, in glyph order. */
    private final StringBuilder characters = new StringBuilder();
    /** The glyph of each character code, {@link BitmapFont#NO_GLYPH} if none. */
    private final int[] glyphs = new int[CODES];
    /** The metrics of the glyphs, {@link BitmapFont#GLYPH_METRICS} values per glyph. */
    private int[] metrics;
    /** The kerning pairs, {@link BitmapFont#KERNING} values per pair. */
    private int[] kerning;

    /**
     * Reads and checks a file, except the size of its page image.
     *
     * @param text The text of the file, decoded.
     * @param key The key of the file.
     * @throws DefinitionException If the file is not valid.
     */
    FontDefinition(String text, ResourceKey key)
    {
        super();

        source = key.path();
        Arrays.fill(glyphs, BitmapFont.NO_GLYPH);
        readLines(text);
        if (info == null)
        {
            throw new DefinitionException(ERROR_FORM, source, 1, 1, TAG_INFO);
        }
        readCommon(require(common, TAG_COMMON));
        readPage(require(page, TAG_PAGE), key);
        readChars();
        readKernings();
    }

    /**
     * Reads the lines of the file and keeps those of the tags read.
     *
     * @param text The text of the file.
     * @throws DefinitionException If the first line is not {@code info}, a line is malformed or given twice.
     */
    private void readLines(String text)
    {
        final int length = text.length();
        int start = 0;
        int number = 1;
        boolean more = true;
        while (more)
        {
            final int newline = text.indexOf('\n', start);
            more = newline >= 0;
            int end = more ? newline : length;
            if (more && end > start && text.charAt(end - 1) == '\r')
            {
                end--;
            }
            if (!isBlank(text, start, end))
            {
                keep(new FontLine(source, number, text, start, end));
            }
            start = newline + 1;
            number++;
        }
    }

    /**
     * Keeps a line that is not blank.
     *
     * @param line The line.
     * @throws DefinitionException If the first line is not {@code info}, the line is malformed or given twice.
     */
    private void keep(FontLine line)
    {
        final String tag = line.getTag();
        if (info == null)
        {
            if (!TAG_INFO.equals(tag))
            {
                throw line.errorAtTag(TAG_INFO, ERROR_FORM);
            }
            info = line;
        }
        else if (TAG_COMMON.equals(tag))
        {
            common = once(common, line);
        }
        else if (TAG_PAGE.equals(tag))
        {
            page = once(page, line);
        }
        else if (TAG_CHAR.equals(tag))
        {
            line.readPairs();
            chars.add(line);
        }
        else if (TAG_KERNING.equals(tag))
        {
            line.readPairs();
            kernings.add(line);
        }
    }

    /**
     * Reads a line that may be given once.
     *
     * @param current The line already read, {@code null} if none.
     * @param line The line.
     * @return The line.
     * @throws DefinitionException If the line is given twice or malformed.
     */
    private static FontLine once(FontLine current, FontLine line)
    {
        if (current != null)
        {
            throw line.errorAtTag(line.getTag(), ERROR_LINE_TWICE + line.getTag());
        }
        line.readPairs();
        return line;
    }

    /**
     * Returns a required line.
     *
     * @param line The line, {@code null} if missing.
     * @param tag The tag of the line.
     * @return The line.
     * @throws DefinitionException If the line is missing, located at the {@code info} tag.
     */
    private FontLine require(FontLine line, String tag)
    {
        if (line == null)
        {
            throw info.errorAtTag(tag, ERROR_LINE_MISSING + tag);
        }
        return line;
    }

    /**
     * Reads the common line.
     *
     * @param line The line.
     * @throws DefinitionException If a value is missing or invalid.
     */
    private void readCommon(FontLine line)
    {
        lineHeight = readPositive(line, LINE_HEIGHT);
        pageWidth = readPositive(line, SCALE_W);
        pageHeight = readPositive(line, SCALE_H);
        final int pages = readPositive(line, PAGES);
        if (pages != 1)
        {
            throw line.error(PAGES, ERROR_PAGES + pages + ERROR_PAGES_END);
        }
    }

    /**
     * Reads the page line.
     *
     * @param line The line.
     * @param key The key of the font file.
     * @throws DefinitionException If a value is missing or invalid.
     */
    private void readPage(FontLine line, ResourceKey key)
    {
        final int id = line.getInt(ID);
        if (id != 0)
        {
            throw line.error(ID, ERROR_PAGE + id);
        }
        final String file = line.getString(FILE);
        if (file.isEmpty())
        {
            throw line.error(FILE, ERROR_FILE);
        }
        final int folder = key.path().lastIndexOf(SLASH);
        final String path = folder < 0 ? file : key.path().substring(0, folder + 1) + file;
        try
        {
            image = new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = line.error(FILE, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads the character lines.
     *
     * @throws DefinitionException If no character is listed, a value is missing or invalid, a character is listed
     *             twice, or the space is not listed.
     */
    private void readChars()
    {
        final int count = chars.size();
        if (count == 0)
        {
            throw info.errorAtTag(TAG_CHAR, ERROR_LINE_MISSING + TAG_CHAR);
        }
        final int[] values = new int[count * BitmapFont.GLYPH_METRICS];
        for (int i = 0; i < count; i++)
        {
            readChar(chars.get(i), values);
        }
        if (glyphs[SPACE] == BitmapFont.NO_GLYPH)
        {
            throw info.errorAtTag(TAG_CHAR + DOT + ID, ERROR_SPACE);
        }
        metrics = Arrays.copyOf(values, characters.length() * BitmapFont.GLYPH_METRICS);
    }

    /**
     * Reads a character line, and adds its glyph unless its id is not a {@code char} value: its metrics are written
     * after those of the glyphs added so far, and overwritten by the next line if its id is skipped.
     *
     * @param line The line.
     * @param values The metrics of the glyphs, room for one more.
     * @throws DefinitionException If a value is missing or invalid, or the character is listed twice.
     */
    private void readChar(FontLine line, int[] values)
    {
        final int base = characters.length() * BitmapFont.GLYPH_METRICS;
        values[base + BitmapFont.X] = readNotNegative(line, X);
        values[base + BitmapFont.Y] = readNotNegative(line, Y);
        values[base + BitmapFont.WIDTH] = readNotNegative(line, WIDTH);
        values[base + BitmapFont.HEIGHT] = readNotNegative(line, HEIGHT);
        values[base + BitmapFont.OFFSET_X] = line.getInt(XOFFSET);
        values[base + BitmapFont.OFFSET_Y] = line.getInt(YOFFSET);
        values[base + BitmapFont.ADVANCE] = readNotNegative(line, XADVANCE);
        if (line.has(TAG_PAGE) && line.getInt(TAG_PAGE) != 0)
        {
            throw line.error(TAG_PAGE, ERROR_PAGE + line.getInt(TAG_PAGE));
        }
        checkInside(line, WIDTH, (long) values[base + BitmapFont.X] + values[base + BitmapFont.WIDTH], pageWidth);
        checkInside(line, HEIGHT, (long) values[base + BitmapFont.Y] + values[base + BitmapFont.HEIGHT], pageHeight);
        final int id = line.getInt(ID);
        if (isChar(id))
        {
            if (glyphs[id] != BitmapFont.NO_GLYPH)
            {
                throw line.error(ID, ERROR_CHAR_TWICE + id);
            }
            glyphs[id] = characters.length();
            characters.append((char) id);
        }
    }

    /**
     * Checks that a glyph ends inside the page along an axis.
     *
     * @param line The line.
     * @param key The key of the size, where an error is located.
     * @param edge The far edge of the glyph.
     * @param size The size of the page along the axis.
     * @throws DefinitionException If the edge passes the page.
     */
    private void checkInside(FontLine line, String key, long edge, int size)
    {
        if (edge > size)
        {
            throw line.error(key, ERROR_OUTSIDE + pageWidth + BY + pageHeight + PIXELS);
        }
    }

    /**
     * Reads the kerning lines, skipping the pairs of characters the file does not list.
     *
     * @throws DefinitionException If a value is missing or invalid, or a pair is listed twice.
     */
    private void readKernings()
    {
        final int count = kernings.size();
        final int[] values = new int[count * BitmapFont.KERNING];
        final Set<Integer> pairs = new HashSet<>();
        int size = 0;
        for (int i = 0; i < count; i++)
        {
            final FontLine line = kernings.get(i);
            final int first = line.getInt(FIRST);
            final int second = line.getInt(SECOND);
            final int amount = line.getInt(AMOUNT);
            if (isListed(first) && isListed(second))
            {
                if (!pairs.add(Integer.valueOf(first << PAIR_SHIFT | second)))
                {
                    throw line.error(FIRST, ERROR_PAIR_TWICE + first + ' ' + second);
                }
                values[size] = first;
                values[size + 1] = second;
                values[size + 2] = amount;
                size += BitmapFont.KERNING;
            }
        }
        kerning = Arrays.copyOf(values, size);
    }

    /**
     * Tells whether a character code is a character of the file.
     *
     * @param code The code.
     * @return {@code true} if it is a {@code char} value the file lists.
     */
    private boolean isListed(int code)
    {
        return isChar(code) && glyphs[code] != BitmapFont.NO_GLYPH;
    }

    /**
     * Reads a required whole number, zero or positive.
     *
     * @param line The line.
     * @param key The key.
     * @return The value.
     * @throws DefinitionException If the key is missing, or the value is not a whole number or is below {@code 0}.
     */
    private static int readNotNegative(FontLine line, String key)
    {
        final int value = line.getInt(key);
        if (value < 0)
        {
            throw line.error(key, ERROR_NEGATIVE);
        }
        return value;
    }

    /**
     * Reads a required positive whole number.
     *
     * @param line The line.
     * @param key The key.
     * @return The value.
     * @throws DefinitionException If the key is missing, or the value is not a whole number or is below {@code 1}.
     */
    private static int readPositive(FontLine line, String key)
    {
        final int value = line.getInt(key);
        if (value < 1)
        {
            throw line.error(key, ERROR_POSITIVE);
        }
        return value;
    }

    /**
     * Returns the key of the page image.
     *
     * @return The key: the folder of the font file followed by the page file.
     */
    ResourceKey getImage()
    {
        return image;
    }

    /**
     * Returns the grid of the page: one cell of the size of the page.
     *
     * @return The grid.
     */
    SheetGrid getGrid()
    {
        return new SheetGrid(pageWidth, pageHeight, 1, 1, 0, 0);
    }

    /**
     * Returns the height of a line.
     *
     * @return The line height in pixels at scale {@code 1}, positive.
     */
    int getLineHeight()
    {
        return lineHeight;
    }

    /**
     * Returns the characters.
     *
     * @return The characters of the glyphs, in the order of the file, ids outside {@code char} values skipped.
     */
    String getCharacters()
    {
        return characters.toString();
    }

    /**
     * Returns the metrics.
     *
     * @return The metrics, {@link BitmapFont#GLYPH_METRICS} values per glyph, owned by the caller.
     */
    int[] getMetrics()
    {
        return metrics;
    }

    /**
     * Returns the kerning pairs.
     *
     * @return The pairs, {@link BitmapFont#KERNING} values per pair, owned by the caller.
     */
    int[] getKerning()
    {
        return kerning;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The image must be at least as large as the page; a larger image is accepted.
     * </p>
     */
    @Override
    public void check(int width, int height)
    {
        final String message = ERROR_IMAGE + pageWidth + BY + pageHeight + PIXELS + ": " + width + BY + height;
        if (width < pageWidth)
        {
            throw common.error(SCALE_W, message);
        }
        if (height < pageHeight)
        {
            throw common.error(SCALE_H, message);
        }
    }

    @Override
    public Map<String, Animation> getAnimations()
    {
        return Collections.emptyMap();
    }

    @Override
    public Map<String, ColorMapping> getTemplates()
    {
        return Collections.emptyMap();
    }
}
