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
package com.b3dgs.lionengine.edit.live;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The inspector of the in-game editor: the page of the file of the selection, built from the schemas, its widgets
 * following the document and posting each change (ADR-0335 decision 3, ADR-0354).
 *
 * <p>
 * Its screen holds an empty base page, under the page of the file shown. The pages of a file are built the first
 * time the file is shown ({@link PageBuilder}), kept for the next times. The widgets follow the document at each new
 * revision. Each change of a widget posts a group of one operation at once; the changes of one widget during one
 * gesture (from the press of the pointer or of a direction to the step where nothing is held) are posted to merge into
 * one undo step. After a refusal the widgets show the document again. The level of the game, in the level mode, shows
 * the page of the {@link LevelMode} instead of the page of its file (ADR-0385). Runtime thread only.
 * </p>
 */
final class Inspector implements UiListener
{
    /** The editor. */
    private final LiveEditor editor;
    /** The screen of the pages. */
    private final UiScreen screen;
    /** The builder of the pages of the files. */
    private final PageBuilder builder;
    /** The level mode, which builds the page of the level. */
    private final LevelMode level;
    /** The page mode, whose selection shows no page of the inspector. */
    private final PageMode pages;
    /** The empty page under the page of the file. */
    private final Page base;
    /** The pages of the files built, by key. */
    private final Map<ResourceKey, FilePage> files = new HashMap<>();
    /** The directions held at the last update. */
    private final boolean[] held = new boolean[LiveInterface.DIRECTIONS.size()];
    /** The file shown, {@code null} if none. */
    private FilePage shown;
    /** The widget changed in the current gesture, {@code null} if none. */
    private Widget gesture;
    /** The refusals of the editor seen. */
    private int refusals;

    /**
     * Creates the inspector and opens its base page.
     *
     * @param editor The editor.
     * @param screen The screen of the pages, the inspector's own.
     * @param objects What the game exposes: the registry of its traits and its pages.
     * @param layout The places of the interface.
     * @param level The level mode.
     */
    Inspector(LiveEditor editor, UiScreen screen, LiveObjects objects, LiveLayout layout, LevelMode level)
    {
        this.editor = editor;
        this.screen = screen;
        this.level = level;
        builder = new PageBuilder(editor, screen, objects.getTraits(), layout);
        pages = new PageMode(editor, objects, layout);
        refusals = editor.getRefusalCount();
        base = new Page(screen);
        screen.open(base);
    }

    /**
     * Shows the page of a file, or nothing.
     *
     * @param key The key of the file, {@code null} for nothing; a file that cannot be opened is reported and shows
     *            nothing.
     */
    void show(ResourceKey key)
    {
        if (key == null || shown == null || !shown.getKey().equals(key))
        {
            while (screen.getPage() != base)
            {
                screen.closePage();
            }
            shown = null;
            gesture = null;
            if (key != null)
            {
                open(key);
            }
        }
    }

    /**
     * Returns the file shown.
     *
     * @return The key of the file, {@code null} if none.
     */
    ResourceKey getShown()
    {
        ResourceKey key = null;
        if (shown != null)
        {
            key = shown.getKey();
        }
        return key;
    }

    /**
     * Returns the file the undo and the redo act on.
     *
     * @return The file shown, or the file of the interface page whose widget is selected, {@code null} if none.
     */
    ResourceKey getEdited()
    {
        return shown == null ? pages.getShown() : shown.getKey();
    }

    /**
     * Returns the page mode.
     *
     * @return The page mode.
     */
    PageMode getPageMode()
    {
        return pages;
    }

    /**
     * Updates the page shown with the input of a step, after showing the values of a new revision.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step, in seconds.
     * @return {@code true} if the screen took the pointer.
     */
    boolean update(UiInput input, double seconds)
    {
        if (editor.getRefusalCount() != refusals)
        {
            refusals = editor.getRefusalCount();
            invalidate();
        }
        if (shown != null && editor.isOpened(shown.getKey()))
        {
            shown.refresh(editor.getDocument(shown.getKey()));
        }
        if (trackDirections(input) || input.isPrimaryPressed())
        {
            gesture = null;
        }
        final boolean taken = screen.update(input, seconds);
        if (!input.isPrimaryHeld() && !isHeld())
        {
            gesture = null;
        }
        if (shown != null && screen.getPage() == base)
        {
            shown = null;
        }
        return taken;
    }

    @Override
    public void onChanged(Widget widget)
    {
        final ParameterWidget parameter = shown == null ? null : shown.find(widget);
        if (parameter != null && parameter.isEditable())
        {
            final ResourceKey key = shown.getKey();
            final JsonObject parent = FilePage.parent(editor.getDocument(key).getRoot(), parameter.getTrait());
            editor.post(key, parameter.change(parent), widget == gesture);
            gesture = widget;
        }
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (shown != null && shown.isBack(widget))
        {
            screen.closePage();
        }
        else
        {
            level.activate(widget);
        }
    }

    /**
     * Makes the pages of every file show their document again at their next refresh.
     */
    private void invalidate()
    {
        for (final FilePage file : files.values())
        {
            file.invalidate();
        }
    }

    /**
     * Opens the page of a file, built the first time; for a player, a file with no value to show is not opened.
     *
     * @param key The key of the file.
     */
    private void open(ResourceKey key)
    {
        try
        {
            final EditDocument document = editor.getDocument(key);
            FilePage file = files.get(key);
            if (file == null)
            {
                file = level.isLevel(key) ? level.build(builder) : builder.build(key, document);
                files.put(key, file);
            }
            if (editor.getChanges().getPlayer() == null || level.isLevel(key) || !file.isEmpty())
            {
                file.refresh(document);
                screen.open(file.getPage());
                shown = file;
            }
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            editor.report(key, exception);
        }
    }

    /**
     * Reads the directions held and tells whether one was pressed since the last update.
     *
     * @param input The input.
     * @return {@code true} if a direction is held that was not.
     */
    private boolean trackDirections(UiInput input)
    {
        boolean pressed = false;
        for (int i = 0; i < LiveInterface.DIRECTIONS.size(); i++)
        {
            final boolean down = input.isHeld(LiveInterface.DIRECTIONS.get(i));
            pressed |= down && !held[i];
            held[i] = down;
        }
        return pressed;
    }

    /**
     * Tells whether a direction is held.
     *
     * @return {@code true} if one was held at the last update.
     */
    private boolean isHeld()
    {
        boolean down = false;
        for (int i = 0; i < held.length && !down; i++)
        {
            down = held[i];
        }
        return down;
    }
}
