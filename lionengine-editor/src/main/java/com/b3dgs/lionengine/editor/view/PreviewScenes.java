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

import java.util.Map;

import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PreviewFactory;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The one table of the views of the engine by format (ADR-0469): a level by {@link LevelPreview}, an object definition
 * by {@link ObjectPreview}, a sprite sheet by {@link SheetPreview}, a particle file by {@link ParticlePreview}, a theme
 * by {@link LevelThemePreview} and a file of interface pages by {@link PagesPreview}. The tabs of the window, the
 * command {@code render} and the agent server create their views here, so a format shown by one is shown by all. A
 * format of a game has the view it registered ({@link EditorRegistry#addPreview}, ADR-0480), through a
 * {@link GamePreview}.
 *
 * @since 11.0.0
 */
public final class PreviewScenes
{
    /** The view of each format. */
    private static final Map<String, PreviewFactory> FACTORIES = createFactories();

    /**
     * Creates the table.
     *
     * @return The factory of the view of each format.
     */
    private static Map<String, PreviewFactory> createFactories()
    {
        final PreviewFactory sheet = (document, registry, resources, textures, width, height) ->
                new SheetPreview(document, resources, textures, width, height);
        final PreviewFactory particles = (document, registry, resources, textures, width, height) ->
                new ParticlePreview(document, textures, width, height);
        return Map.of(LevelReader.FORMAT,
                      LevelPreview::new,
                      ObjectDefinition.FORMAT,
                      ObjectPreview::new,
                      SheetLoader.FORMAT,
                      sheet,
                      ParticleLoader.FORMAT,
                      particles,
                      ThemeLoader.FORMAT,
                      LevelThemePreview::new,
                      PagesDefinition.FORMAT,
                      PagesPreview::new);
    }

    /**
     * Tells whether a format has a view, of the engine or of the game.
     *
     * @param registry The registry of the editor (never {@code null}).
     * @param format The format, {@code null} for none.
     * @return {@code true} if {@link #create} creates its view.
     */
    public static boolean has(EditorRegistry registry, String format)
    {
        return format != null && (FACTORIES.containsKey(format) || registry.getPreview(format) != null);
    }

    /**
     * Creates the view of a document.
     *
     * @param document The document (never {@code null}).
     * @param registry The registry of the editor (never {@code null}).
     * @param resources The resources its file is read with (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @return The view, closed by the caller.
     * @throws IllegalArgumentException If an argument is invalid, the format has no view, or the view needs what the
     *             render backend does not support.
     * @throws com.b3dgs.lionengine.DefinitionException If the document or a file it names is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file it names cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image it names cannot be decoded.
     */
    public static ViewScene create(EditDocument document,
                                   EditorRegistry registry,
                                   Resources resources,
                                   TextureStore textures,
                                   int width,
                                   int height)
    {
        final PreviewFactory factory = document == null ? null : getFactory(registry, document.getFormat());
        if (factory == null)
        {
            throw new IllegalArgumentException("No view of the format "
                                               + (document == null ? null : document.getFormat()));
        }
        try
        {
            return factory.create(document, registry, resources, textures, width, height);
        }
        catch (final UnsupportedOperationException exception)
        {
            throw new IllegalArgumentException(exception.getMessage(), exception);
        }
    }

    /**
     * Returns the factory of the view of a format.
     *
     * @param registry The registry of the editor, {@code null} for the engine alone.
     * @param format The format.
     * @return The factory, {@code null} if the format has no view.
     */
    private static PreviewFactory getFactory(EditorRegistry registry, String format)
    {
        PreviewFactory factory = FACTORIES.get(format);
        if (factory == null && registry != null && registry.getPreview(format) != null)
        {
            factory = GamePreview::new;
        }
        return factory;
    }

    /**
     * Private constructor.
     */
    private PreviewScenes()
    {
        throw new UnsupportedOperationException();
    }
}
