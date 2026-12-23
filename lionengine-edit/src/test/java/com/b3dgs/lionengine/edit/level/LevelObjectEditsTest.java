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

import static com.b3dgs.lionengine.edit.level.LevelFiles.assertOperation;
import static com.b3dgs.lionengine.edit.level.LevelFiles.at;
import static com.b3dgs.lionengine.edit.level.LevelFiles.json;
import static com.b3dgs.lionengine.edit.level.LevelFiles.level;
import static com.b3dgs.lionengine.edit.level.LevelFiles.roundTrip;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * Tests of the groups of the objects, values and shapes of a level document (ADR-0382, level-format.md, "Operations of
 * a level document", REQ-EDIT-007): each gesture applied to an edit document checked by the level reader, undone to the
 * same bytes and redone, with the {@code test} of the old values it replaces; a value the check of the level refuses
 * changes nothing.
 */
final class LevelObjectEditsTest
{
    /** The objects of the layer {@code things}. */
    private static final String OBJECTS = "/layers/1/objects";
    /** The crate. */
    private static final String CRATE = OBJECTS + "/0";
    /** The post. */
    private static final String POST = OBJECTS + "/1";
    /** The lamp. */
    private static final String LAMP = OBJECTS + "/2";
    /** The size of the crate. */
    private static final String SIZE = CRATE + "/values/size";
    /** The light of the lamp. */
    private static final String LIGHT = LAMP + "/values/game:light";
    /** The shapes of the layer {@code things}. */
    private static final String SHAPES = "/layers/1/shapes";
    /** The path of the size in the values. */
    private static final String SIZE_PATH = "/size";
    /** An index of a shape outside the layer. */
    private static final int NO_SHAPE = 3;
    /** Tolerance of the reals. */
    private static final double DELTA = 1.0E-9;

    /**
     * Returns the objects of the layer {@code things}.
     *
     * @param document The document.
     * @return The objects.
     */
    private static List<LevelObject> things(EditDocument document)
    {
        return ((ObjectLayer) level(document).layers().get(1)).objects();
    }

    /**
     * Returns a shape of the layer {@code things}.
     *
     * @param document The document.
     * @param index The index of the shape.
     * @return The coordinates of the shape.
     */
    private static List<Double> shape(EditDocument document, int index)
    {
        return ((ObjectLayer) level(document).layers().get(1)).shapes().get(index).coordinates();
    }

    /**
     * An object of a registry id added at the end of a layer, after the test of the name of the layer; an object
     * removed and an object moved, each after the test of the values it replaces.
     */
    @Test
    void testObjects()
    {
        final EditDocument document = LevelFiles.open();
        final LevelObject crate = new LevelObject(null, LevelFiles.CRATE, "crate", 0.5, 2.0, null);
        final OperationGroup added = new LevelEdits(document.getRoot()).addObject(1, crate);
        assertEquals(LevelEdits.ADD_OBJECT, added.getLabel());
        assertOperation(added, 0, Operation.Kind.TEST, "/layers/1/name");
        assertOperation(added, 1, Operation.Kind.ADD, OBJECTS + "/-");
        roundTrip(document, added);
        assertEquals(crate, things(document).get(3));

        final OperationGroup removed = new LevelEdits(document.getRoot()).removeObject(1, 1);
        assertOperation(removed, 0, Operation.Kind.TEST, POST);
        assertOperation(removed, 1, Operation.Kind.REMOVE, POST);
        roundTrip(document, removed);
        assertEquals(3, things(document).size());

        final OperationGroup moved = new LevelEdits(document.getRoot()).moveObject(1, 0, 2.5, 1.5);
        assertEquals(4, moved.size());
        assertOperation(moved, 0, Operation.Kind.TEST, CRATE + "/x");
        assertOperation(moved, 1, Operation.Kind.REPLACE, CRATE + "/x");
        assertOperation(moved, 2, Operation.Kind.TEST, CRATE + "/y");
        assertOperation(moved, 3, Operation.Kind.REPLACE, CRATE + "/y");
        roundTrip(document, moved);
        assertEquals(2.5, things(document).get(0).x(), DELTA);
        assertEquals(1.5, things(document).get(0).y(), DELTA);

        final OperationGroup markers = new LevelEdits(document.getRoot()).addObject(2, crate);
        assertOperation(markers, 1, Operation.Kind.ADD, "/layers/2/objects/-");
        roundTrip(document, markers);
    }

    /**
     * Objects refused before any group: a tile layer, an index outside, no object, a position not finite.
     */
    @Test
    void testObjectsRefused()
    {
        final LevelEdits edits = new LevelEdits(LevelFiles.open().getRoot());
        final LevelObject crate = new LevelObject(null, LevelFiles.CRATE, null, 0.5, 2.0, null);

        assertThrows(IllegalArgumentException.class, () -> edits.addObject(0, crate));
        assertThrows(IllegalArgumentException.class, () -> edits.addObject(1, null));
        assertThrows(IllegalArgumentException.class, () -> edits.removeObject(1, 3));
        assertThrows(IllegalArgumentException.class, () -> edits.removeObject(1, -1));
        assertThrows(IllegalArgumentException.class, () -> edits.removeObject(0, 0));
        assertThrows(IllegalArgumentException.class, () -> edits.moveObject(1, 0, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.moveObject(1, 0, 1.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> edits.moveObject(2, 0, 1.0, 1.0));
    }

    /**
     * A value written replaced after its test; a value of an object without values added with its trait after the
     * test of the object; a member added to a trait after the test of the trait.
     */
    @Test
    void testSetValue()
    {
        final EditDocument document = LevelFiles.open();
        final OperationGroup size = new LevelEdits(document.getRoot()).setValue(1, 0, SIZE_PATH, json("4"));
        assertEquals(LevelEdits.SET_VALUE, size.getLabel());
        assertOperation(size, 0, Operation.Kind.TEST, SIZE);
        assertOperation(size, 1, Operation.Kind.REPLACE, SIZE);
        roundTrip(document, size);
        assertEquals(4, at(document, SIZE).asInt());

        final OperationGroup health = new LevelEdits(document.getRoot()).setValue(1,
                                                                                  1,
                                                                                  "/game:health/points",
                                                                                  json("5"));
        assertEquals(4, health.size());
        assertOperation(health, 0, Operation.Kind.TEST, POST);
        assertOperation(health, 1, Operation.Kind.ADD, POST + "/values");
        assertOperation(health, 2, Operation.Kind.ADD, POST + "/values/game:health");
        assertOperation(health, 3, Operation.Kind.ADD, POST + "/values/game:health/points");
        roundTrip(document, health);
        assertEquals(5, at(document, POST + "/values/game:health/points").asInt());

        final OperationGroup flicker = new LevelEdits(document.getRoot()).setValue(1,
                                                                                   2,
                                                                                   "/game:light/flicker",
                                                                                   json("true"));
        assertEquals(2, flicker.size());
        assertOperation(flicker, 0, Operation.Kind.TEST, LIGHT);
        assertOperation(flicker, 1, Operation.Kind.ADD, LIGHT + "/flicker");
        roundTrip(document, flicker);
        assertTrue(at(document, LIGHT + "/flicker").asBoolean());
    }

    /**
     * A value the check of the level refuses (a crate of size zero) is refused when its group applies, naming the
     * value, and changes nothing.
     */
    @Test
    void testSetValueRefusedByCheck()
    {
        final EditDocument document = LevelFiles.open();
        final byte[] before = document.toBytes();
        final OperationGroup zero = new LevelEdits(document.getRoot()).setValue(1, 0, SIZE_PATH, json("0"));

        final DefinitionException error = assertThrows(DefinitionException.class, () -> document.apply(zero));

        assertEquals(LevelFiles.SIZE, error.getParameter());
        assertArrayEquals(before, document.toBytes());
        assertFalse(document.canUndo());
    }

    /**
     * Values refused before any group: a path that is not a pointer below the values, a path through a number, no
     * value, a value reset that is not written or is an element of a list.
     */
    @Test
    void testValuesRefused()
    {
        final LevelEdits edits = new LevelEdits(LevelFiles.open().getRoot());
        final JsonValue four = json("4");
        final JsonValue list = json("[1, 2]");

        assertThrows(IllegalArgumentException.class, () -> edits.setValue(1, 0, "", four));
        assertThrows(IllegalArgumentException.class, () -> edits.setValue(1, 0, "size", four));
        assertThrows(IllegalArgumentException.class, () -> edits.setValue(1, 0, null, four));
        assertThrows(IllegalArgumentException.class, () -> edits.setValue(1, 0, "/size/inner", four));
        assertThrows(IllegalArgumentException.class, () -> edits.setValue(1, 0, SIZE_PATH, null));
        assertThrows(IllegalArgumentException.class, () -> edits.setValue(1, 3, SIZE_PATH, four));
        assertThrows(IllegalArgumentException.class, () -> edits.resetValue(1, 1, SIZE_PATH));
        assertThrows(IllegalArgumentException.class, () -> edits.resetValue(1, 0, "/other"));
        assertThrows(IllegalArgumentException.class, () -> edits.resetValue(1, 0, ""));

        final EditDocument document = LevelFiles.open();
        document.apply(new LevelEdits(document.getRoot()).setValue(1, 0, "/sizes", list));
        final LevelEdits listed = new LevelEdits(document.getRoot());
        assertThrows(IllegalArgumentException.class, () -> listed.resetValue(1, 0, "/sizes/0"));
        assertThrows(IllegalArgumentException.class, () -> listed.setValue(1, 0, "/sizes/2/inner", four));
    }

    /**
     * A value reset: the only value of an object removes its values; a member of a trait with another removes the
     * member only; the only trait of the values removes the values.
     */
    @Test
    void testResetValue()
    {
        final EditDocument document = LevelFiles.open();
        final OperationGroup size = new LevelEdits(document.getRoot()).resetValue(1, 0, SIZE_PATH);
        assertEquals(LevelEdits.RESET_VALUE, size.getLabel());
        assertOperation(size, 0, Operation.Kind.TEST, CRATE + "/values");
        assertOperation(size, 1, Operation.Kind.REMOVE, CRATE + "/values");
        roundTrip(document, size);
        assertNull(at(document, CRATE + "/values"));

        final OperationGroup radius = new LevelEdits(document.getRoot()).resetValue(1, 2, "/game:light/radius");
        assertOperation(radius, 1, Operation.Kind.REMOVE, LIGHT + "/radius");
        roundTrip(document, radius);
        assertEquals("warm", at(document, LIGHT + "/color").asString());

        final OperationGroup light = new LevelEdits(document.getRoot()).resetValue(1, 2, "/game:light");
        assertOperation(light, 1, Operation.Kind.REMOVE, LAMP + "/values");
        roundTrip(document, light);
        assertNull(at(document, LAMP + "/values"));
    }

    /**
     * Shapes added to a layer with shapes and to a layer without, removed, translated and reshaped point by point.
     */
    @Test
    void testShapes()
    {
        final EditDocument document = LevelFiles.open();
        final LevelShape spawn = new LevelShape("spawn", LevelShape.Kind.POINT, List.of(Double.valueOf(1.0),
                                                                                        Double.valueOf(2.0)));
        final OperationGroup added = new LevelEdits(document.getRoot()).addShape(1, spawn);
        assertEquals(LevelEdits.ADD_SHAPE, added.getLabel());
        assertOperation(added, 0, Operation.Kind.TEST, "/layers/1/name");
        assertOperation(added, 1, Operation.Kind.ADD, SHAPES + "/-");
        roundTrip(document, added);

        final OperationGroup first = new LevelEdits(document.getRoot()).addShape(2, spawn);
        assertOperation(first, 0, Operation.Kind.TEST, "/layers/2");
        assertOperation(first, 1, Operation.Kind.ADD, "/layers/2/shapes");
        roundTrip(document, first);
        assertEquals(List.of(spawn), ((ObjectLayer) level(document).layers().get(2)).shapes());

        final OperationGroup removed = new LevelEdits(document.getRoot()).removeShape(1, 0);
        assertOperation(removed, 0, Operation.Kind.TEST, SHAPES + "/0");
        assertOperation(removed, 1, Operation.Kind.REMOVE, SHAPES + "/0");
        roundTrip(document, removed);

        final OperationGroup exit = new LevelEdits(document.getRoot()).moveShape(1, 0, 1.0, -0.5);
        assertEquals(LevelEdits.MOVE_SHAPE, exit.getLabel());
        assertOperation(exit, 0, Operation.Kind.TEST, SHAPES + "/0/rectangle");
        assertOperation(exit, 1, Operation.Kind.REPLACE, SHAPES + "/0/rectangle");
        roundTrip(document, exit);
        assertEquals(List.of(Double.valueOf(4.0), Double.valueOf(0.5), Double.valueOf(1.0), Double.valueOf(2.0)),
                     shape(document, 0));

        final OperationGroup patrol = new LevelEdits(document.getRoot()).moveShape(1, 1, 0.5, 0.5);
        assertOperation(patrol, 1, Operation.Kind.REPLACE, SHAPES + "/1/polyline");
        roundTrip(document, patrol);
        assertEquals(List.of(Double.valueOf(1.5), Double.valueOf(1.5), Double.valueOf(2.5), Double.valueOf(1.5)),
                     shape(document, 1));
    }

    /**
     * Points of shapes moved: a point of a polyline, the two corners of a rectangle, the other corner in place, the
     * point of a point; the points a shape does not have and a rectangle turned inside out refused.
     */
    @Test
    void testMovePoint()
    {
        final EditDocument document = LevelFiles.open();
        roundTrip(document, new LevelEdits(document.getRoot()).movePoint(1, 2, 1, 3.0, 2.0));
        assertEquals(List.of(Double.valueOf(1.0), Double.valueOf(1.0), Double.valueOf(3.0), Double.valueOf(2.0)),
                     shape(document, 2));

        roundTrip(document, new LevelEdits(document.getRoot()).movePoint(1, 1, 0, 2.0, 0.0));
        assertEquals(List.of(Double.valueOf(2.0), Double.valueOf(0.0), Double.valueOf(2.0), Double.valueOf(3.0)),
                     shape(document, 1));

        roundTrip(document, new LevelEdits(document.getRoot()).movePoint(1, 1, 1, 5.0, 4.0));
        assertEquals(List.of(Double.valueOf(2.0), Double.valueOf(0.0), Double.valueOf(3.0), Double.valueOf(4.0)),
                     shape(document, 1));

        final OperationGroup start = new LevelEdits(document.getRoot()).movePoint(1, 0, 0, 1.0, 1.5);
        assertOperation(start, 1, Operation.Kind.REPLACE, SHAPES + "/0/point");
        roundTrip(document, start);
        assertEquals(List.of(Double.valueOf(1.0), Double.valueOf(1.5)), shape(document, 0));

        final LevelEdits edits = new LevelEdits(document.getRoot());
        assertThrows(IllegalArgumentException.class, () -> edits.movePoint(1, 0, 1, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.movePoint(1, 1, 2, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.movePoint(1, 1, 1, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.movePoint(1, 2, -1, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.movePoint(1, NO_SHAPE, 0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.moveShape(0, 0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.moveShape(1, 0, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> edits.removeShape(2, 0));
        assertThrows(IllegalArgumentException.class, () -> edits.addShape(1, null));
        assertThrows(IllegalArgumentException.class, () -> edits.addShape(0, null));
    }
}
