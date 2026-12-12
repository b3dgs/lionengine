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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.ObjectPreview;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The sprite of the tab of an object file (object-editors.md "The sprite", decision 8, ADR-0375): the one the launcher
 * gives for the file ({@link com.b3dgs.lionengine.editor.EditorRegistry#getObjectSprite(ResourceKey)}), else the one
 * chosen in the tab, a sprite sheet file of the project under the resource folder of the object file and one of its
 * animations, kept in the editor's state ({@link EditorState#getObjectSprite(File)}), never in the project.
 *
 * <p>
 * The sheet of the sprite is read from its open document when it is open in the workspace, else from its file, so that
 * a change of the sheet is seen in the object tab too ({@link #follow(File, EditDocument)}). A sprite given by the
 * launcher is not chosen in the tab. Thread: the Swing event thread.
 * </p>
 */
final class SpriteChoice
{
    /** The value of the choice of no sprite: never a key of a sheet file, which ends with {@code .json}. */
    static final String NONE = "None";
    /** The question of the sheet of the sprite. */
    static final String SHEET = "Sheet of the sprite";
    /** The question of the animation of the sprite, before the key of the sheet. */
    static final String ANIMATION = "Animation of ";
    /** The text before the message of a sheet whose animations cannot be read. */
    static final String UNREADABLE = "Sheet not read: ";
    /** The text of a sheet without animation, before its key. */
    static final String NO_ANIMATION = "No animation in ";
    /** The member of the animations of a sheet file. */
    private static final String ANIMATIONS = "animations";
    /** The separator of the segments of a key. */
    private static final char SLASH = '/';

    /**
     * Returns a file as the workspace names it.
     *
     * @param file The file.
     * @return The file, absolute and normalized.
     */
    private static File normalize(File file)
    {
        return file.getAbsoluteFile().toPath().normalize().toFile();
    }

    /**
     * Returns the folder of the resources a data file is read with, from its key in them.
     *
     * @param file The data file, absolute and normalized.
     * @param key The key of the file in the resources of its folder.
     * @return The folder: the file without the segments of its key.
     */
    private static File getFolder(File file, ResourceKey key)
    {
        File folder = file;
        final String path = key.path();
        for (int i = 0; i < path.length(); i++)
        {
            if (path.charAt(i) == SLASH)
            {
                folder = folder.getParentFile();
            }
        }
        return folder.getParentFile();
    }

    /** The workspace. */
    private final Workspace workspace;
    /** The object file. */
    private final File file;
    /** The preview of the object. */
    private final ObjectPreview preview;
    /** The editor's state, which keeps the sprite chosen. */
    private final EditorState state;
    /** The questions of the choice. */
    private final InspectorDialogs dialogs;
    /** The folder of the resources of the object file, under which its sheets are chosen. */
    private final File folder;
    /** {@code true} when the launcher gives the sprite of the file. */
    private final boolean given;
    /** The sprite asked, {@code null} if none. */
    private ObjectSprite sprite;
    /** The refusal of the last choice before any load, {@code null} if none. */
    private String refusal;

    /**
     * Creates the sprite of an object tab: the one the launcher gives, else the one kept in the editor's state.
     *
     * @param workspace The workspace (never {@code null}).
     * @param file The object file, opened (never {@code null}).
     * @param preview The preview of the object (never {@code null}).
     * @param state The editor's state (never {@code null}).
     * @param dialogs The questions of the choice (never {@code null}).
     * @throws IllegalArgumentException If the object file is not opened.
     */
    SpriteChoice(Workspace workspace, File file, ObjectPreview preview, EditorState state, InspectorDialogs dialogs)
    {
        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalArgumentException("Not opened: " + file);
        }
        super();
        this.workspace = workspace;
        this.file = normalize(file);
        this.preview = preview;
        this.state = state;
        this.dialogs = dialogs;
        final ResourceKey key = document.getKey();
        folder = getFolder(this.file, key);
        final ObjectSprite launcher = workspace.getRegistry().getObjectSprite(key);
        given = launcher != null;
        sprite = given ? launcher : state.getObjectSprite(this.file);
    }

    /**
     * Gives the preview the sprite at the opening of the tab: the one chosen, or the one the launcher gives read from
     * the open document of its sheet (the preview loaded it from the file).
     *
     * @return {@code true} if the sprite is drawn, or none is asked.
     */
    boolean restore()
    {
        final EditDocument sheet = getSheetDocument(sprite);
        boolean loaded = true;
        if (sprite != null && (!given || sheet != null))
        {
            loaded = preview.setSprite(sprite, sheet);
        }
        return loaded;
    }

    /**
     * Asks the sheet of the sprite among the sheet files of the project under the resource folder of the object file,
     * or {@link #NONE}, then one of its animations, and gives the preview the sprite, kept in the editor's state once
     * drawn; nothing when cancelled or when the launcher gives the sprite.
     *
     * @return {@code true} if the sprite chosen is drawn (or none, when {@link #NONE} is chosen).
     */
    boolean choose()
    {
        boolean chosen = false;
        if (!given)
        {
            refusal = null;
            final List<String> sheets = getSheets();
            sheets.add(0, NONE);
            final String key = dialogs.choose(SHEET, sheets);
            if (NONE.equals(key))
            {
                chosen = set(null);
            }
            else if (key != null)
            {
                chosen = chooseAnimation(key);
            }
        }
        return chosen;
    }

    /**
     * Follows a change of a file of the workspace: when it is the sheet of the sprite, the sprite is read again from
     * its document, or from its file when it is closed.
     *
     * @param changed The file changed, saved, opened again or closed.
     * @param document Its document, {@code null} once closed.
     * @return {@code true} if the file is the sheet of the sprite.
     */
    boolean follow(File changed, EditDocument document)
    {
        final boolean sheet = sprite != null && getSheetFile(sprite).equals(normalize(changed));
        if (sheet)
        {
            final boolean same = document != null && sprite.sheet().equals(document.getKey());
            preview.setSprite(sprite, same ? document : null);
        }
        return sheet;
    }

    /**
     * Tells whether the launcher gives the sprite.
     *
     * @return {@code true} if given: the tab offers no choice.
     */
    boolean isGiven()
    {
        return given;
    }

    /**
     * Returns the sprite asked.
     *
     * @return The sprite given or chosen, {@code null} if none.
     */
    ObjectSprite getSprite()
    {
        return sprite;
    }

    /**
     * Returns the sheet files the sprite may be chosen from.
     *
     * @return Their keys in the resources of the object file, the sheet files of the project without problem under
     *         the resource folder of the object file, in the order of the workspace; a new list.
     */
    List<String> getSheets()
    {
        final Path root = folder.toPath();
        final List<String> sheets = new ArrayList<>();
        for (final ProjectFile data : workspace.getFiles())
        {
            final Path path = data.file().toPath();
            if (SheetLoader.FORMAT.equals(data.format()) && !data.hasProblem() && path.startsWith(root))
            {
                sheets.add(root.relativize(path).toString().replace(File.separatorChar, SLASH));
            }
        }
        return sheets;
    }

    /**
     * Returns the refusal of the sprite.
     *
     * @return The message of the last choice refused, else of the last sprite the preview could not load,
     *         {@code null} if none.
     */
    String getRefusal()
    {
        return refusal != null ? refusal : preview.getSpriteRefusal();
    }

    /**
     * Asks an animation of a sheet, then gives the preview the sprite.
     *
     * @param key The key of the sheet file.
     * @return {@code true} if the sprite is drawn.
     */
    private boolean chooseAnimation(String key)
    {
        final List<String> animations = getAnimations(key);
        boolean chosen = false;
        if (animations.isEmpty())
        {
            if (refusal == null)
            {
                refusal = NO_ANIMATION + key;
            }
        }
        else
        {
            final String animation = dialogs.choose(ANIMATION + key, animations);
            if (animation != null)
            {
                chosen = set(new ObjectSprite(new ResourceKey(key), animation));
            }
        }
        return chosen;
    }

    /**
     * Gives the preview a sprite, kept in the editor's state once drawn.
     *
     * @param next The sprite, {@code null} for none.
     * @return {@code true} if drawn.
     */
    private boolean set(ObjectSprite next)
    {
        final boolean loaded = preview.setSprite(next, getSheetDocument(next));
        if (loaded)
        {
            sprite = next;
            state.setObjectSprite(file, next);
        }
        return loaded;
    }

    /**
     * Returns the names of the animations of a sheet file, from its open document, else from its file.
     *
     * @param key The key of the sheet file.
     * @return The names, in the order of the file; empty, the refusal kept, if the file cannot be read.
     */
    private List<String> getAnimations(String key)
    {
        final File sheet = normalize(new File(folder, key));
        final EditDocument document = workspace.getDocument(sheet);
        final List<String> names = new ArrayList<>();
        try
        {
            final JsonObject root = document != null ? document.getRoot()
                                                     : new JsonReader().read(Files.readAllBytes(sheet.toPath()), key)
                                                                       .asObject();
            final JsonValue animations = root.get(ANIMATIONS);
            if (animations != null && animations.getKind() == JsonValue.Kind.OBJECT)
            {
                final JsonObject map = animations.asObject();
                for (int i = 0; i < map.size(); i++)
                {
                    names.add(map.getKey(i));
                }
            }
        }
        catch (final IOException | DefinitionException exception)
        {
            refuse(exception);
        }
        return names;
    }

    /**
     * Keeps the refusal of a sheet that cannot be read.
     *
     * @param unreadable The error of the reading.
     */
    private void refuse(Exception unreadable)
    {
        refusal = UNREADABLE + unreadable.getMessage();
    }

    /**
     * Returns the file of the sheet of a sprite.
     *
     * @param value The sprite.
     * @return The file under the resource folder of the object file, absolute and normalized.
     */
    private File getSheetFile(ObjectSprite value)
    {
        return normalize(new File(folder, value.sheet().path()));
    }

    /**
     * Returns the open document of the sheet of a sprite.
     *
     * @param value The sprite, {@code null} for none.
     * @return The document of its sheet file when it is open with the key of the sprite, else {@code null}.
     */
    private EditDocument getSheetDocument(ObjectSprite value)
    {
        EditDocument document = null;
        if (value != null)
        {
            final EditDocument open = workspace.getDocument(getSheetFile(value));
            if (open != null && SheetLoader.FORMAT.equals(open.getFormat()) && value.sheet().equals(open.getKey()))
            {
                document = open;
            }
        }
        return document;
    }
}
