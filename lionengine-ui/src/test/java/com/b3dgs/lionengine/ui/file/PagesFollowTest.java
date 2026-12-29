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
package com.b3dgs.lionengine.ui.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiFixture;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of {@link Pages#follow(PagesDefinition)}: a menu opened takes the new places and texts of its file, on the same
 * widgets, or refuses them whole (REQ-EDIT-018, ADR-0595).
 */
final class PagesFollowTest
{
    /** The file: a page in a column and a page whose widgets have their bounds. */
    private static final String FILE = """
        {
          "format": "lionengine.pages",
          "version": 1,
          "pages": [
            {
              "id": "title",
              "column": {"x": 10, "y": 20, "width": 90, "height": 12, "spacing": 3},
              "widgets": [
                {"id": "play", "label": "PLAY", "button": {"page": "options"}},
                {"id": "quit", "label": "QUIT", "gapBefore": 4, "links": {"up": "play"}, "button": {}}
              ]
            },
            {
              "id": "options",
              "widgets": [
                {"id": "volume", "label": "VOLUME", "tooltip": "LOUD", "slider": {"min": 0, "max": 9},
                 "bounds": {"x": 5, "y": 6, "width": 140, "height": 14}},
                {"id": "back", "label": "BACK", "shortcut": "KEY_F1", "enabled": true, "button": {},
                 "bounds": {"x": 5, "y": 26, "width": 60, "height": 14}}
              ]
            },
            {"id": "empty"}
          ]
        }
        """;
    /** Id of the first page. */
    private static final String TITLE = "title";
    /** Id of the first widget. */
    private static final String PLAY = "play";
    /** Id of the slider. */
    private static final String VOLUME = "volume";

    /**
     * Reads a file.
     *
     * @param text Its text.
     * @return The definition.
     */
    private static PagesDefinition read(String text)
    {
        return PagesDefinition.read(new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), "menu.json"));
    }

    /** The font and the screen. */
    private final UiFixture ui = new UiFixture();
    /** The screen. */
    private final UiScreen screen = ui.createScreen();
    /** The pages. */
    private final Pages pages = read(FILE).create(screen, new PagesContent());

    /**
     * Creates the test.
     */
    PagesFollowTest()
    {
        super();
    }

    /**
     * Closes the screen.
     */
    @AfterEach
    void close()
    {
        screen.close();
        ui.close();
    }

    /**
     * Gives the pages the file with a text replaced.
     *
     * @param from The text.
     * @param to Its replacement.
     */
    private void follow(String from, String to)
    {
        assertTrue(FILE.contains(from), from);
        pages.follow(read(FILE.replace(from, to)));
    }

    /**
     * Checks the place of a widget.
     *
     * @param id The id of the widget.
     * @param place Its left edge, its top edge, its width and its height.
     */
    private void assertPlace(String id, Integer... place)
    {
        final Widget widget = pages.getWidget(id, Widget.class);
        assertEquals(List.of(place), List.of(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
    }

    /**
     * Tests the placing: a column moved carries its widgets, a space moves those after it, a column becomes a grid, and
     * bounds are those of the file; the page opened stays opened and the widgets are the same.
     */
    @Test
    void testPlaces()
    {
        final Page title = pages.getPage(TITLE);
        final Widget play = pages.getWidget(PLAY, Widget.class);
        screen.open(title);
        assertPlace("quit", 10, 39, 90, 12);

        follow("\"x\": 10, \"y\": 20, \"width\": 90", "\"x\": 11, \"y\": 22, \"width\": 80");
        assertPlace(PLAY, 11, 22, 80, 12);
        assertPlace("quit", 11, 41, 80, 12);
        follow("\"gapBefore\": 4", "\"gapBefore\": 9");
        assertPlace(PLAY, 10, 20, 90, 12);
        assertPlace("quit", 10, 44, 90, 12);
        follow("\"column\": {", "\"grid\": {\"columns\": 2, ");
        assertPlace("quit", 103, 20, 90, 12);
        follow("\"x\": 5, \"y\": 6, \"width\": 140", "\"x\": 50, \"y\": 60, \"width\": 141");
        assertPlace(VOLUME, 50, 60, 141, 14);

        assertSame(title, screen.getPage());
        assertSame(play, pages.getWidget(PLAY, Widget.class));
        assertSame(play, title.getWidgets().get(0));
    }

    /**
     * Tests the texts and the page: what the file changes is set, what it does not change is left as the game set it,
     * and the first state of a widget is not applied.
     */
    @Test
    void testTexts()
    {
        final Page title = pages.getPage(TITLE);
        final Widget volume = pages.getWidget(VOLUME, Widget.class);
        pages.getWidget(PLAY, Widget.class).setLabel("RESUME");

        follow("\"tooltip\": \"LOUD\"", "\"tooltip\": \"SOFT\"");
        assertEquals("SOFT", volume.getTooltip().toString());
        follow("\"label\": \"VOLUME\"", "\"label\": \"SOUND\"");
        assertEquals("SOUND", volume.getLabel().toString());
        assertEquals("LOUD", volume.getTooltip().toString());
        assertEquals("RESUME", pages.getWidget(PLAY, Widget.class).getLabel().toString());
        follow("\"id\": \"title\",",
               "\"id\": \"title\", \"axis\": \"horizontal\", \"wrap\": false, \"overlay\": true,"
                                  + " \"frame\": {\"x\": 1, \"y\": 2, \"width\": 30, \"height\": 40},");
        assertEquals(Page.Axis.HORIZONTAL, title.getAxis());
        assertFalse(title.isWrap());
        assertTrue(title.isOverlay());
        follow("\"enabled\": true", "\"enabled\": false");
        assertEquals(Page.Axis.VERTICAL, title.getAxis());
        assertTrue(pages.getWidget("back", Widget.class).isEnabled());
    }

    /**
     * Tests a content the pages cannot take: nothing changes, not even what could.
     *
     * @param from A text of the file.
     * @param to Its replacement.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|',
               quoteCharacter = '`',
               value =
               {
                   "\"id\": \"empty\"|\"id\": \"other\"", "\"id\": \"quit\"|\"id\": \"leave\"",
                   "\"slider\": {\"min\": 0|\"slider\": {\"min\": 1", "\"up\": \"play\"|\"down\": \"play\"",
                   "\"KEY_F1\"|\"KEY_F2\"", "{\"page\": \"options\"}|{}", "\"BACK\"|\"@menu.back\"",
                   "{\"id\": \"empty\"}|{\"id\": \"empty\", \"row\": {\"x\": 0, \"y\": 0, \"width\": 9, \"height\": 9}}",
                   "\"width\": 140|\"width\": 1"
               })
    void testRefused(String from, String to)
    {
        assertTrue(FILE.contains(from), from);
        final PagesDefinition definition = read(FILE.replace(from, to)
                                                    .replace("\"x\": 10", "\"x\": 15")
                                                    .replace("LOUD", "SOFT"));

        assertThrows(IllegalArgumentException.class, () -> pages.follow(definition));
        assertPlace(PLAY, 10, 20, 90, 12);
        assertPlace(VOLUME, 5, 6, 140, 14);
        assertEquals("LOUD", pages.getWidget(VOLUME, Widget.class).getTooltip().toString());
    }

    /**
     * Tests the argument.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> pages.follow(null));
    }
}
