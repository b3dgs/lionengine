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

import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads sprite sheets from their definition files into a {@link SheetGroup} (ADR-0028, ADR-0032, ADR-0033,
 * ADR-0057, REQ-SHEET-003, REQ-DEF-001, REQ-DEF-002, REQ-SPRITE-005, REQ-ANIM-001).
 *
 * <p>
 * A definition is a strict JSON file of format {@value #FORMAT}, version {@value #VERSION}:
 * </p>
 *
 * <ul>
 * <li>{@code image}: the resource key of the image (required);</li>
 * <li>{@code cellWidth}, {@code cellHeight}: the cell size in pixels (required, positive);</li>
 * <li>{@code columns}, {@code rows}: the numbers of cells (optional, positive), derived from the image when absent
 * ({@link SheetGrid#DERIVED});</li>
 * <li>{@code margin}, {@code spacing}: in pixels (optional, zero or positive, {@code 0} by default);</li>
 * <li>{@code pivotX}, {@code pivotY}: the pivot of the cells in pixels from their top-left corner (optional numbers,
 * the cell center by default);</li>
 * <li>{@code animations}: an object of named animations, each with {@code frames} (cell indices, at least one, inside
 * the sheet), {@code frameDuration} (seconds, positive), optional {@code frameDurations} (seconds, positive, one per
 * frame, overriding {@code frameDuration}) and {@code loop} ({@code once}, {@code loop} or {@code ping-pong})
 * (optional); kept by the sheet as {@link Animation} values ({@link SpriteSheet#getAnimation(String)});</li>
 * <li>{@code templates}: an object of named color mappings, each mapping key colors to target colors, written
 * {@code #RRGGBB} (opaque) or {@code #AARRGGBB}, a key color at most once (optional); kept by the sheet as
 * {@link ColorMapping} values ({@link SpriteSheet#getTemplate(String)});</li>
 * <li>{@code comment}: documentation, at any level (optional); so no animation, template or key color can be named
 * {@code comment}.</li>
 * </ul>
 *
 * <p>
 * Any other field is an error. Every error of the file is a {@link DefinitionException} giving the key of the file,
 * the line, the column and the JSON path of the faulty value; the whole file is checked, the frame indices and the
 * grid against the image too, before the sheet enters the group, so a failed load adds nothing and caches nothing.
 * The sheet keeps the animations as {@link Animation} values ({@link SpriteSheet#getAnimation(String)}) and the
 * templates as {@link ColorMapping} values ({@link SpriteSheet#getTemplate(String)}).
 * </p>
 *
 * <p>
 * The sheet is added to the group under the key of its definition file, the id a tile map or a game uses to find it.
 * Threads: {@link #load(SheetGroup, ResourceKey)} runs on the runtime thread, like the group; the loader keeps no
 * state between loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetLoader
{
    /** Format of a sprite sheet definition. */
    public static final String FORMAT = "lionengine.sheet";
    /** Name of the key argument, for the messages. */
    private static final String NAME_KEY = "Key";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a sprite sheet definition file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game. The frame indices and the grid are also checked against the image, which the
     * schema cannot state.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return SheetDefinition.SCHEMA;
    }

    /** The resources of the definitions. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the definitions are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public SheetLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the definitions are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public SheetLoader(Resources resources, JsonReader reader)
    {
        super();

        ImageCache.checkNotNull(resources, "Resources");
        ImageCache.checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Reads the definition file of a sheet without its image: its grid, its pivot, its animations and its templates,
     * for code that draws nothing and has no texture store (ADR-0461).
     *
     * @param key The resource key of the definition file (never {@code null}).
     * @return The definition, not checked against the image ({@link SheetDefinition#check(int, int)}).
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the definition is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}); the image is not looked for.
     * @throws DefinitionException If the definition is not valid: JSON, format, version, or a missing, invalid or
     *             unknown field.
     */
    public SheetDefinition read(ResourceKey key)
    {
        ImageCache.checkNotNull(key, NAME_KEY);
        return new SheetDefinition(resources.readJson(key, reader).asObject());
    }

    /**
     * Loads a sheet from its definition file and adds it to a group, under the key of the file.
     *
     * @param group The group receiving the sheet (never {@code null}).
     * @param key The resource key of the definition file, also the id of the sheet (never {@code null}).
     * @return The sheet, also returned by {@code group.get(key)}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the key is already an id of the group, if the group handle is released, if the
     *             image would exceed the limit of the cache, or if called on another thread than the owner of the
     *             cache.
     * @throws ResourceException If the definition or its image is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the definition is not valid: JSON, format, version, a missing, invalid or unknown
     *             field, a frame outside the sheet, or a grid outside the image.
     * @throws ImageDecodingException If the image cannot be decoded.
     */
    public SpriteSheet load(SheetGroup group, ResourceKey key)
    {
        ImageCache.checkNotNull(group, "Group");
        ImageCache.checkNotNull(key, NAME_KEY);
        group.checkUsable();
        final SheetDefinition definition = read(key);
        return group.add(key,
                         definition.getImage(),
                         definition.getGrid(),
                         definition.getPivotX(),
                         definition.getPivotY(),
                         definition);
    }

    /**
     * Reads the animations of the definition file of a sheet again, for the live reload of the editor (REQ-EDIT-004),
     * checked against the sheet: the file must still describe the same cells (cell size, columns, rows, margin,
     * spacing and pivot) and every frame must be one of them. Read only: the sheet is not changed; give the result to
     * {@link SpriteSheet#setAnimations(java.util.Map)}. The image named by the file is not read: a sheet cannot take
     * another image.
     *
     * @param sheet The sheet loaded from the file, a grid sheet (never {@code null}).
     * @param key The resource key of the definition file (never {@code null}).
     * @return The animations by name, in the order of the file, unmodifiable; empty if none.
     * @throws IllegalArgumentException If an argument is {@code null}, the sheet is not a grid sheet, or the file
     *             describes other cells than the sheet.
     * @throws ResourceException If the definition is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the definition is not valid, or a frame is outside the cells of the sheet.
     */
    public Map<String, Animation> loadAnimations(SpriteSheet sheet, ResourceKey key)
    {
        ImageCache.checkNotNull(sheet, "Sheet");
        ImageCache.checkNotNull(key, NAME_KEY);
        if (!sheet.isGrid())
        {
            throw new IllegalArgumentException("Sheet is not a grid sheet: " + sheet.getId());
        }
        final SheetDefinition definition = read(key);
        final Image image = sheet.getImage();
        definition.check(image.getWidth(), image.getHeight());
        if (!isSameCells(sheet, definition, image))
        {
            throw new IllegalArgumentException("Cells differ from the sheet " + sheet.getId() + ", load a new sheet");
        }
        return definition.getAnimations();
    }

    /**
     * Tells whether a definition describes the cells of a sheet.
     *
     * @param sheet The sheet.
     * @param definition The definition, checked against the image.
     * @param image The image of the sheet.
     * @return {@code true} if the cells and the pivot are the same.
     */
    private static boolean isSameCells(SpriteSheet sheet, SheetDefinition definition, Image image)
    {
        final SheetGrid grid = definition.getGrid();
        final int columns = SheetCells.countColumns(grid, image.getWidth());
        final int rows = SheetCells.countRows(grid, image.getHeight());
        final boolean size = grid.cellWidth() == sheet.getCellWidth() && grid.cellHeight() == sheet.getCellHeight();
        final boolean count = columns == sheet.getColumns() && rows == sheet.getRows();
        final boolean gap = grid.margin() == sheet.getMargin() && grid.spacing() == sheet.getSpacing();
        final boolean pivot = Double.compare(definition.getPivotX(), sheet.getPivotX()) == 0
                              && Double.compare(definition.getPivotY(), sheet.getPivotY()) == 0;
        return size && count && gap && pivot;
    }
}
