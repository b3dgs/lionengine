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
package com.b3dgs.lionengine.editor.view.page;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * Test of {@link PageEdits}: the changes of a page as operations its document accepts, undone in one step (ADR-0594).
 */
final class PageEditsTest
{
    /** The first widget of the first page. */
    private static final String PLAY = "/pages/0/widgets/0";
    /** The rectangle of the first widget. */
    private static final PageArea PLAY_AREA = new PageArea(20, 30, 80, 12);
    /** The rectangle of the second widget. */
    private static final PageArea QUIT_AREA = new PageArea(20, 50, 90, 14);

    /**
     * Returns the text of a value of a document.
     *
     * @param document The document.
     * @param pointer The pointer of the value.
     * @return The value, {@code null} if absent.
     */
    private static String get(EditDocument document, String pointer)
    {
        final Object value = JsonPointer.parse(pointer).find(document.getRoot());
        return value == null ? null : value.toString();
    }

    /**
     * Returns a rectangle of a document.
     *
     * @param document The document.
     * @param pointer The pointer of the object that holds it.
     * @return The rectangle.
     */
    private static PageArea area(EditDocument document, String pointer)
    {
        return PageJson.read(JsonPointer.parse(pointer).find(document.getRoot()).asObject());
    }

    /**
     * Applies a change, then checks that one undo gives the file back.
     *
     * @param document The document, unchanged.
     * @param group The change.
     */
    private static void applyUndoRedo(EditDocument document, OperationGroup group)
    {
        final byte[] before = document.toBytes();
        document.apply(group);
        final byte[] after = document.toBytes();
        document.undo();

        assertArrayEquals(before, document.toBytes());

        document.redo();

        assertArrayEquals(after, document.toBytes());
    }

    /**
     * Tests a drag of a widget of a free page: each step replaces the last one, and one undo removes them all, a step
     * back to the start included.
     */
    @Test
    void testPlaceFree()
    {
        final EditDocument document = PagesFile.open();
        final byte[] before = document.toBytes();
        final PageEdits edits = PageEdits.of(document, 0);
        document.apply(edits.place(0, PLAY_AREA, new PageArea(21, 30, 80, 12)), false);
        document.apply(edits.place(0, PLAY_AREA, PLAY_AREA), true);
        document.apply(edits.place(0, PLAY_AREA, new PageArea(40, 60, 70, 20)), true);

        assertEquals(PageArrangement.FREE, edits.getArrangement());
        assertEquals(new PageArea(40, 60, 70, 20), area(document, PLAY + "/bounds"));

        document.undo();

        assertArrayEquals(before, document.toBytes());
        assertFalse(document.canUndo());
    }

    /**
     * Tests a drag of a widget of an arranged page: the arrangement moves, and every widget takes the size.
     */
    @Test
    void testPlaceArranged()
    {
        final EditDocument document = PagesFile.open();
        final PageEdits edits = PageEdits.of(document, 1);
        final PageArea second = new PageArea(10, 34, 100, 12);
        document.apply(edits.place(1, second, new PageArea(15, 30, 120, 10)));

        assertEquals(PageArrangement.COLUMN, edits.getArrangement());
        assertEquals(new PageArea(15, 16, 120, 10), area(document, "/pages/1/column"));

        document.apply(edits.place(1, second, new PageArea(10, 34, 100, 1)));

        assertEquals(new PageArea(10, 20, 100, 1), area(document, "/pages/1/column"));
    }

    /**
     * Tests that each kind can be added to a free page and to an arranged one, twice, with ids of its own.
     *
     * @param kind The kind.
     */
    @ParameterizedTest
    @EnumSource(PageWidgetKind.class)
    void testAdd(PageWidgetKind kind)
    {
        final EditDocument document = PagesFile.open();
        final PageArea area = new PageArea(5, 6, 96, 40);
        applyUndoRedo(document, PageEdits.of(document, 0).add(kind, area));
        applyUndoRedo(document, PageEdits.of(document, 1).add(kind, area));

        assertEquals(area, area(document, "/pages/0/widgets/2/bounds"));
        assertNull(get(document, "/pages/1/widgets/3/bounds"));
        assertEquals(kind.getTitle(), JsonPointer.parse("/pages/0/widgets/2/label").find(document.getRoot()).asString());
        assertNotEquals(get(document, "/pages/0/widgets/2/id"), get(document, "/pages/1/widgets/3/id"));
    }

