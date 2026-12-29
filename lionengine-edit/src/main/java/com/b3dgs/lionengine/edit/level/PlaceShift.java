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
package com.b3dgs.lionengine.edit.level;

import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.level.GridShape;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * The positions of a level moved up or down with its cells (REQ-MAP-028, ADR-0612): a column added to or removed from
 * an isometric level moves every cell by half the height of a cell on the image, and what stands on the cells with
 * them.
 */
final class PlaceShift
{
    /** Half. */
    private static final double HALF = 0.5;
    /** Member of a vertical position. */
    private static final String Y = "y";
    /** The lists of elements of an object layer. */
    private static final List<String> LISTS = List.of(LevelJson.OBJECTS,
                                                      LevelJson.SHAPES,
                                                      PlaceEdits.ENTRIES,
                                                      PlaceEdits.CHECKPOINTS,
                                                      PlaceEdits.EXITS);
    /** The members of an element that hold a position, or a list of points. */
    private static final List<String> POSITIONS = List.of("point",
                                                          "rectangle",
                                                          "polygon",
                                                          "polyline",
                                                          "area",
                                                          "restart");
    /** The pointer of the particle emitters. */
    private static final JsonPointer PARTICLES = JsonPointer.ROOT.child("particles");

    /**
     * Returns how much the cells of a level move up when its width changes.
     *
     * @param level The level.
     * @param width The new width, in cells.
     * @return The distance, in meters, {@code 0} on a grid that is not isometric.
     */
    static double getShift(Level level, int width)
    {
        double shift = 0.0;
        if (level.grid().shape() == GridShape.ISOMETRIC)
        {
            final double cell = level.tileSize() * level.grid().cellHeight() / level.grid().cellWidth();
            shift = (width - level.width()) * cell * HALF;
        }
        return shift;
    }

    /** The builder of the group. */
    private final GroupBuilder builder;
    /** The distance, in meters. */
    private final double shift;

    /**
     * Creates the move.
     *
     * @param builder The builder receiving the operations.
     * @param shift The distance, in meters, Y up.
     */
    PlaceShift(GroupBuilder builder, double shift)
    {
        super();

        this.builder = builder;
        this.shift = shift;
    }

    /**
     * Moves the elements of every object layer and the particle emitters.
     *
     * @param level The level, read from the root of the builder.
     */
    void move(Level level)
    {
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof ObjectLayer)
            {
                for (final String list : LISTS)
                {
                    moveList(GroupBuilder.layer(i, list));
                }
            }
        }
        moveList(PARTICLES);
    }

    /**
     * Moves the elements of a list.
     *
     * @param list The pointer of the list, possibly of none.
     */
    private void moveList(JsonPointer list)
    {
        final JsonValue value = builder.find(list);
        final int count = value == null ? 0 : value.asArray().size();
        for (int i = 0; i < count; i++)
        {
            final JsonPointer element = list.child(i);
            moveNumber(element.child(Y));
            for (final String position : POSITIONS)
            {
                movePosition(element.child(position));
            }
        }
    }

    /**
     * Moves a position, or each point of a list.
     *
     * @param position The pointer of the position, possibly of none.
     */
    private void movePosition(JsonPointer position)
    {
        final JsonValue value = builder.find(position);
        if (value != null)
        {
            final JsonArray numbers = value.asArray();
            if (numbers.get(0).getKind() == JsonValue.Kind.ARRAY)
            {
                for (int i = 0; i < numbers.size(); i++)
                {
                    moveNumber(position.child(i).child(1));
                }
            }
            else
            {
                moveNumber(position.child(1));
            }
        }
    }

    /**
     * Moves a vertical position.
     *
     * @param number The pointer of the number, possibly of none.
     */
    private void moveNumber(JsonPointer number)
    {
        final JsonValue value = builder.find(number);
        if (value != null)
        {
            builder.replace(number, value.asDouble() + shift);
        }
    }
}
