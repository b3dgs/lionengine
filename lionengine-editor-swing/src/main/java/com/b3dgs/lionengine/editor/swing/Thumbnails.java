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

import java.awt.EventQueue;
import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.FileIcon;
import com.b3dgs.lionengine.editor.FileIconFinder;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The pictures of the data files of a project (ADR-0630): that of a sprite sheet, of an object file by its sprite, of
 * a file of a game by the finder of its format ({@link com.b3dgs.lionengine.editor.FormatData#setIcon}). Each is read
 * once, from the disk, on a thread of its own, the first time it is asked; the icon of the kind stands for it
 * meanwhile, and always when it cannot be read.
 *
 * <p>
 * Used on the Swing event thread.
 * </p>
 */
final class Thumbnails
{
    /** Tells at the level of debugging why a picture is not shown: the problems of the project tell it to the user. */
    private static final Log LOG = new Log();
    /** The side of a picture in a tree or a list, in pixels at scale 1. */
    static final int SMALL = 16;
    /** The side of a picture in a palette, in pixels at scale 1. */
    static final int LARGE = 32;

    /** The thread of the pictures. */
    private static final Executor THREAD = Executors.newSingleThreadExecutor(task ->
    {
        final Thread thread = new Thread(task, "editor-thumbnails");
        thread.setDaemon(true);
        return thread;
    });

    /** The pictures read, by file; {@code null} for a file that has none. */
    private final Map<Object, PictureIcon> pictures = new HashMap<>();
    /** What was asked. */
    private final Set<Object> asked = new HashSet<>();
    /** The editor's state, which keeps the sprites chosen for the object files. */
    private final EditorState state;
    /** Runs the readings. */
    private Executor executor = THREAD;
    /** Told when a picture is read. */
    private Runnable listener = () ->
    {
        // Nothing to repaint before a panel shows a picture
    };

    /**
     * Creates the pictures.
     *
     * @param state The editor's state.
     */
    Thumbnails(EditorState state)
    {
        super();
        this.state = state;
    }

    /**
     * Sets what runs the readings, in place of the thread of the pictures.
     *
     * @param executor The executor.
     */
    void setExecutor(Executor executor)
    {
        this.executor = executor;
    }

    /**
     * Sets what is told when a picture is read, on the Swing event thread.
     *
     * @param listener The listener.
     */
    void setListener(Runnable listener)
    {
        this.listener = listener;
    }

    /**
     * Forgets the pictures: the project or a file of the disk changed.
     */
    void clear()
    {
        pictures.clear();
        asked.clear();
    }

    /**
     * Returns the picture of a data file.
     *
     * @param workspace The workspace.
     * @param file The data file.
     * @return The picture, {@code null} when there is none or it is not read yet.
     */
    PictureIcon get(Workspace workspace, ProjectFile file)
    {
        final File key = file.file();
        if (!file.hasProblem() && file.hasFormat() && asked.add(key))
        {
            final FileIconFinder finder = workspace.getRegistry().getFormatData().getIcon(file.format());
            final FileIcon known = getKnown(workspace, file);
            final Resources resources = workspace.getResources(key);
            if (known != null)
            {
                read(key, resources, () -> known);
            }
            else if (finder != null)
            {
                final ResourceKey data = workspace.getKey(key);
                read(key, resources, () -> find(finder, resources, data));
            }
        }
        return pictures.get(key);
    }

    /**
     * Returns the picture of a sprite of the game.
     *
     * @param resources The resources of the game.
     * @param sprite The sprite, {@code null} for none.
     * @return The picture, {@code null} when there is none or it is not read yet.
     */
    PictureIcon get(Resources resources, ObjectSprite sprite)
    {
        if (sprite != null && asked.add(sprite))
        {
            read(sprite, resources, () -> FileIcon.of(sprite));
        }
        return sprite == null ? null : pictures.get(sprite);
    }

    /**
     * Returns the icon of a file whose picture is known without reading the file.
     *
     * @param workspace The workspace.
     * @param file The data file.
     * @return The icon of a sheet or of the sprite of an object, {@code null} otherwise.
     */
    private FileIcon getKnown(Workspace workspace, ProjectFile file)
    {
        FileIcon icon = null;
        if (SheetLoader.FORMAT.equals(file.format()))
        {
            icon = FileIcon.of(workspace.getKey(file.file()));
        }
        else if (ObjectDefinition.FORMAT.equals(file.format()))
        {
            final EditorRegistry registry = workspace.getRegistry();
            final ObjectSprite given = registry.getObjectSprite(workspace.getKey(file.file()));
            final ObjectSprite sprite = given == null ? state.getObjectSprite(file.file()) : given;
            icon = sprite == null ? null : FileIcon.of(sprite);
        }
        return icon;
    }

    /**
     * Reads a picture on the thread of the pictures.
     *
     * @param key What the picture is of.
     * @param resources The resources.
     * @param icon Gives the icon, {@code null} for none.
     */
    private void read(Object key, Resources resources, Supplier<FileIcon> icon)
    {
        executor.execute(() ->
        {
            final PictureIcon picture = read(resources, icon);
            if (picture != null)
            {
                EventQueue.invokeLater(() ->
                {
                    pictures.put(key, picture);
                    listener.run();
                });
            }
        });
    }

    /**
     * Reads a picture.
     *
     * @param resources The resources.
     * @param icon Gives the icon, {@code null} for none.
     * @return The picture, {@code null} when it cannot be read: the problems of the project tell why.
     */
    private static PictureIcon read(Resources resources, Supplier<FileIcon> icon)
    {
        PictureIcon picture = null;
        try
        {
            final FileIcon found = icon.get();
            if (found != null)
            {
                final PenSheet sheet = PenSheet.read(resources, found.sheet());
                final int cell = IconCells.find(sheet.getSheet(), found);
                picture = cell < 0 ? null : PictureIcon.of(sheet.getPicture(cell), SMALL);
            }
        }
        catch (final DefinitionException
                     | ResourceException
                     | ImageDecodingException
                     | IllegalArgumentException exception)
        {
            LOG.log(LogLevel.DEBUG, "No picture: ", exception);
            picture = null;
        }
        return picture;
    }

    /**
     * Finds the icon of a file of a game.
     *
     * @param finder The finder of its format.
     * @param resources The resources of the file.
     * @param key The key of the file in them.
     * @return The icon, {@code null} for none.
     */
    private static FileIcon find(FileIconFinder finder, Resources resources, ResourceKey key)
    {
        return finder.find(resources.readJson(key, new JsonReader()));
    }
}
