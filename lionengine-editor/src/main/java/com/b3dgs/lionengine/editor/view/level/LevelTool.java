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

import com.b3dgs.lionengine.level.LevelShape;

/**
 * The tools of the level tab (level-format.md, "Level tab", ADR-0389, ADR-0391): what a press, a drag
 * and a release of the left button do in the view. Each gesture is one group of the level document, applied through
 * the workspace: the tile tools on a tile layer ({@link TilePainter}), the object and shape tools on an object layer
 * ({@link ObjectTools}); the marks tool on a tile layer ({@link CellTools}), the tools of the entries, the
 * checkpoints and the exits on an object layer ({@link PlaceTools}, REQ-EDIT-015, ADR-0436), the heights tool on the
 * ground of the level ({@link HeightTools}, REQ-MAP-030, ADR-0617).
 *
 * @since 11.0.0
 */
public enum LevelTool
{
    /** Paints the selected tile with its orientation in each cell the drag crosses. */
    PAINT("Paint", Group.TILES),
    /** Empties each cell the drag crosses. */
    ERASE("Erase", Group.TILES),
    /** Paints the selected tile in every cell of the rectangle from the press to the release. */
    FILL("Fill", Group.TILES),
    /** Selects the tile and the orientation of the cell pressed. */
    PICK("Pick", Group.TILES),
    /**
     * Selects the object or the shape under the pointer, a drag moving it or the point of the shape pressed; on a tile
     * layer, a drag selects a rectangle of cells to cut into a block (ADR-0437).
     */
    SELECT("Select", Group.SELECTION),
    /**
     * Paints a class of the selected tile layer, the tiles chosen from the pairs learnt from the levels of the project;
     * free, a rectangle (ADR-0437).
     */
    BRUSH("Brush", Group.BRUSH),
    /** Puts the selected block with its bottom-left cell on the cell pressed (ADR-0437). */
    BLOCK("Block", Group.BLOCKS),
    /** Places the selected definition at the pointer. */
    PLACE("Place", Group.OBJECTS),
    /** Adds a point at the pointer. */
    POINT("Point", LevelShape.Kind.POINT),
    /** Adds the rectangle of a drag, from one corner to the other. */
    RECTANGLE("Rectangle", LevelShape.Kind.RECTANGLE),
    /** Adds a polygon of the points clicked, ended by a double click. */
    POLYGON("Polygon", LevelShape.Kind.POLYGON),
    /** Adds a polyline of the points clicked, ended by a double click. */
    POLYLINE("Polyline", LevelShape.Kind.POLYLINE),
    /** Adds the selected mark to each cell the drag crosses, or removes it with the modifier of the system. */
    MARKS("Marks", Group.MARKS),
    /**
     * Raises the ground of each cell the drag crosses by one step, or lowers it with the modifier of the system, on a
     * grid that is not square (ADR-0617).
     */
    HEIGHTS("Heights", Group.HEIGHTS),
    /** Adds an entry at the point clicked. */
    ENTRY("Entry", Group.PLACES),
    /** Adds a checkpoint: a drag for its area, then a click for its restart point. */
    CHECKPOINT("Checkpoint", Group.PLACES),
    /** Adds an exit of the area of a drag. */
    EXIT("Exit", Group.PLACES);

    /** The label shown. */
    private final String label;
    /** The gesture the tool belongs to. */
    private final Group group;
    /** The kind of the shape the tool adds, {@code null} for another tool. */
    private final LevelShape.Kind shape;

    /**
     * Creates a tool that adds no shape.
     *
     * @param label The label shown.
     * @param group The gesture the tool belongs to.
     */
    LevelTool(String label, Group group)
    {
        this.label = label;
        this.group = group;
        shape = null;
    }

    /**
     * Creates a tool that adds a shape.
     *
     * @param label The label shown.
     * @param shape The kind of the shape the tool adds.
     */
    LevelTool(String label, LevelShape.Kind shape)
    {
        this.label = label;
        this.shape = shape;
        group = Group.OBJECTS;
    }

    /**
     * Returns the gesture the tool belongs to.
     *
     * @return The group of the tool.
     */
    public Group getGroup()
    {
        return group;
    }

    /**
     * Returns the kind of the shape the tool adds.
     *
     * @return The kind, {@code null} for a tool that adds no shape.
     */
    public LevelShape.Kind getShape()
    {
        return shape;
    }

    @Override
    public String toString()
    {
        return label;
    }

    /**
     * The tools that share a gesture ({@link LevelGesture}).
     */
    public enum Group
    {
        /** The tile tools, by the {@link TilePainter}. */
        TILES,
        /** The select tool, of a place, else of an object or a shape, else of a rectangle of cells. */
        SELECTION,
        /** The brush, by the {@link BrushTools}. */
        BRUSH,
        /** The block tool, by the {@link BlockTools}. */
        BLOCKS,
        /** The marks tool, by the {@link CellTools}. */
        MARKS,
        /** The heights tool, by the {@link HeightTools}. */
        HEIGHTS,
        /** The object and shape tools, by the {@link ObjectTools}. */
        OBJECTS,
        /** The entry, checkpoint and exit tools, by the {@link PlaceTools}. */
        PLACES
    }
}
