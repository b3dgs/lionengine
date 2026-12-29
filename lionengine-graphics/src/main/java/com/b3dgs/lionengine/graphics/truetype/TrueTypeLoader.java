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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads fonts from TrueType files ({@code .ttf}): draws the characters asked for, at the size asked for, into one
 * image, and gives a {@link BitmapFont} (REQ-TEXT-005, REQ-TEXT-006, ADR-0606).
 *
 * <p>
 * The font is a {@link BitmapFont} as any other: a text box, a widget or a debug overlay takes it. Its glyphs are
 * white, so that the tint of a text is its color; its measures are rounded to whole pixels, and it is not drawn again
 * at another scale of the text: load it once per size, each under an id of its own. The hints of the font are not used.
 * </p>
 *
 * <p>
 * Read: a file of one font with TrueType outlines, at most {@link #MAX_FILE_SIZE} bytes, its map of Unicode characters
 * and its kerning (the feature {@code kern} of its {@code GPOS} table, else its {@code kern} table). A character the
 * font does not have is left out, and drawn as a missing character of a {@link BitmapFont};
 * {@link BitmapFont#has(char)}
 * tells. Every refusal is a {@link DefinitionException} with the key of the file and, as path, the table at fault.
 * </p>
 *
 * <p>
 * The image is cached under the id of the font and its settings, and the sheet is added to the group, which releases
 * them; a failed load adds nothing. The loader keeps no state between two loads. Reading and drawing are done during
 * the call, so load the fonts with the scene. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TrueTypeLoader
{
    /** Largest size of a font file, in bytes: 32 MiB. */
    public static final int MAX_FILE_SIZE = 33_554_432;

    /** The resources of the fonts. */
    private final Resources resources;

    /**
     * Creates a loader.
     *
     * @param resources The resources the font files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public TrueTypeLoader(Resources resources)
    {
        super();

        Checks.notNull(resources, "Resources");
        this.resources = resources;
    }

    /**
     * Loads a font, and adds its image to a group as a sheet of one cell.
     *
     * @param group The group receiving the sheet (never {@code null}).
     * @param id The id of the sheet, unique in the group (never {@code null}): one per file and size.
     * @param file The resource key of the font file (never {@code null}).
     * @param settings The size, the characters and the edges (never {@code null}).
     * @return The font, whose {@link BitmapFont#getSheet()} is also returned by {@code group.get(id)}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the id is already in the group, if the group handle is released, if the image
     *             would exceed the limit of the cache, or if called on another thread than the owner of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing ({@code MISSING}) or cannot be
     *             read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is larger than {@link #MAX_FILE_SIZE}, is not a font this loader reads or
     *             is damaged, or if the glyphs do not fit in an image of 2048 by 2048 pixels.
     */
    public BitmapFont load(SheetGroup group, ResourceKey id, ResourceKey file, TrueTypeSettings settings)
    {
        Checks.notNull(group, "Group");
        Checks.notNull(id, "Id");
        Checks.notNull(file, "File");
        Checks.notNull(settings, "Settings");
        final byte[] bytes = resources.readBytes(file, MAX_FILE_SIZE);
        if (bytes.length > MAX_FILE_SIZE)
        {
            throw new DefinitionException("File larger than " + MAX_FILE_SIZE + " bytes", file.path(), 1, 1, null);
        }
        final FontBaker baker = new FontBaker(new TrueTypeFont(bytes, file.path()), file.path(), settings);
        final PixelBuffer image = baker.getImage();
        final SheetGrid grid = new SheetGrid(image.getWidth(), image.getHeight());
        return baker.build(group.add(id, file.path() + ' ' + settings, image, grid));
    }
}
