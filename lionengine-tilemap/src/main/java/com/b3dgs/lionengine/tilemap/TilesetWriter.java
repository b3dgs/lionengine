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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Writes a tileset file of the engine ({@value TilesetLoader#FORMAT}, version {@value TilesetLoader#VERSION}) from its
 * definition, the bytes {@link TilesetLoader} reads back to an equal definition (REQ-MAP-020, REQ-EDIT-008, ADR-0190,
 * ADR-0388, ADR-0424).
 *
 * <p>
 * The file is written in the one layout of the {@link JsonWriter} of {@code core}, one member or element per line, its
 * members in the order of the schema ({@link TilesetLoader#getSchema()}): the header, the image and the grid,
 * {@code margin} and {@code spacing} only when not {@code 0}, {@code autoTileRules} only when the definition names a
 * rules file, and {@code tiles} only for the tiles that are not empty, without sides and marks, and still, in
 * increasing order of tile, each with its {@code collision} unless empty, the heights of a slope as they are, its
 * {@code sides} when it has some (left, right, top, bottom, in that order), its {@code marks} when it has some (in
 * increasing order), and its {@code animation}: {@code frames},
 * {@code frameDuration} (the duration of the first frame), {@code frameDurations} only when the frames do not all last
 * as long, and {@code loop}. So a file written from a definition read from a file holds only what differs from the
 * defaults, and the same definition always gives the same bytes, a small change of a tile a small change of the file.
 * </p>
 *
 * <p>
 * The rules of a definition without a key ({@link TilesetDefinition#of(Tileset)} of a map whose rules were set in code
 * or come from a Tiled wang set) are not written: a tileset file names a rules file, it holds no rules.
 * </p>
 *
 * <p>
 * Not thread-safe: one thread at a time; the writer reuses its buffer from one file to the next.
 * </p>
 *
 * @since 11.0.0
 */
public final class TilesetWriter
{
    /** The JSON writer, reset for each file. */
    private final JsonWriter writer = new JsonWriter();

    /**
     * Creates a writer.
     */
    public TilesetWriter()
    {
        super();
    }

    /**
     * Writes a tileset file.
     *
     * @param definition The definition (never {@code null}).
     * @return The bytes of the file, UTF-8, owned by the caller.
     * @throws IllegalArgumentException If the definition is {@code null}.
     * @since 11.0.0
     */
    public byte[] write(TilesetDefinition definition)
    {
        Checks.notNull(definition, "Definition");
        writer.reset();
        writer.beginObject();
        writer.name(Configuration.FORMAT).value(TilesetLoader.FORMAT);
        writer.name(Configuration.VERSION).value(TilesetLoader.VERSION);
        writer.name(TilesetSchema.IMAGE.getName()).value(definition.getImage().path());
        final SheetGrid grid = definition.getGrid();
        writer.name(TilesetSchema.CELL_WIDTH.getName()).value(grid.cellWidth());
        writer.name(TilesetSchema.CELL_HEIGHT.getName()).value(grid.cellHeight());
        writer.name(TilesetSchema.COLUMNS.getName()).value(grid.columns());
        writer.name(TilesetSchema.ROWS.getName()).value(grid.rows());
        writeNotZero(TilesetSchema.MARGIN.getName(), grid.margin());
        writeNotZero(TilesetSchema.SPACING.getName(), grid.spacing());
        writeNotZero(TilesetSchema.IMAGE_OFFSET_X.getName(), definition.getImageOffsetX());
        writeNotZero(TilesetSchema.IMAGE_OFFSET_Y.getName(), definition.getImageOffsetY());
        if (definition.getAutoTileRulesKey() != null)
        {
            writer.name(TilesetSchema.RULES.getName()).value(definition.getAutoTileRulesKey().path());
        }
        writeTiles(definition);
        writer.endObject();
        return writer.toBytes();
    }

    /**
     * Writes an integer member unless it is {@code 0}, its default.
     *
     * @param name The member.
     * @param value The value.
     */
    private void writeNotZero(String name, int value)
    {
        if (value != 0)
        {
            writer.name(name).value(value);
        }
    }

    /**
     * Writes the entries of the tiles that are not empty, without sides and marks, and still, if any.
     *
     * @param definition The definition.
     */
    private void writeTiles(TilesetDefinition definition)
    {
        final int count = definition.getTileCount();
        boolean open = false;
        for (int tile = 0; tile < count; tile++)
        {
            final TileCollision collision = definition.getCollision(tile);
            final Animation animation = definition.getAnimation(tile);
            final boolean other = definition.getSides(tile) != TileSides.NONE || definition.getMarks(tile) != 0;
            if (collision != TileCollision.EMPTY || animation != null || other)
            {
                if (!open)
                {
                    writer.name(TilesetSchema.TILES.getName()).beginArray();
                    open = true;
                }
                writeTile(definition, tile, collision, animation);
            }
        }
        if (open)
        {
            writer.endArray();
        }
    }

    /**
     * Writes the entry of a tile.
     *
     * @param definition The definition.
     * @param tile The tile.
     * @param collision The collision of the tile.
     * @param animation The animation of the tile, {@code null} for none.
     */
    private void writeTile(TilesetDefinition definition, int tile, TileCollision collision, Animation animation)
    {
        writer.beginObject();
        writer.name(TilesetSchema.TILE_INDEX.getName()).value(tile);
        if (collision != TileCollision.EMPTY)
        {
            writer.name(TilesetSchema.COLLISION.getName()).value(toName(collision));
        }
        if (collision == TileCollision.SLOPE)
        {
            writer.name(TilesetSchema.SLOPE_LEFT.getName()).value(definition.getSlopeLeft(tile));
            writer.name(TilesetSchema.SLOPE_RIGHT.getName()).value(definition.getSlopeRight(tile));
        }
        writeSides(definition.getSides(tile));
        writeMarks(definition.getMarks(tile));
        if (animation != null)
        {
            writer.name(TilesetSchema.ANIMATION_OF.getName());
            writeAnimation(animation);
        }
        writer.endObject();
    }

    /**
     * Writes the sides of a tile, if any, in the order left, right, top, bottom.
     *
     * @param sides The mask of {@link TileSides}.
     */
    private void writeSides(int sides)
    {
        if (sides != TileSides.NONE)
        {
            writer.name(TilesetSchema.SIDES.getName()).beginArray();
            writeSide(sides, TileSides.LEFT, TilesetDefinition.LEFT);
            writeSide(sides, TileSides.RIGHT, TilesetDefinition.RIGHT);
            writeSide(sides, TileSides.TOP, TilesetDefinition.TOP);
            writeSide(sides, TileSides.BOTTOM, TilesetDefinition.BOTTOM);
            writer.endArray();
        }
    }

    /**
     * Writes a side if the mask holds it.
     *
     * @param sides The mask of {@link TileSides}.
     * @param side The side.
     * @param name The name of the side.
     */
    private void writeSide(int sides, int side, String name)
    {
        if ((sides & side) != 0)
        {
            writer.value(name);
        }
    }

    /**
     * Writes the marks of a tile, if any, in increasing order.
     *
     * @param marks The mask of the marks.
     */
    private void writeMarks(int marks)
    {
        if (marks != 0)
        {
            writer.name(TilesetSchema.MARKS.getName()).beginArray();
            for (int mark = 0; mark < Integer.SIZE; mark++)
            {
                if ((marks & 1 << mark) != 0)
                {
                    writer.value(mark);
                }
            }
            writer.endArray();
        }
    }

    /**
     * Writes an animation as an object.
     *
     * @param animation The animation.
     */
    private void writeAnimation(Animation animation)
    {
        writer.beginObject();
        writer.name(TilesetSchema.FRAMES.getName()).beginArray();
        final int frames = animation.getFrameCount();
        boolean same = true;
        for (int i = 0; i < frames; i++)
        {
            writer.value(animation.getFrame(i));
            same = same && Double.compare(animation.getFrameDuration(i), animation.getFrameDuration(0)) == 0;
        }
        writer.endArray();
        writer.name(TilesetSchema.FRAME_DURATION.getName()).value(animation.getFrameDuration(0));
        if (!same)
        {
            writer.name(TilesetSchema.FRAME_DURATIONS.getName()).beginArray();
            for (int i = 0; i < frames; i++)
            {
                writer.value(animation.getFrameDuration(i));
            }
            writer.endArray();
        }
        writer.name(TilesetSchema.LOOP.getName()).value(animation.getLoop().getName());
        writer.endObject();
    }

    /**
     * Gives the name of a collision in a file.
     *
     * @param collision The collision, not {@link TileCollision#EMPTY}.
     * @return The name.
     */
    private static String toName(TileCollision collision)
    {
        return switch (collision)
        {
            case SOLID -> TilesetDefinition.SOLID;
            case ONE_WAY -> TilesetDefinition.ONE_WAY;
            case SLOPE -> TilesetDefinition.SLOPE;
            default -> TilesetDefinition.EMPTY;
        };
    }
}
