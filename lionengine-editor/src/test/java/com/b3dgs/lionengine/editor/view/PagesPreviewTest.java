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
package com.b3dgs.lionengine.editor.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.page.PageEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.PagesFile;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.CustomWidget;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.ListRows;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetState;
import com.b3dgs.lionengine.ui.file.PagesContent;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * Test of {@link PagesPreview}: a page drawn as by a game, what the running game gives stood in for, the page shown,
 * and the changes of the document followed or refused (ADR-0594).
 */
final class PagesPreviewTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 180;
    /** Buffer capacity. */
    private static final int CAPACITY = 512;
    /** The fill of the widgets of the theme of the game. */
    private static final int FILL = 0xFF102030;
    /** The strings file. */
    private static final ResourceKey STRINGS = new ResourceKey("strings.json");

    /** The backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The document. */
    private final EditDocument document = PagesFile.open();
    /** The registry. */
    private final EditorRegistry registry = new EditorRegistry();
    /** The files of the project. */
    private final StreamProvider files = new StreamProvider();

    /**
     * Creates the view.
     *
     * @return The view.
     */
    private PagesPreview create()
    {
        return new PagesPreview(document, registry, new Resources(files), backend.getTextureStore(), WIDTH, HEIGHT);
    }

    /**
     * Applies one operation and reloads a view.
     *
     * @param preview The view.
     * @param operation The operation.
     * @return {@code true} if the view follows.
     */
    private boolean apply(PagesPreview preview, Operation operation)
    {
        document.apply(new OperationGroup(List.of(operation)));
        return preview.reload(document);
    }

    /**
     * Returns the text of the label of a widget.
     *
     * @param preview The view.
     * @param index The index of the widget.
     * @return The label.
     */
    private static String getLabel(PagesPreview preview, int index)
    {
        return preview.getWidgets().get(index).getLabel().toString();
    }

    /**
     * Tests that the commands are those of a game with the same theme and strings (REQ-EDIT-006).
     */
    @Test
    void testParity()
    {
        final String strings = "{\"format\": \"lionengine.strings\", \"version\": 1, \"language\": \"en\","
                               + " \"strings\": {\"menu.quit\": \"QUIT\"}}";
        files.register(STRINGS, () -> new ByteArrayInputStream(strings.getBytes(StandardCharsets.UTF_8)));
        registry.getPages().setStrings(STRINGS);
        final EditorFont font = EditorFont.load(backend.getTextureStore());
        final UiTheme theme = new UiTheme(font.font()).withFillColor(WidgetState.NORMAL, FILL);
        registry.getPages().setTheme((sheets, resources) -> theme);
        final PagesPreview preview = create();
        final CommandBuffer shown = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        preview.render(shown, 0.0);

        final Resources resources = new Resources(files);
        final UiScreen screen = new UiScreen(theme,
                                             new ImageCache(resources, backend.getTextureStore()),
                                             backend.getTextureStore());
        final PagesContent content = new PagesContent().setStrings(new StringTableLoader(resources).load(STRINGS))
                                                       .setRows("saves", new NoRows())
                                                       .setWidget(new Map());
        screen.open(PagesDefinition.read(document.getRoot()).create(screen, content).getPage("title"));
        final CommandBuffer played = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        screen.render(played, 0);

        assertEquals("QUIT", getLabel(preview, 1));
        assertTrue(shown.size() > 2);
        assertEquals(played.size(), shown.size());
        final RenderCommand first = new RenderCommand();
        final RenderCommand second = new RenderCommand();
        for (int i = 0; i < shown.size(); i++)
        {
            shown.readEntry(i, first);
            played.readEntry(i, second);

            assertEquals(second.getX(), first.getX());
            assertEquals(second.getY(), first.getY());
            assertEquals(second.getSourceX(), first.getSourceX());
            assertEquals(second.getSourceWidth(), first.getSourceWidth());
            assertEquals(second.getTint(), first.getTint());
        }
        screen.close();
        preview.close();
        font.sheets().release();
    }

    /**
     * Tests the view without anything of the game: the keys as texts, the lists and the custom widgets stood in for,
     * and the widget under a point.
     */
    @Test
    void testAlone()
    {
        final PagesPreview preview = create();

        assertEquals(List.of("title", "options", "cells"), preview.getPageIds());
        assertEquals(0, preview.getPageIndex());
        assertEquals("menu.quit", getLabel(preview, 1));
        assertEquals(0, preview.getWidgetAt(20.0, 30.0));
        assertEquals(1, preview.getWidgetAt(109.5, 63.5));
        assertEquals(PagesPreview.NO_WIDGET, preview.getWidgetAt(110.0, 55.0));

        assertTrue(preview.selectPage(1));
        assertEquals(1, preview.getPageIndex());
        assertEquals(3, preview.getWidgets().size());
        assertFalse(preview.getWidgets().get(0) instanceof Label);
        preview.update(1.0);
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        preview.render(buffer, 0.0);
        final int count = buffer.size();
        preview.setBackground(0x102030);
        buffer.clear();
        preview.render(buffer, 0.0);

        assertEquals(count + 1, buffer.size());
        assertEquals(0x102030, preview.getBackground());
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(-2));
        assertThrows(IllegalArgumentException.class, () -> preview.selectPage(3));
        assertThrows(IllegalArgumentException.class, () -> preview.selectPage(-1));
        preview.close();
        preview.close();
        assertThrows(IllegalStateException.class, () -> preview.update(1.0));
        assertThrows(IllegalStateException.class, () -> preview.render(buffer, 0.0));
    }

    /**
     * Tests the changes: followed, refused with the view as it was, and the last page shown once its page is removed.
     */
    @Test
    void testReload()
    {
        final PagesPreview preview = create();

        assertTrue(apply(preview, Operation.replace("/pages/0/widgets/0/bounds/x", 33L)));
        assertEquals(33, preview.getWidgets().get(0).getX());

        final JsonValue icon = new JsonReader().read("{\"icon\": {\"image\": \"none.png\", \"width\": 8,"
                                                     + " \"height\": 8}}",
                                                     "icon");
        assertTrue(apply(preview, Operation.add("/pages/0/widgets/0/label", "NEW")));
        document.apply(new OperationGroup(List.of(Operation.remove("/pages/0/widgets/0/button"),
                                                  Operation.add("/pages/0/widgets/0/imageButton", icon))));

        assertFalse(preview.reload(document));
        assertTrue(preview.getRefusal().contains("none.png"), preview.getRefusal());
        assertEquals("NEW", getLabel(preview, 0));

        document.undo();

        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());
        assertTrue(preview.selectPage(2));
        assertTrue(apply(preview, Operation.remove("/pages/2")));
        assertEquals(1, preview.getPageIndex());
        assertThrows(IllegalArgumentException.class, () -> preview.reload(null));
        preview.close();
    }

    /**
     * Tests the changes the reader refuses: a page a button opens cannot be removed.
     */
    @Test
    void testRemoveOpened()
    {
        final EditDocument document = PagesFile.open();
        final OperationGroup opened = PageEdits.of(document, 1).removePage();

        assertThrows(DefinitionException.class, () -> document.apply(opened));
    }

    /**
     * The rows a game gives, none.
     */
    private static final class NoRows implements ListRows
    {
        /**
         * Creates the rows.
         */
        NoRows()
        {
            super();
        }

        @Override
        public int size()
        {
            return 0;
        }

        @Override
        public void get(int index, StringBuilder builder)
        {
            throw new IndexOutOfBoundsException(index);
        }
    }

    /**
     * The widget of a game.
     */
    private static final class Map extends CustomWidget
    {
        /**
         * Creates the widget.
         */
        Map()
        {
            super("map", "");
        }
    }
}
