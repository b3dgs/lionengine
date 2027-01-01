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

import java.util.HashMap;
import java.util.Map;

import javax.swing.Icon;

import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.LevelObject;

/**
 * The pictures of the definitions a level may place (ADR-0630): the sprite of an object file, or the one the game gives
 * to the id of an object kind; the icon of the objects without one.
 */
final class DefinitionPictures
{
    /** The side of a picture, in pixels at scale 1. */
    static final int SIZE = 40;

    /**
     * Shows the pictures of the definitions in their palette.
     *
     * @param palette The palette.
     * @param workspace The workspace.
     * @param state The state of the editor.
     */
    static void show(DefinitionPalette palette, Workspace workspace, EditorState state)
    {
        final Thumbnails thumbnails = new Thumbnails(state);
        thumbnails.setListener(palette.getList()::repaint);
        palette.setPictures(new DefinitionPictures(workspace, thumbnails)::get);
    }

    /** The workspace. */
    private final Workspace workspace;
    /** The pictures of the files. */
    private final Thumbnails thumbnails;
    /** The object files, by key; filled at the first picture. */
    private final Map<String, ProjectFile> files = new HashMap<>();

    /**
     * Creates the pictures.
     *
     * @param workspace The workspace.
     * @param thumbnails The pictures of the files.
     */
    DefinitionPictures(Workspace workspace, Thumbnails thumbnails)
    {
        super();
        this.workspace = workspace;
        this.thumbnails = thumbnails;
    }

    /**
     * Returns the picture of a definition.
     *
     * @param definition The definition.
     * @return Its picture, the icon of the objects when there is none or it is not read yet.
     */
    Icon get(LevelObject definition)
    {
        final PictureIcon picture;
        if (definition.file() == null)
        {
            picture = getKind(definition.id());
        }
        else
        {
            if (files.isEmpty())
            {
                list();
            }
            final ProjectFile file = files.get(definition.file().path());
            picture = file == null ? null : thumbnails.get(workspace, file);
        }
        return picture == null ? EditorIcon.OBJECT : picture.resize(SIZE);
    }

    /**
     * Returns the picture of an object kind.
     *
     * @param id The registry id.
     * @return Its picture, {@code null} for none.
     */
    private PictureIcon getKind(String id)
    {
        final var sprite = workspace.getRegistry().getLevels().getSprite(id);
        final var folders = workspace.getFiles();
        return sprite == null || folders.isEmpty()
                ? null
                : thumbnails.get(workspace.getResources(folders.get(0).file()), sprite);
    }

    /**
     * Lists the object files of the project.
     */
    private void list()
    {
        for (final ProjectFile file : workspace.getFiles())
        {
            if (ObjectDefinition.FORMAT.equals(file.format()))
            {
                files.put(workspace.getKey(file.file()).path(), file);
            }
        }
    }
}
