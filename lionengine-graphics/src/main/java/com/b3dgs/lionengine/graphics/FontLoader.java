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

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads proportional bitmap fonts from BMFont text files (REQ-TEXT-002, ADR-0195, ADR-0163).
 *
 * <p>
 * The file is the text form of BMFont ({@code .fnt}), written by BMFont, Hiero and Littera, read whole, at most 1 MiB
 * (1,048,576 bytes), as UTF-8. Lines end at {@code \n}, a {@code \r} right before it being dropped; blank lines (spaces
 * and tabs only) are ignored. A line is a tag followed by {@code key=value} pairs separated by spaces or tabs; a value
 * is quoted ({@code "..."}, no escape, spaces allowed inside) or a run of characters up to the next space or tab; a
 * whole number is an optional {@code -} and decimal digits that fit an {@code int}. The first line must have the tag
 * {@code info}, which refuses the XML and binary forms of BMFont. The loader reads:
 * </p>
 *
 * <ul>
 * <li>{@code common}, exactly one line: {@code lineHeight}, {@code scaleW} and {@code scaleH} (the size of the page),
 * positive, and {@code pages} equal to {@code 1};</li>
 * <li>{@code page}, exactly one line: {@code id} equal to {@code 0} and {@code file}, not empty, the page image, whose
 * key is the folder of the font file followed by {@code /} and the file;</li>
 * <li>{@code char}, at least one line: {@code id}, {@code x}, {@code y}, {@code width}, {@code height},
 * {@code xoffset}, {@code yoffset} and {@code xadvance}; {@code x}, {@code y}, {@code width}, {@code height} and
 * {@code xadvance} zero or positive; the rectangle inside the page; {@code page} optional and {@code 0} when given;
 * each id once; a line whose id is not a {@code char} value ({@code 0} to {@code 65535}) is checked, then skipped, as
 * the {@code id=-1} glyph BMFont writes; the space ({@code id=32}) required;</li>
 * <li>{@code kerning}: {@code first}, {@code second} and {@code amount}; a pair whose characters the file does not list
 * is skipped; each pair once.</li>
 * </ul>
 *
 * <p>
 * Every other key of these lines, the lines {@code info}, {@code chars} and {@code kernings} past their tag and every
 * other tag are ignored; a key given twice on one line is an error. Every error of the file is a
 * {@link DefinitionException} with the key of the file, the line, the column of the faulty value (of the tag for a
 * missing key, of the {@code info} tag for a missing line) and the path {@code <tag>.<key>}.
 * </p>
 *
 * <p>
 * The page image is added to the group as a sheet of one cell of the size of the page, under the key of the font
 * file: an image smaller than the page is refused before the sheet is created, a larger one is accepted. A failed
 * load adds nothing to the group and caches nothing. The font holds no image: the sheet belongs to the group and is
 * released with it. Threads: {@link #load(SheetGroup, ResourceKey)} runs on the runtime thread, like the group; the
 * loader keeps no state between loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class FontLoader
{
    /** Largest size of a font file in bytes: 1 MiB (ADR-0163 decision 3). */
    static final int MAX_SIZE = 1_048_576;

    /** Half of the page, for the pivot of the sheet. */
    private static final double HALF = 2.0;
    /** Error message of a file larger than {@link #MAX_SIZE}. */
    private static final String ERROR_SIZE = "File larger than " + MAX_SIZE + " bytes";

    /** The resources of the fonts. */
    private final Resources resources;

    /**
     * Creates a loader.
     *
     * @param resources The resources the font files and their page images are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public FontLoader(Resources resources)
    {
        super();

        Checks.notNull(resources, "Resources");
        this.resources = resources;
    }

    /**
     * Loads a font from its file, and adds its page image to a group as a sheet of one cell, under the key of the file.
     *
     * @param group The group receiving the sheet of the page (never {@code null}).
     * @param key The resource key of the font file, also the id of the sheet (never {@code null}).
     * @return The font, whose {@link BitmapFont#getSheet()} is also returned by {@code group.get(key)}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the key is already an id of the group, if the group handle is released, if the
     *             image would exceed the limit of the cache, or if called on another thread than the owner of the
     *             cache.
     * @throws ResourceException If the file or its page image is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is larger than 1 MiB (on line 1, column 1, without path) or not valid, or
     *             its page image is smaller than the page.
     * @throws ImageDecodingException If the page image cannot be decoded.
     */
    public BitmapFont load(SheetGroup group, ResourceKey key)
    {
        Checks.notNull(group, "Group");
        Checks.notNull(key, "Key");
        group.checkUsable();
        final byte[] bytes = resources.readBytes(key, MAX_SIZE);
        if (bytes.length > MAX_SIZE)
        {
            throw new DefinitionException(ERROR_SIZE, key.path(), 1, 1, null);
        }
        final FontDefinition definition = new FontDefinition(new String(bytes, StandardCharsets.UTF_8), key);
        final SheetGrid grid = definition.getGrid();
        final SpriteSheet sheet = group.add(key,
                                            definition.getImage(),
                                            grid,
                                            grid.cellWidth() / HALF,
                                            grid.cellHeight() / HALF,
                                            definition);
        return new BitmapFont(sheet,
                              definition.getLineHeight(),
                              definition.getCharacters(),
                              definition.getMetrics(),
                              definition.getKerning());
    }
}
