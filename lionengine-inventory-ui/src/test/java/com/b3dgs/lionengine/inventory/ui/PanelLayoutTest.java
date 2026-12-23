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
package com.b3dgs.lionengine.inventory.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link PanelLayout}, {@link GridArea}, {@link PanelArea} and {@link PanelLayoutLoader}: the reference
 * layout file, each refusal of a file with its file, line and field, and the layout built in code (REQ-INV-011,
 * ADR-0171 decision 3, ADR-0177).
 */
final class PanelLayoutTest
{
    /** Key of the reference layout file. */
    private static final ResourceKey KEY = new ResourceKey("backpack.json");
    /** Message of an unknown member. */
    private static final String UNKNOWN = "Unknown field";
    /** Message of a size below 1. */
    private static final String BELOW_ONE = "Below the minimum 1: ";
    /** Error of an empty text. */
    private static final String SHORTER = "Shorter than the minimum length 1: 0";
    /** Error of an image key that is not a resource key. */
    private static final String INVALID = "Invalid resource key: /a.png";
    /** Message of an area outside the panel. */
    private static final String OUTSIDE = "Area outside the panel: ";
    /** Message of an id given twice. */
    private static final String TWICE = "Area id given twice: ";
    /** Message of a missing member. */
    private static final String MISSING = "Missing value";
    /** Member {@code id}. */
    private static final String ID = "id";
    /** Member {@code width}. */
    private static final String WIDTH = "width";

    /**
     * Returns the resources of the reference layout file.
     *
     * @return The resources over the test class path.
     */
    private static Resources reference()
    {
        return new Resources(new ClassPathProvider(PanelLayoutTest.class.getClassLoader(),
                                                   "com/b3dgs/lionengine/inventory/ui"));
    }

