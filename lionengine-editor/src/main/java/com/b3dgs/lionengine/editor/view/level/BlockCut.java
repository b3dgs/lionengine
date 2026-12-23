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
package com.b3dgs.lionengine.editor.view.level;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.TileBlocks;
import com.b3dgs.lionengine.level.TileBlocksWriter;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;

/**
 * A rectangle of a tile layer cut into a blocks file (REQ-EDIT-015, ADR-0437): the block of its cells and their own
 * marks, named with its sides by one text ({@code name; left; right; top; bottom}, a side left empty without name),
 * added at the end of the blocks of an existing file as one group of its document, or written as a new file.
 * Thread: the thread of the view.
 */
final class BlockCut
{
    /** The separator of the names of the text of a block. */
    static final String SEPARATOR = ";";
    /** The member of the blocks of a blocks file. */
    static final String BLOCKS = "blocks";
    /** The label of the group of a block cut. */
    static final String CUT_BLOCK = "Cut block";
    /** The refusal of a text without name. */
    static final String ERROR_TEXT = "Block name expected: name; left; right; top; bottom";
    /** The sides of a block in the order of the text. */
    private static final int[] SIDES =
    {
        TileSides.LEFT, TileSides.RIGHT, TileSides.TOP, TileSides.BOTTOM
    };

    /**
     * Returns the text offered for a block.
     *
     * @param count The number of blocks of the file.
     * @return The text: a name, its sides without name.
     */
    static String offered(int count)
    {
        return "block " + (count + 1) + SEPARATOR + SEPARATOR + SEPARATOR + SEPARATOR;
    }

    /**
     * Returns the block of a rectangle of a tile layer.
     *
     * @param tiles The tile layer.
     * @param area The rectangle of cells, inside the layer.
     * @param text The name of the block and of its sides: {@code name; left; right; top; bottom}.
     * @return The block, its own marks kept when the layer has marks.
     * @throws IllegalArgumentException If the text has no name, or a name is too long.
     */
    static TileBlock block(TileLayer tiles, TileArea area, String text)
    {
        final String[] names = text.split(SEPARATOR, -1);
        final String name = names[0].strip();
        if (name.isEmpty())
        {
            throw new IllegalArgumentException(ERROR_TEXT);
        }
        final int[] values = new int[area.width() * area.height()];
        final int[] marks = tiles.hasMarks() ? new int[values.length] : null;
        for (int by = 0; by < area.height(); by++)
        {
            for (int bx = 0; bx < area.width(); bx++)
            {
                final int tx = area.tx() + bx;
                final int ty = area.ty() + by;
                values[by * area.width() + bx] = TileClasses.valueOf(tiles.getTile(tx, ty),
                                                                     tiles.getOrientation(tx, ty));
                if (marks != null)
                {
                    marks[by * area.width() + bx] = tiles.getMarks(tx, ty);
                }
            }
        }
        TileBlock block = new TileBlock(name, area.width(), area.height(), values, marks);
        for (int i = 0; i < SIDES.length && i + 1 < names.length; i++)
        {
            final String side = names[i + 1].strip();
            if (!side.isEmpty())
            {
                block = block.withSide(SIDES[i], side);
            }
        }
        return block;
    }

    /**
     * Adds a block at the end of an existing blocks file, one group of its document opened in the workspace.
     *
     * @param workspace The workspace.
     * @param blocksFile The blocks file, a data file of the project.
     * @param tileset The tileset of the block.
     * @param block The block.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the block (a name given twice, another
     *             tileset).
     * @throws com.b3dgs.lionengine.resources.ResourceException If the check of the document cannot read its tileset.
     */
    static void add(Workspace workspace, File blocksFile, ResourceKey tileset, TileBlock block) throws IOException
    {
        final EditDocument document = workspace.open(blocksFile);
        final JsonObject root = document.getRoot();
        final JsonArray written = written(tileset, block).get(BLOCKS).asArray();
        final List<Operation> operations = new ArrayList<>();
        final String pointer = "/" + BLOCKS;
        if (root.has(BLOCKS))
        {
            operations.add(Operation.add(pointer + "/-", written.get(0)));
        }
        else
        {
            operations.add(Operation.add(pointer, written));
        }
        workspace.apply(blocksFile, new OperationGroup(operations, CUT_BLOCK));
    }

    /**
     * Adds a block to a blocks file the workspace does not list yet, written again on the disk: a file created by
     * {@link #create(File, ResourceKey, TileBlock)} before the project is opened again.
     *
     * @param blocksFile The file.
     * @param blocks Its blocks as read.
     * @param block The block added.
     * @throws IOException If the file cannot be written.
     * @throws IllegalArgumentException If the name of the block is given twice.
     */
    static void append(File blocksFile, TileBlocks blocks, TileBlock block) throws IOException
    {
        blocks.add(block);
        Files.write(blocksFile.toPath(), new TileBlocksWriter().write(blocks));
    }

    /**
     * Writes a new blocks file holding one block.
     *
     * @param blocksFile The new file.
     * @param tileset The tileset of the block.
     * @param block The block.
     * @throws IOException If the file exists or cannot be written.
     */
    static void create(File blocksFile, ResourceKey tileset, TileBlock block) throws IOException
    {
        final TileBlocks blocks = new TileBlocks(tileset);
        blocks.add(block);
        final File parent = blocksFile.getAbsoluteFile().getParentFile();
        Files.createDirectories(parent.toPath());
        // Never overwrites: a file that exists is refused by the system
        Files.write(blocksFile.toPath(), new TileBlocksWriter().write(blocks), StandardOpenOption.CREATE_NEW);
    }

    /**
     * Returns the group putting a block.
     *
     * @param edits The groups of the document.
     * @param tileLayer The layer.
     * @param block The block.
     * @param tx The column of its bottom-left cell.
     * @param ty The row of its bottom-left cell.
     * @return The group of its cells and its marks.
     */
    static OperationGroup put(LevelEdits edits, int tileLayer, TileBlock block, int tx, int ty)
    {
        final List<LevelEdits.Cell> cells = new ArrayList<>();
        final List<LevelEdits.Mark> marks = new ArrayList<>();
        for (int by = 0; by < block.getHeight(); by++)
        {
            for (int bx = 0; bx < block.getWidth(); bx++)
            {
                final int value = block.getValue(bx, by);
                cells.add(new LevelEdits.Cell(tx + bx,
                                              ty + by,
                                              TileClasses.tileOf(value),
                                              TileClasses.orientationOf(value)));
                if (block.hasMarks())
                {
                    marks.add(new LevelEdits.Mark(tx + bx, ty + by, block.getMarks(bx, by)));
                }
            }
        }
        return edits.setCells(tileLayer, cells, marks);
    }

    /**
     * Returns the blocks file of one block, as the writer of the engine writes it.
     *
     * @param tileset The tileset.
     * @param block The block.
     * @return The root of the file.
     */
    private static JsonObject written(ResourceKey tileset, TileBlock block)
    {
        final TileBlocks blocks = new TileBlocks(tileset);
        blocks.add(block);
        final byte[] bytes = new TileBlocksWriter().write(blocks);
        return new JsonReader().read(bytes, tileset.path()).asObject();
    }

    /**
     * Private constructor.
     */
    private BlockCut()
    {
        throw new UnsupportedOperationException();
    }
}
