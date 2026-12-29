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

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * A page file for the tests: a free page, a page in a column and a page in a grid.
 */
public final class PagesFile
{
    /** The key of the file. */
    public static final ResourceKey KEY = new ResourceKey("menu.json");
    /** The text of the file. */
    public static final String TEXT = """
        {
          "format": "lionengine.pages",
          "version": 1,
          "pages": [
            {
              "id": "title",
              "widgets": [
                {
                  "id": "play",
                  "label": "PLAY",
                  "bounds": {"x": 20, "y": 30, "width": 80, "height": 12},
                  "links": {"down": "quit"},
                  "button": {}
                },
                {
                  "id": "quit",
                  "label": "@menu.quit",
                  "bounds": {"x": 20, "y": 50, "width": 90, "height": 14},
                  "links": {"up": "play", "down": "play"},
                  "button": {"page": "options"}
                }
              ]
            },
            {
              "id": "options",
              "column": {"x": 10, "y": 20, "width": 100, "height": 12, "spacing": 2},
              "widgets": [
                {"id": "sound", "label": "SOUND", "toggle": {"off": "OFF", "on": "ON"}},
                {"id": "saves", "list": {"rowHeight": 12}},
                {"id": "map", "label": "MAP", "custom": {}}
              ]
            },
            {
              "id": "cells",
              "grid": {"x": 0, "y": 0, "columns": 3, "width": 20, "height": 20},
              "widgets": []
            }
          ]
        }
        """;

    /**
     * Opens the document of the file.
     *
     * @return The document.
     */
    public static EditDocument open()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        return EditDocument.open(TEXT.getBytes(StandardCharsets.UTF_8),
                                 KEY,
                                 registry.getEditFormat(PagesDefinition.FORMAT),
                                 new Resources(new StreamProvider()));
    }

    /**
     * Private constructor.
     */
    private PagesFile()
    {
        throw new UnsupportedOperationException();
    }
}
