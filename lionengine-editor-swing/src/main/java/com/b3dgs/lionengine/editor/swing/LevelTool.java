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

import com.b3dgs.lionengine.level.LevelShape;

/**
 * The tools of the level tab (level-format.md "The level tab", decision 22, ADR-0389, ADR-0391): what a press, a drag
 * and a release of the left button do in the view. Each gesture is one group of the level document, applied through
 * the workspace: the tile tools on a tile layer ({@link TilePainter}), the object and shape tools on an object layer
 * ({@link ObjectTools}); the marks tool on a tile layer ({@link CellTools}), the tools of the entries, the
 * checkpoints and the exits on an object layer ({@link PlaceTools}, REQ-EDIT-015, ADR-0436).
 */
enum LevelTool
{
    /** Paints the selected tile with its orientation in each cell the drag crosses. */
    PAINT("Paint"),
    /** Empties each cell the drag crosses. */
    ERASE("Erase"),
    /** Paints the selected tile in every cell of the rectangle from the press to the release. */
    FILL("Fill"),
    /** Selects the tile and the orientation of the cell pressed. */
    PICK("Pick"),
    /**
     * Selects the object or the shape under the pointer, a drag moving it or the point of the shape pressed; on a tile
     * layer, a drag selects a rectangle of cells to cut into a block (ADR-0437).
     */
    SELECT("Select"),
    /**
     * Paints a class of the selected tile layer, the tiles chosen from the pairs learnt from the levels of the project;
     * free, a rectangle (ADR-0437).
     */
    BRUSH("Brush"),
    /** Puts the selected block with its bottom-left cell on the cell pressed (ADR-0437). */
    BLOCK("Block"),
    /** Places the selected definition at the pointer. */
    PLACE("Place"),
    /** Adds a point at the pointer. */
    POINT("Point", LevelShape.Kind.POINT),
    /** Adds the rectangle of a drag, from one corner to the other. */
    RECTANGLE("Rectangle", LevelShape.Kind.RECTANGLE),
    /** Adds a polygon of the points clicked, ended by a double click. */
    POLYGON("Polygon", LevelShape.Kind.POLYGON),
    /** Adds a polyline of the points clicked, ended by a double click. */
    POLYLINE("Polyline", LevelShape.Kind.POLYLINE),
    /** Adds the selected mark to each cell the drag crosses, or removes it with the modifier of the system. */
    MARKS("Marks"),
    /** Adds an entry at the point clicked. */
    ENTRY("Entry"),
    /** Adds a checkpoint: a drag for its area, then a click for its restart point. */
    CHECKPOINT("Checkpoint"),
    /** Adds an exit of the area of a drag. */
    EXIT("Exit");

    /** The label shown. */
    private final String label;
    /** The kind of the shape the tool adds, {@code null} for another tool. */
    private final LevelShape.Kind shape;

    /**
     * Creates a tool that adds no shape.
     *
     * @param label The label shown.
     */
    LevelTool(String label)
    {
        this(label, null);
    }

    /**
     * Creates a tool.
     *
     * @param label The label shown.
     * @param shape The kind of the shape the tool adds, {@code null} for another tool.
     */
    LevelTool(String label, LevelShape.Kind shape)
    {
        this.label = label;
        this.shape = shape;
    }

    /**
     * Tells whether the tool works on the cells of a tile layer.
     *
     * @return {@code true} for {@link #PAINT}, {@link #ERASE}, {@link #FILL} and {@link #PICK}.
     */
    boolean isTiles()
    {
        return ordinal() <= PICK.ordinal();
    }

    /**
     * Tells whether the tool works on the cells of a tile layer without being a tile tool.
     *
     * @return {@code true} for {@link #BRUSH}, {@link #BLOCK} and {@link #MARKS}.
     */
    boolean isCells()
    {
        return this == BRUSH || this == BLOCK || this == MARKS;
    }

    /**
     * Tells whether the tool adds an entry, a checkpoint or an exit.
     *
     * @return {@code true} for {@link #ENTRY}, {@link #CHECKPOINT} and {@link #EXIT}.
     */
    boolean isPlaces()
    {
        return ordinal() >= ENTRY.ordinal() && ordinal() <= EXIT.ordinal();
    }

    /**
     * Returns the kind of the shape the tool adds.
     *
     * @return The kind, {@code null} for a tool that adds no shape.
     */
    LevelShape.Kind getShape()
    {
        return shape;
    }

    @Override
    public String toString()
    {
        return label;
    }
}
