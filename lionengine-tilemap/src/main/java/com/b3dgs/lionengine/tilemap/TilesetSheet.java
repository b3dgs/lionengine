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
package com.b3dgs.lionengine.tilemap;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A tileset read by a loader and its sheet in the group of the caller: the one place where the loaders check a sheet
 * the group already holds, add the sheet of a new tileset and turn a refusal into an error located in the file
 * (ADR-0088, ADR-0264, ADR-0388, ADR-0462).
 *
 * <p>
 * A loader checks every tileset with {@link #check(SheetGroup, Resources)}, then adds them together with
 * {@link #addAll(List, SheetGroup)}, so that a file that is refused, or an image that fails, adds nothing to the group
 * (REQ-MAP-011, REQ-MAP-015). A group may hold a sheet under the id already, which is then shared: it must be a grid,
 * never a frame sheet, whose cells have the size of the tiles and are enough for them.
 * </p>
 *
 * @param id The id of the sheet in the group.
 * @param definition The tileset: its image, its grid and the properties of its tiles.
 * @param exact {@code true} if a sheet of the group must have as many cells as the tileset has tiles, {@code false}
 *            if it may have more.
 * @param source The object of the tileset in its file, for the location of the errors; {@code null} for a tileset that
 *            comes from no file, whose errors name the id only.
 * @param countField The field an error about the sheet of the group is located at.
 * @param imageField The field an error about the image is located at.
 */
record TilesetSheet(ResourceKey id,
                    TilesetDefinition definition,
                    boolean exact,
                    Configuration source,
                    String countField,
                    String imageField)
{
    /**
     * Puts sheets in a group together, all or none: each one the group does not hold is made in another group over the
     * same image cache first, where an image that fails leaves the group of the caller unchanged; the images are cached
     * then, so nothing fails while the sheets enter the group of the caller.
     *
     * @param sheets The sheets, checked with {@link #check(SheetGroup, Resources)}.
     * @param group The group, holding every sheet after the call, unchanged if the call throws.
     * @throws DefinitionException If a grid does not fit in its image.
     * @throws IllegalStateException If an image would exceed the limit of the cache.
     * @throws ResourceException If an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     */
    static void addAll(List<TilesetSheet> sheets, SheetGroup group)
    {
        final SheetGroup trial = group.createEmpty();
        try
        {
            addMissing(sheets, group, trial);
            for (final TilesetSheet sheet : sheets)
            {
                sheet.addTo(group);
            }
        }
        finally
        {
            trial.release();
        }
    }

    /**
     * Makes in a trial group each sheet the group of the caller does not hold, which reads and caches its image: an
     * image that fails is thrown here, before any sheet enters the group of the caller.
     *
     * @param sheets The sheets.
     * @param group The group of the caller, only read.
     * @param trial The other group over the same image cache.
     */
    private static void addMissing(List<TilesetSheet> sheets, SheetGroup group, SheetGroup trial)
    {
        for (final TilesetSheet sheet : sheets)
        {
            if (!group.has(sheet.id()))
            {
                sheet.addTo(trial);
            }
        }
    }

    /**
     * Checks the tileset against a group before any sheet enters it: the sheet the group holds under the id fits, or
     * the image of the sheet to add exists.
     *
     * @param group The group.
     * @param resources The resources of the image.
     * @throws DefinitionException If the sheet of the group does not fit.
     * @throws ResourceException If the group has no sheet under the id and the image is missing.
     */
    void check(SheetGroup group, Resources resources)
    {
        if (group.has(id))
        {
            checkSheet(group.get(id));
        }
        else if (!resources.exists(definition.getImage()))
        {
            throw new ResourceException(definition.getImage(), ResourceException.Reason.MISSING, null);
        }
    }

    /**
     * Checks that a sheet the group holds under the id fits the tileset.
     *
     * @param sheet The sheet.
     * @throws DefinitionException If it is a frame sheet, or its cells are of another size or not enough.
     */
    void checkSheet(SpriteSheet sheet)
    {
        final SheetGrid grid = definition.getGrid();
        final boolean cells = sheet.isGrid()
                              && sheet.getCellWidth() == grid.cellWidth()
                              && sheet.getCellHeight() == grid.cellHeight();
        final int spare = sheet.getCellCount() - definition.getTileCount();
        if (!cells || spare < 0 || exact && spare > 0)
        {
            throw error(countField, "Tileset differs from the sheet of the group: " + id);
        }
    }

    /**
     * Puts the sheet in a group, unless the group already holds a sheet under the id.
     *
     * @param group The group.
     * @throws DefinitionException If the grid does not fit in the image.
     * @throws IllegalStateException If the image would exceed the limit of the cache.
     * @throws ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    void addTo(SheetGroup group)
    {
        if (!group.has(id))
        {
            try
            {
                group.add(id, definition.getImage(), definition.getGrid());
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = error(imageField, exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
    }

    /**
     * Creates an error, located in the file of the tileset if it has one.
     *
     * @param field The field at fault.
     * @param message The message.
     * @return The error, to throw.
     */
    private DefinitionException error(String field, String message)
    {
        if (source == null)
        {
            return new DefinitionException(message,
                                           id.path(),
                                           DefinitionException.UNKNOWN,
                                           DefinitionException.UNKNOWN,
                                           null);
        }
        return source.createError(field, message);
    }
}
