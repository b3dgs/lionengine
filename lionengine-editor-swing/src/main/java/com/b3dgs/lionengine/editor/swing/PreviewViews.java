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
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.LevelThemePreview;
import com.b3dgs.lionengine.editor.view.ObjectPreview;
import com.b3dgs.lionengine.editor.view.ParticlePreview;
import com.b3dgs.lionengine.editor.view.SheetPreview;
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
     * Creates the view of a particle document, running its {@link ParticlePreview}.
     *
     * @param workspace The workspace.
     * @param file The file of the particle document, opened.
     * @param clock The clock of the loop of the view.
     * @return The view.
     * @throws IllegalArgumentException If the preview cannot be created (a definition that asks for a frame beyond the
     *             first); nothing is left open then.
     */
    static ViewPanel particles(Workspace workspace, File file, Clock clock)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        return new ViewPanel(registry,
                             backend -> new ParticlePreview(document, backend.getTextureStore(), width, height),
                             clock,
                             new Log());
    }

    /**
     * Creates the view of a sprite sheet document, running its {@link SheetPreview}, its image read from the resources
     * of the file ({@link Workspace#getResources(File)}).
     *
     * @param workspace The workspace.
     * @param file The file of the sheet document, opened.
     * @param clock The clock of the loop of the view.
     * @return The view.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the sheet, its image
     *             cannot be read or decoded), with the message of the refusal; nothing is left open then.
     */
    static ViewPanel sheet(Workspace workspace, File file, Clock clock)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final Resources resources = workspace.getResources(file);
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        return new ViewPanel(registry, backend ->
        {
            try
            {
                return new SheetPreview(document, resources, backend.getTextureStore(), width, height);
            }
            catch (final DefinitionException | ResourceException | ImageDecodingException exception)
            {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }, clock, new Log());
    }

    /**
     * Creates the view of an object document, running its {@link ObjectPreview} over the registry of the workspace
     * (its trait factories, the scale of the game, the sprite it gives for the file), the sheet of its sprite read from
     * the resources of the file ({@link Workspace#getResources(File)}).
     *
     * @param workspace The workspace.
     * @param file The file of the object document, opened.
     * @param clock The clock of the loop of the view.
     * @return The view.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the object), with the
     *             message of the refusal; nothing is left open then.
     */
    static ViewPanel object(Workspace workspace, File file, Clock clock)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final Resources resources = workspace.getResources(file);
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        return new ViewPanel(registry, backend ->
        {
            try
            {
                return new ObjectPreview(document, registry, resources, backend.getTextureStore(), width, height);
            }
            catch (final DefinitionException exception)
            {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }, clock, new Log());
    }

    /**
     * Creates the view of a level document, running its {@link LevelPreview} over the registry of the workspace (its
     * trait factories, the scale of the game, the schema of its level properties, the sprites of its objects), the
     * files the level names read from the resources of the file ({@link Workspace#getResources(File)}).
     *
     * @param workspace The workspace.
     * @param file The file of the level document, opened.
     * @param clock The clock of the loop of the view.
     * @return The view.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the level or a tileset file
     *             of its tile layers, a tileset file is missing), with the message of the refusal; nothing is left
     *             open then.
     */
    static ViewPanel level(Workspace workspace, File file, Clock clock)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final Resources resources = workspace.getResources(file);
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        return new ViewPanel(registry, backend ->
        {
            try
            {
                return new LevelPreview(document, registry, resources, backend.getTextureStore(), width, height);
            }
            catch (final DefinitionException | ResourceException exception)
            {
                throw new IllegalArgumentException(exception.getMessage(), exception);
            }
        }, clock, new Log());
    }

    /**
     * Creates the view of a theme document, running its {@link LevelThemePreview} over the registry of the workspace
     * (the schema of its level properties), the files the theme names read from the resources of the file
     * ({@link Workspace#getResources(File)}).
     *
     * @param workspace The workspace.
     * @param file The file of the theme document, opened.
     * @param clock The clock of the loop of the view.
     * @return The view.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the theme or a file it
     *             names, a file or an image is missing, the palette image cannot be decoded), with the message of the
     *             refusal; nothing is left open then.
     */
    static ViewPanel levelTheme(Workspace workspace, File file, Clock clock)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final Resources resources = workspace.getResources(file);
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        return new ViewPanel(registry, backend ->
        {
            try
            {
                return new LevelThemePreview(document, registry, resources, backend.getTextureStore(), width, height);
            }
            catch (final DefinitionException | ResourceException | ImageDecodingException
                         | UnsupportedOperationException exception)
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
