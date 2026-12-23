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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PreviewFactory;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The view a game registers for a format of its own (ADR-0480), created again at each change of its document
 * ({@link #reload(EditDocument)}): a change the view refuses leaves the last one shown, with the refusal. Thread: the
 * one that drives the view.
 *
 * @since 11.0.0
 */
public final class GamePreview implements ViewScene
{
    /** The registry of the editor. */
    private final EditorRegistry registry;
    /** The resources of the file. */
    private final Resources resources;
    /** The texture store. */
    private final TextureStore textures;
    /** The logical frame width, in pixels. */
    private final int width;
    /** The logical frame height, in pixels. */
    private final int height;
    /** The view shown. */
    private ViewScene scene;
    /** Why the last change is not shown, {@code null} if it is. */
    private String refusal;

    /**
     * Creates the view of a document.
     *
     * @param document The document, of a format with a view registered (never {@code null}).
     * @param registry The registry of the editor (never {@code null}).
     * @param resources The resources its file is read with, which give the other files as they are at each reading
     *            (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If the format has no view registered, or the view refuses the document or gives
     *             no scene.
     * @throws DefinitionException If the document or a file it names is refused.
     * @throws ResourceException If a file it names cannot be read.
     * @throws ImageDecodingException If an image it names cannot be decoded.
     */
    public GamePreview(EditDocument document,
                       EditorRegistry registry,
                       Resources resources,
                       TextureStore textures,
                       int width,
                       int height)
    {
        super();

        this.registry = registry;
        this.resources = resources;
        this.textures = textures;
        this.width = width;
        this.height = height;
        scene = create(document);
    }

    /**
     * Creates the view again for the document as it is now, the last one closed.
     *
     * @param document The document of the same format (never {@code null}).
     * @return {@code true} if the view follows the document, {@code false} if it was refused: the last view is kept.
     */
    public boolean reload(EditDocument document)
    {
        try
        {
            final ViewScene created = create(document);
            scene.close();
            scene = created;
            refusal = null;
        }
        catch (final DefinitionException
                     | ResourceException
                     | ImageDecodingException
                     | IllegalArgumentException exception)
        {
            refusal = Problem.describe(exception);
        }
        return refusal == null;
    }

    /**
     * Returns why the last change is not shown.
     *
     * @return The refusal, {@code null} if the view follows its document.
     */
    public String getRefusal()
    {
        return refusal;
    }

    /**
     * Returns the view of the game.
     *
     * @return The scene its factory created last.
     */
    public ViewScene getScene()
    {
        return scene;
    }

    @Override
    public void update(double stepSeconds)
    {
        scene.update(stepSeconds);
    }

    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        scene.render(buffer, alpha);
    }

    @Override
    public void close()
    {
        scene.close();
    }

    /**
     * Creates the view of the game.
     *
     * @param document The document.
     * @return The scene.
     * @throws IllegalArgumentException If the format has no view registered, or the factory gives no scene.
     */
    private ViewScene create(EditDocument document)
    {
        final PreviewFactory factory = registry.getPreview(document.getFormat());
        final ViewScene created = factory == null
                                                  ? null
                                                  : factory.create(document,
                                                                   registry,
                                                                   resources,
                                                                   textures,
                                                                   width,
                                                                   height);
        if (created == null)
        {
            throw new IllegalArgumentException("No view of the format " + document.getFormat());
        }
        return created;
    }
}
