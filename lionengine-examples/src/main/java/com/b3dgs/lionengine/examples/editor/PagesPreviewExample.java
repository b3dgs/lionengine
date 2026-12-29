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
package com.b3dgs.lionengine.examples.editor;

import java.io.File;
import java.io.IOException;
import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.PagesPreview;
import com.b3dgs.lionengine.editor.view.page.PageArea;
import com.b3dgs.lionengine.editor.view.page.PageEdits;
import com.b3dgs.lionengine.editor.view.page.PageHandle;
import com.b3dgs.lionengine.editor.view.page.PageWidgetKind;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The page editor without a window (desktop-editor.md, "The page editor", REQ-EDIT-006, REQ-UI-010, ADR-0594): a game
 * gives the editor its theme and its strings, a widget of its page file is dragged on a grid as the tab does, and a
 * button is added under the others. The file on the disk is not written: saving is the user's choice.
 *
 * @since 11.0.0
 */
public final class PagesPreviewExample
{
    /** Path of the page file in the project folder. */
    public static final String MENU = "pages/menu.json";
    /** The key of the font of the game. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** The key of the strings of the game. */
    private static final ResourceKey STRINGS = new ResourceKey("pages/strings-en.json");
    /** The widget dragged, the first button of the title. */
    private static final int DRAGGED = 1;
    /** The move of the pointer, in pixels. */
    private static final double MOVE = 21.0;
    /** The step of the grid, in pixels. */
    private static final int GRID = 8;

    /**
     * Private constructor.
     */
    private PagesPreviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the page file of a project, moves a widget, adds a button and draws the page.
     *
     * @param folder The project folder, the resource root of the page file, its strings and its font.
     * @param textures The texture store of the view.
     * @param commands The commands the page is drawn in, whose size is the logical frame.
     * @return The rectangles of the widgets of the title, the button added last.
     * @throws IOException If the page file cannot be read.
     */
    public static List<PageArea> run(File folder, TextureStore textures, CommandBuffer commands) throws IOException
    {
        // #region pages-registry
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.getPages().setStrings(STRINGS);
        registry.getPages().setTheme((sheets, files) -> new UiTheme(new FontLoader(files).load(sheets, FONT)));
        // #endregion pages-registry
        final Workspace workspace = new Workspace(registry, List.of(folder));
        final File file = folder.toPath().resolve(MENU).toFile();
        final EditDocument document = workspace.open(file);
        final PagesPreview preview = new PagesPreview(document,
                                                      registry,
                                                      workspace.getLiveResources(file),
                                                      textures,
                                                      commands.getLogicalWidth(),
                                                      commands.getLogicalHeight());

        final PageArea start = PageArea.of(preview.getWidgets().get(DRAGGED));
        final PageArea end = start.drag(PageHandle.BODY, MOVE, 0.0, GRID);
        workspace.apply(file, PageEdits.of(document, 0).place(DRAGGED, start, end));
        preview.reload(document);

        final PageArea free = PageArea.after(preview.getWidgets().stream().map(PageArea::of).toList(),
                                             commands.getLogicalWidth(),
                                             commands.getLogicalHeight());
        workspace.apply(file, PageEdits.of(document, 0).add(PageWidgetKind.BUTTON, free));
        preview.reload(document);

        preview.render(commands, 0.0);
        final List<PageArea> areas = preview.getWidgets().stream().map(PageArea::of).toList();
        preview.close();
        return areas;
    }
}
