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

import java.util.List;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Writes the atlas file {@link AtlasLoader} reads (REQ-ATLAS-005, ADR-0568).
 */
final class AtlasWriter
{
    /**
     * Writes an atlas file, without spaces: it is generated and holds many numbers.
     *
     * @param pages The keys of the pages.
     * @param entries The images.
     * @return The bytes.
     */
    static byte[] write(List<ResourceKey> pages, List<AtlasEntry> entries)
    {
        final JsonWriter writer = JsonWriter.compact().beginObject();
        writer.name("format").value(AtlasLoader.FORMAT);
        writer.name("version").value(AtlasLoader.VERSION);
        writer.name("comment").value("Written by the command pack of the editor, never by hand.");
        writer.name(AtlasSchema.PAGES.getName()).beginArray();
        for (final ResourceKey page : pages)
        {
            writer.value(page.path());
        }
        writer.endArray().name(AtlasSchema.IMAGES.getName()).beginArray();
        for (final AtlasEntry entry : entries)
        {
            write(writer, entry);
        }
        return writer.endArray().endObject().toBytes();
    }

    /**
     * Writes an image.
     *
     * @param writer The writer.
     * @param entry The image.
     */
    private static void write(JsonWriter writer, AtlasEntry entry)
    {
        writer.beginObject();
        writer.name(AtlasSchema.IMAGE.getName()).value(entry.image().path());
        writer.name(AtlasSchema.PAGE.getName()).value(entry.page());
        writer.name(AtlasSchema.X.getName()).value(entry.x());
        writer.name(AtlasSchema.Y.getName()).value(entry.y());
        writer.name(AtlasSchema.WIDTH.getName()).value(entry.width());
        writer.name(AtlasSchema.HEIGHT.getName()).value(entry.height());
        if (entry.isTrimmed())
        {
            write(writer.name(AtlasSchema.TRIMMED.getName()), entry.trim());
        }
        writer.endObject();
    }

    /**
     * Writes the trimmed cells of an image.
     *
     * @param writer The writer.
     * @param trim The trim.
     */
    private static void write(JsonWriter writer, SheetTrim trim)
    {
        final SheetGrid grid = trim.grid();
        writer.beginObject();
        writer.name(AtlasSchema.TRIM_WIDTH.getName()).value(trim.imageWidth());
        writer.name(AtlasSchema.TRIM_HEIGHT.getName()).value(trim.imageHeight());
        writer.name(AtlasSchema.CELL_WIDTH.getName()).value(grid.cellWidth());
        writer.name(AtlasSchema.CELL_HEIGHT.getName()).value(grid.cellHeight());
        writer.name(AtlasSchema.COLUMNS.getName()).value(grid.columns());
        writer.name(AtlasSchema.ROWS.getName()).value(grid.rows());
        writer.name(AtlasSchema.MARGIN.getName()).value(grid.margin());
        writer.name(AtlasSchema.SPACING.getName()).value(grid.spacing());
        writer.name(AtlasSchema.FRAMES.getName()).beginArray();
        for (final SheetFrame frame : trim.frames().frames())
        {
            writer.value(frame.x()).value(frame.y()).value(frame.width()).value(frame.height());
            writer.value(frame.offsetX()).value(frame.offsetY());
        }
        writer.endArray().endObject();
    }

    /**
     * Private constructor.
     */
    private AtlasWriter()
    {
        throw new UnsupportedOperationException();
    }
}
