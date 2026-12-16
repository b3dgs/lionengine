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

import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The views of the pictures of {@link ViewPictures}, those the window shows for each format: {@link LevelPreview},
 * {@link ObjectPreview}, {@link SheetPreview}, {@link ParticlePreview} (editor-agents.md decision 1, ADR-0414).
 */
final class PictureScenes
{
    /**
     * Creates the view of a document, as the window does.
     *
     * @param backend The backend.
     * @param document The document.
     * @param registry The registry.
     * @param resources The resources.
     * @param width The width.
     * @param height The height.
     * @return The view.
     * @throws IllegalArgumentException If the format has no view.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader of the format refuses the document.
     */
    static ViewScene create(RenderBackend backend,
                                    EditDocument document,
                                    EditorRegistry registry,
                                    Resources resources,
                                    int width,
                                    int height)
    {
        final ViewScene scene;
        final String format = document.getFormat();
        if (LevelReader.FORMAT.equals(format))
        {
            scene = new LevelPreview(document, registry, resources, backend.getTextureStore(), width, height);
        }
        else if (ObjectDefinition.FORMAT.equals(format))
        {
            scene = new ObjectPreview(document, registry, resources, backend.getTextureStore(), width, height);
        }
        else if (SheetLoader.FORMAT.equals(format))
        {
            scene = new SheetPreview(document, resources, backend.getTextureStore(), width, height);
        }
        else if (ParticleLoader.FORMAT.equals(format))
        {
            scene = new ParticlePreview(document, backend.getTextureStore(), width, height);
        }
        else
        {
            throw new IllegalArgumentException("No view of the format " + format);
        }
        return scene;
    }

    /**
     * Private constructor.
     */
    private PictureScenes()
    {
        throw new UnsupportedOperationException();
    }
}