    /**
     * Returns the text of the reference layout file, with Unix line endings whatever the checkout.
     *
     * @return The text.
     */
    private static String referenceText()
    {
        final byte[] bytes = reference().readBytes(KEY, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
        return new String(bytes, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /**
     * Loads a layout file held in memory.
     *
     * @param text The text of the file.
     * @return The layout.
     */
    private static PanelLayout load(String text)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
        return new PanelLayoutLoader(new Resources(provider)).load(KEY);
    }

    /**
     * Loads the reference layout with one text replaced.
     *
     * @param before The text to replace, present once in the reference file.
     * @param after The text put in its place.
     * @return The layout.
     */
    private static PanelLayout loadChanged(String before, String after)
    {
        final String text = referenceText();
        final int index = text.indexOf(before);
        assertTrue(index >= 0, before);
        assertEquals(index, text.lastIndexOf(before), before);
        return load(text.replace(before, after));
    }

    /**
     * Returns the mistakes of a file and where they are reported.
     *
     * @return The cases: the text replaced, its replacement, the line, the field and the start of the message.
     */
    static Stream<Arguments> mistakes()
    {
        final String weapon = "\"id\": \"weapon\", \"x\": 8, \"y\": 8, \"width\": 32";
        final String close = "\"x\": 136, \"y\": 132, \"width\": 32, \"height\": 16}";
        return Stream.of(Arguments.of("\"version\": 1", "\"version\": 2", 3, "version", "Unsupported version 2"),
                         Arguments.of("\"lionengine.panel\"", "\"lionengine.items\"", 2, "format", "Unknown format lionengine.items"),
                         Arguments.of("\"width\": 176,", "", 1, WIDTH, MISSING),
                         Arguments.of("\"width\": 176,", "\"width\": 0,", 5, WIDTH, BELOW_ONE + 0),
                         Arguments.of("\"height\": 152,", "\"height\": -2,", 6, "height", BELOW_ONE + -2),
                         Arguments.of("\"height\": 152,", "\"height\": 152, \"depth\": 3,", 6, "depth", UNKNOWN),
                         Arguments.of("\"inventory/backpack_panel.png\"", "\"\"", 7, "background", SHORTER),
                         Arguments.of("\"inventory/backpack_panel.png\"", "\"/a.png\"", 7, "background", INVALID),
                         Arguments.of("\"cellWidth\": 16", "\"cellWidth\": 0", 9, "cellWidth", BELOW_ONE),
                         Arguments.of("\"cellHeight\": 16", "\"cellHeight\": 0", 9, "cellHeight", BELOW_ONE),
                         Arguments.of("\"inventory/cell.png\"", "\"\"", 9, "cell", SHORTER),
                         Arguments.of("\"inventory/cell.png\"", "\"/a.png\"", 9, "cell", INVALID),
                         Arguments.of("\"inventory/cell.png\"}", "\"inventory/cell.png\", \"columns\": 10}", 9,
                                      "columns", UNKNOWN),
                         Arguments.of("\"id\": \"backpack\", \"x\": 8", "\"id\": \"backpack\", \"x\": 161", 9, "x",
                                      OUTSIDE + "backpack"),
                         Arguments.of("\"x\": 8, \"y\": 64", "\"x\": 8, \"y\": 137", 9, "y", OUTSIDE + "backpack"),
                         Arguments.of(weapon, weapon.replace("32", "0"), 12, WIDTH, BELOW_ONE),
                         Arguments.of("\"id\": \"armor\", \"x\": 72", "\"id\": \"armor\", \"x\": -1", 13, "x",
                                      OUTSIDE + "armor"),
                         Arguments.of("\"id\": \"shield\", \"x\": 136", "\"id\": \"shield\", \"x\": 145", 14, "x",
                                      OUTSIDE + "shield"),
                         Arguments.of("\"id\": \"shield\", \"x\": 136, \"y\": 8",
                                      "\"id\": \"shield\", \"x\": 136, \"y\": 105", 14, "y", OUTSIDE + "shield"),
                         Arguments.of("\"id\": \"close\"", "\"id\": \"weapon\"", 18, ID, TWICE + "weapon"),
                         Arguments.of("\"id\": \"sort\"", "\"id\": \"backpack\"", 17, ID, TWICE + "backpack"),
                         Arguments.of("\"id\": \"sort\"", "\"id\": \"\"", 17, ID, SHORTER),
                         Arguments.of("{\"id\": \"sort\", ", "{", 17, ID, MISSING),
                         Arguments.of("\"id\": \"close\", ", "\"id\": \"close\", \"key\": \"c\", ", 18, "key", UNKNOWN),
                         Arguments.of(close, close.replace("16}", "0}"), 18, "height", BELOW_ONE));
    }

    /**
     * The reference file gives the layout built in code by {@link ReferencePanel#layout()}.
     */
    @Test
    void testReference()
    {
        final PanelLayout layout = new PanelLayoutLoader(reference()).load(KEY);
        final PanelLayout expected = ReferencePanel.layout();

        assertEquals(ReferencePanel.WIDTH, layout.width());
        assertEquals(ReferencePanel.HEIGHT, layout.height());
        assertTrue(layout.hasBackground());
        assertEquals(ReferencePanel.BACKGROUND, layout.background());
        assertEquals(expected.grids(), layout.grids());
        assertEquals(expected.slots(), layout.slots());
        assertEquals(expected.buttons(), layout.buttons());
        final GridArea grid = layout.grids().get(0);
        assertEquals(ReferencePanel.BACKPACK, grid.id());
        assertEquals(ReferencePanel.GRID_X, grid.x());
        assertEquals(ReferencePanel.GRID_Y, grid.y());
        assertEquals(ReferencePanel.CELL_SIZE, grid.cellWidth());
        assertEquals(ReferencePanel.CELL_SIZE, grid.cellHeight());
        assertTrue(grid.hasCell());
        assertEquals(ReferencePanel.CELL, grid.cell());
        assertEquals(new PanelArea(ReferencePanel.ARMOR, 72, 8, 32, 48), layout.slots().get(1));
        assertEquals(List.of(ReferencePanel.SORT, ReferencePanel.CLOSE),
                     List.of(layout.buttons().get(0).id(), layout.buttons().get(1).id()));
    }

    /**
     * The background and the three arrays are optional; a comment is allowed in an area; an area may touch the edges.
     */
    @Test
    void testOptionalMembers()
    {
        final PanelLayout bare = load("{\"format\": \"lionengine.panel\", \"version\": 1, \"width\": 40, \"height\": 20}");

        assertFalse(bare.hasBackground());
        assertNull(bare.background());
        assertTrue(bare.grids().isEmpty());
        assertTrue(bare.slots().isEmpty());
        assertTrue(bare.buttons().isEmpty());

        final PanelLayout edges = loadChanged("{\"id\": \"sort\", \"x\": 8, \"y\": 132,",
                                              "{\"id\": \"sort\", \"comment\": \"bottom-left\", \"x\": 0, \"y\": 136,");
        assertEquals(new PanelArea(ReferencePanel.SORT, 0, 136, 32, 16), edges.buttons().get(0));
        final PanelLayout plain = loadChanged(", \"cell\": \"inventory/cell.png\"", "");
        assertFalse(plain.grids().get(0).hasCell());
        assertNull(plain.grids().get(0).cell());
    }

    /**
     * Each mistake of a file is refused with the key of the file, the line and the field.
     *
     * @param before The text replaced.
     * @param after The text put in its place.
     * @param line The line of the error.
     * @param field The field of the error.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("mistakes")
    void testMistake(String before, String after, int line, String field, String message)
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loadChanged(before, after));

        assertEquals(KEY.path(), error.getSource());
        assertEquals(line, error.getLine(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    /**
     * The JSON path of a refusal locates the value in the file; an area that is not an object is refused at its line.
     */
    @Test
    void testMistakeLocation()
    {
        final DefinitionException outside = assertThrows(DefinitionException.class,
                                                         () -> loadChanged("\"id\": \"armor\", \"x\": 72",
                                                                           "\"id\": \"armor\", \"x\": 150"));
        assertEquals("$.slots[1].x", outside.getPath());

        final DefinitionException element = assertThrows(DefinitionException.class,
                                                         () -> loadChanged("{\"id\": \"sort\", \"x\": 8, \"y\": 132, "
                                                                           + "\"width\": 32, \"height\": 16}", "7"));
        assertEquals(17, element.getLine(), element.getMessage());
        assertEquals("$.buttons[0]", element.getPath());
    }

    /**
     * A file that is missing, too large or not JSON is refused by the loader.
     */
    @Test
    void testLoaderErrors()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final PanelLayoutLoader loader = new PanelLayoutLoader(new Resources(provider));
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());

        provider.put(KEY, "{\"format\": ".getBytes(StandardCharsets.UTF_8));
        assertThrows(DefinitionException.class, () -> loader.load(KEY));

        final PanelLayoutLoader small = new PanelLayoutLoader(reference(), new JsonReader(32, 8, 32));
        assertThrows(DefinitionException.class, () -> small.load(KEY));
    }

