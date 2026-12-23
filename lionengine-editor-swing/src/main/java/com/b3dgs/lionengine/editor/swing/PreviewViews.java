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

import java.io.File;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.PreviewScenes;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The views of the tabs with a preview (ADR-0366, ADR-0374, ADR-0375, ADR-0389, ADR-0441): a {@link ViewPanel} of the
 * logical frame size of the registry of the workspace, whose scene is the preview of an opened document, started on a
 * clock. Thread: the Swing event thread, which creates the scene (the owner of its image cache, ADR-0055).
 */
final class PreviewViews
{
    /**
     * Creates the view of an opened document, running the preview of its format.
     *
     * @param workspace The workspace.
     * @param file The file of the document, opened, of a format with a view.
     * @param clock The clock of the loop of the view.
     * @return The view.
     * @throws IllegalArgumentException If the preview cannot be created (a file the document names that is missing or
     *             refused, an image that cannot be decoded, a format without a view); nothing is left open then.
     */
    static ViewPanel open(Workspace workspace, File file, Clock clock)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final Resources resources = workspace.getLiveResources(file);
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        return new ViewPanel(registry, backend ->
        {
            try
            {
                return PreviewScenes.create(document, registry, resources, backend.getTextureStore(), width, height);
            }
            catch (final DefinitionException | ResourceException | ImageDecodingException exception)
            {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }, clock, new Log());
    }

    /**
     * Private constructor.
     */
    private PreviewViews()
    {
        throw new UnsupportedOperationException();
    }
}
