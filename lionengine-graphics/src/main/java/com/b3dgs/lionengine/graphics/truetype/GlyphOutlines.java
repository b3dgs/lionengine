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

/**
 * The outlines of the glyphs of a font: the tables {@code loca} and {@code glyf}. A glyph has its own contours, or is
 * made of other glyphs, each with its place.
 */
final class GlyphOutlines
{
    /** Offset of the first part of a glyph made of others. */
    private static final int HEADER = 10;
    /** Most glyphs inside each other. */
    private static final int MAX_DEPTH = 8;
    /** Most parts of a glyph, the parts of its parts included. */
    private static final int MAX_PARTS = 256;
    /** Bytes of an offset of the long form of {@code loca}. */
    private static final int LONG = 4;
    /** Flag of a part: offsets of two bytes. */
    private static final int WORDS = 0x0001;
    /** Flag of a part: placed by an offset, not by points. */
    private static final int OFFSETS = 0x0002;
    /** Flag of a part: one scale. */
    private static final int SCALE = 0x0008;
    /** Flag of a part: another part follows. */
    private static final int MORE = 0x0020;
    /** Flag of a part: a scale by axis. */
    private static final int SCALES = 0x0040;
    /** Flag of a part: a matrix. */
    private static final int MATRIX = 0x0080;
    /** Flag of a part: the offset is scaled as the part. */
    private static final int SCALED_OFFSET = 0x0800;
    /** One, in the numbers of 2 bits before the point and 14 after. */
    private static final double FRACTION = 16_384.0;

    /** The table of the places of the glyphs. */
    private final FontData places;
    /** The table of the glyphs. */
    private final FontData glyphs;
    /** {@code true} for the long form of the places. */
    private final boolean longPlaces;
    /** The number of glyphs. */
    private final int count;
    /** The parts of the glyph read. */
    private int parts;

    /**
     * Creates the outlines.
     *
     * @param places The {@code loca} table.
     * @param glyphs The {@code glyf} table.
     * @param longPlaces {@code true} for the long form of the {@code loca} table.
     * @param count The number of glyphs of the font.
     */
    GlyphOutlines(FontData places, FontData glyphs, boolean longPlaces, int count)
    {
        super();

        this.places = places;
        this.glyphs = glyphs;
        this.longPlaces = longPlaces;
        this.count = count;
    }

    /**
     * Reads the outline of a glyph into a path.
     *
     * @param glyph The glyph.
     * @param path The path, cleared first.
     */
    void read(int glyph, GlyphPath path)
    {
        path.clear();
        parts = 0;
        add(glyph, path, GlyphPlace.SAME, 0);
    }

    /**
     * Returns the offset of a glyph in the table of the glyphs.
     *
     * @param glyph The glyph, the number of glyphs for the end of the last one.
     * @return The offset.
     */
    private int getOffset(int glyph)
    {
        return longPlaces ? places.getSize(glyph * LONG) : places.getUnsigned(glyph * 2) * 2;
    }

    /**
     * Adds the outline of a glyph to a path.
     *
     * @param glyph The glyph.
     * @param path The path.
     * @param place The place of the glyph in the one drawn.
     * @param depth The number of glyphs this one is inside.
     */
    private void add(int glyph, GlyphPath path, GlyphPlace place, int depth)
    {
        parts++;
        if (glyph >= count || depth > MAX_DEPTH || parts > MAX_PARTS)
        {
            throw glyphs.error("Glyph missing or too complex: " + glyph);
        }
        final int start = getOffset(glyph);
        if (getOffset(glyph + 1) > start)
        {
            final FontData data = glyphs.getRest(start);
            final int contours = data.getSigned(0);
            if (contours < 0)
            {
                addParts(data, path, place, depth);
            }
            else
            {
                new GlyphPoints(data, contours).addTo(path, place);
            }
        }
    }

    /**
     * Adds the parts of a glyph made of others to a path.
     *
     * @param data The data of the glyph.
     * @param path The path.
     * @param place The place of the glyph in the one drawn.
     * @param depth The number of glyphs this one is inside.
     */
    private void addParts(FontData data, GlyphPath path, GlyphPlace place, int depth)
    {
        int offset = HEADER;
        int flags = MORE;
        while ((flags & MORE) != 0)
        {
            flags = data.getUnsigned(offset);
            final int glyph = data.getUnsigned(offset + 2);
            final int moves = offset + 2 + 2;
            final int matrix = moves + ((flags & WORDS) == 0 ? 2 : LONG);
            add(glyph, path, place.with(readPlace(data, flags, moves, matrix)), depth + 1);
            offset = matrix + getMatrixSize(flags);
        }
    }

    /**
     * Returns the bytes of the matrix of a part.
     *
     * @param flags The flags of the part.
     * @return The number of bytes.
     */
    private static int getMatrixSize(int flags)
    {
        final int size;
        if ((flags & SCALE) != 0)
        {
            size = 2;
        }
        else if ((flags & SCALES) != 0)
        {
            size = 2 + 2;
        }
        else if ((flags & MATRIX) != 0)
        {
            size = LONG * 2;
        }
        else
        {
            size = 0;
        }
        return size;
    }

    /**
     * Reads the place of a part.
     *
     * @param data The data of the glyph.
     * @param flags The flags of the part.
     * @param moves The offset of the moves.
     * @param matrix The offset of the matrix.
     * @return The place.
     */
    private static GlyphPlace readPlace(FontData data, int flags, int moves, int matrix)
    {
        if ((flags & OFFSETS) == 0)
        {
            throw data.error("Part of a glyph placed by points, which is not read");
        }
        final boolean words = (flags & WORDS) != 0;
        final double dx = words ? data.getSigned(moves) : (byte) data.getByte(moves);
        final double dy = words ? data.getSigned(moves + 2) : (byte) data.getByte(moves + 1);
        final int size = getMatrixSize(flags);
        final boolean full = size == LONG * 2;
        final double xx = readFraction(data, matrix, size > 0, 1.0);
        final double yy = readFraction(data, matrix + size - 2, size > 0, 1.0);
        final double xy = readFraction(data, matrix + 2, full, 0.0);
        final double yx = readFraction(data, matrix + LONG, full, 0.0);
        final boolean scaled = (flags & SCALED_OFFSET) != 0;
        return new GlyphPlace(xx,
                              xy,
                              yx,
                              yy,
                              scaled ? dx * Math.sqrt(xx * xx + xy * xy) : dx,
                              scaled ? dy * Math.sqrt(yx * yx + yy * yy) : dy);
    }

    /**
     * Reads a number of 2 bits before the point and 14 after, if the part has it.
     *
     * @param data The data.
     * @param offset The offset of the number.
     * @param present {@code true} if the part has it.
     * @param without The number of a part without it.
     * @return The number.
     */
    private static double readFraction(FontData data, int offset, boolean present, double without)
    {
        return present ? data.getSigned(offset) / FRACTION : without;
    }
}