    /**
     * Tests the removal of a widget: the links to it go too, the other ones stay.
     */
    @Test
    void testRemove()
    {
        final EditDocument document = PagesFile.open();
        applyUndoRedo(document, PageEdits.of(document, 0).remove(0));

        assertEquals("quit", JsonPointer.parse(PLAY + "/id").find(document.getRoot()).asString());
        assertEquals(0, JsonPointer.parse(PLAY + "/links").find(document.getRoot()).asObject().size());
    }

    /**
     * Tests the order of the widgets.
     */
    @Test
    void testReorder()
    {
        final EditDocument document = PagesFile.open();
        applyUndoRedo(document, PageEdits.of(document, 0).reorder(0, 1));

        assertEquals("play", JsonPointer.parse("/pages/0/widgets/1/id").find(document.getRoot()).asString());
    }

    /**
     * Tests the arrangements of a free page, and back: the widgets stay where they are shown.
     */
    @Test
    void testArrange()
    {
        final EditDocument document = PagesFile.open();
        final List<PageArea> areas = List.of(PLAY_AREA, QUIT_AREA);

        assertNull(PageEdits.of(document, 0).arrange(PageArrangement.FREE, areas));

        applyUndoRedo(document, PageEdits.of(document, 0).arrange(PageArrangement.COLUMN, areas));

        assertEquals(new PageArea(20, 30, 90, 14), area(document, "/pages/0/column"));
        assertNull(get(document, PLAY + "/bounds"));

        applyUndoRedo(document, PageEdits.of(document, 0).arrange(PageArrangement.GRID, areas));

        assertEquals(2L, JsonPointer.parse("/pages/0/grid/columns").find(document.getRoot()).asLong());

        applyUndoRedo(document, PageEdits.of(document, 0).arrange(PageArrangement.ROW, areas));

        assertNull(get(document, "/pages/0/grid"));
        assertNull(get(document, "/pages/0/row/columns"));

        applyUndoRedo(document, PageEdits.of(document, 0).arrange(PageArrangement.FREE, areas));

        assertNull(get(document, "/pages/0/row"));
        assertEquals(QUIT_AREA, area(document, "/pages/0/widgets/1/bounds"));
    }

    /**
     * Tests an arrangement of a page without widgets.
     */
    @Test
    void testArrangeEmpty()
    {
        final EditDocument document = PagesFile.open();
        document.apply(PageEdits.addPage(document));
        document.apply(PageEdits.of(document, 3).arrange(PageArrangement.ROW, List.of()));

        assertTrue(area(document, "/pages/3/row").width() > 1);
    }

    /**
     * Tests the pages: added with an id of its own, without the member of the widgets too, and removed unless a button
     * opens it.
     */
    @Test
    void testPages()
    {
        final EditDocument document = PagesFile.open();
        applyUndoRedo(document, PageEdits.addPage(document));
        applyUndoRedo(document, PageEdits.addPage(document));

        assertEquals("page2", JsonPointer.parse("/pages/4/id").find(document.getRoot()).asString());

        applyUndoRedo(document, PageEdits.of(document, 3).removePage());

        final OperationGroup opened = PageEdits.of(document, 1).removePage();

        assertThrows(DefinitionException.class, () -> document.apply(opened));
    }

    /**
     * Tests a page whose file states no widgets.
     */
    @Test
    void testAddFirst()
    {
        final JsonObject page = PageJson.EMPTY.with(PageJson.ID, JsonValue.of("alone"));
        final EditDocument document = PagesFile.open();
        document.apply(new OperationGroup(List.of(Operation.add("/pages/-", page))));
        applyUndoRedo(document, PageEdits.of(document, 3).add(PageWidgetKind.BUTTON, PLAY_AREA));

        assertTrue(new String(document.toBytes(), StandardCharsets.UTF_8).contains("button1"));
    }

    /**
     * Tests the refusal of a missing document.
     */
    @Test
    void testNoDocument()
    {
        assertThrows(IllegalArgumentException.class, () -> PageEdits.of(null, 0));
        assertThrows(IllegalArgumentException.class, () -> PageEdits.addPage(null));
    }
}