    /**
     * The loader and the reader refuse a {@code null} argument.
     */
    @Test
    void testLoaderArguments()
    {
        final Resources resources = reference();
        final PanelLayoutLoader loader = new PanelLayoutLoader(resources);
        assertThrows(IllegalArgumentException.class, () -> new PanelLayoutLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayoutLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> PanelLayout.read(null));
    }

    /**
     * A layout built in code keeps its values and copies its lists.
     */
    @Test
    void testCode()
    {
        final List<PanelArea> buttons = new ArrayList<>();
        buttons.add(new PanelArea(ReferencePanel.SORT, 0, 0, 40, 20));
        final PanelLayout layout = new PanelLayout(40, 20, null, List.of(), List.of(), buttons);
        buttons.clear();

        assertEquals(40, layout.width());
        assertEquals(20, layout.height());
        assertFalse(layout.hasBackground());
        assertEquals(1, layout.buttons().size());
        final List<PanelArea> list = layout.buttons();
        final PanelArea area = new PanelArea(ReferencePanel.CLOSE, 0, 0, 1, 1);
        assertThrows(UnsupportedOperationException.class, () -> list.add(area));
        final PanelArea sort = layout.buttons().get(0);
        assertEquals(ReferencePanel.SORT, sort.id());
        assertEquals(0, sort.x());
        assertEquals(0, sort.y());
        assertEquals(40, sort.width());
        assertEquals(20, sort.height());
    }

    /**
     * A layout built in code refuses a size below 1, a {@code null} list or element, an id
     * given twice in the layout and an area outside the panel.
     */
    @Test
    void testCodeRefusals()
    {
        final List<GridArea> none = List.of();
        final List<PanelArea> empty = List.of();
        final GridArea grid = new GridArea("grid", 0, 0, 10, 10, null);
        final List<GridArea> grids = List.of(grid);
        final List<PanelArea> twice = List.of(new PanelArea("grid", 0, 0, 1, 1));
        final List<PanelArea> holed = Arrays.asList(new PanelArea("a", 0, 0, 1, 1), null);
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(0, 10, null, none, empty, empty));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 0, null, none, empty, empty));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, null, empty, empty));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, none, null, empty));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, none, empty, null));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, none, holed, empty));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, grids, empty, twice));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(9, 10, null, grids, empty, empty));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 9, null, grids, empty, empty));
        final List<PanelArea> negative = List.of(new PanelArea("a", -1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, none, negative, empty));
        final List<PanelArea> below = List.of(new PanelArea("a", 0, 10, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PanelLayout(10, 10, null, none, empty, below));
        assertEquals(grids, new PanelLayout(10, 10, null, grids, empty, empty).grids());
    }

    /**
     * An area refuses an empty or {@code null} id and a size below 1.
     */
    @Test
    void testAreaRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new GridArea(null, 0, 0, 1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new GridArea("", 0, 0, 1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new GridArea("g", 0, 0, 0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new GridArea("g", 0, 0, 1, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new PanelArea(null, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PanelArea("", 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PanelArea("a", 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new PanelArea("a", 0, 0, 1, 0));
    }

    /**
     * Tests that the published schema is closed: no parameter can be declared on it.
     */
    @Test
    void testSchemaClosed()
    {
        final ParameterBuilder<String> builder = PanelLayout.getSchema().text("extra");

        assertThrows(IllegalStateException.class, () -> builder.defaultValue("x"));
    }
}
