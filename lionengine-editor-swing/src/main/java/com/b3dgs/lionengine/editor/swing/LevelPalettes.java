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
package com.b3dgs.lionengine.editor.swing;

import java.util.List;

import com.b3dgs.lionengine.editor.view.level.LevelChoices;

/**
 * The palettes of the level tab, which the tools of the level read as their choices ({@link LevelChoices}): the tiles,
 * the definitions of the objects, the classes of the brush, the marks and the blocks. Thread: the Swing event thread.
 */
final class LevelPalettes
{
    /** The palette of the tiles. */
    private final TilePalette tiles = new TilePalette();
    /** The palette of the definitions. */
    private final DefinitionPalette definitions = new DefinitionPalette();
    /** The palette of the brush. */
    private final BrushPalette brush = new BrushPalette();
    /** The palette of the marks. */
    private final MarkPalette marks;
    /** The palette of the blocks. */
    private final BlockPalette blocks = new BlockPalette();

    /**
     * Creates the palettes.
     *
     * @param names The names of the marks of the project (never {@code null}).
     */
    LevelPalettes(List<String> names)
    {
        super();

        marks = new MarkPalette(names);
    }

    /**
     * Returns the choices of the tools.
     *
     * @return The choices, which read these palettes.
     */
    LevelChoices toChoices()
    {
        return new LevelChoices(tiles, brush, blocks, marks::getMark, definitions::getDefinition);
    }

    /**
     * Returns the palette of the tiles.
     *
     * @return The palette.
     */
    TilePalette getTiles()
    {
        return tiles;
    }

    /**
     * Returns the palette of the definitions.
     *
     * @return The palette.
     */
    DefinitionPalette getDefinitions()
    {
        return definitions;
    }

    /**
     * Returns the palette of the brush.
     *
     * @return The palette.
     */
    BrushPalette getBrush()
    {
        return brush;
    }

    /**
     * Returns the palette of the marks.
     *
     * @return The palette.
     */
    MarkPalette getMarks()
    {
        return marks;
    }

    /**
     * Returns the palette of the blocks.
     *
     * @return The palette.
     */
    BlockPalette getBlocks()
    {
        return blocks;
    }
}
