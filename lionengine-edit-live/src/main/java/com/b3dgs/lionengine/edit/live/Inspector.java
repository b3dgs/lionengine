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
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Label;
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
 * Its screen holds an empty base page, under the page of the file shown. The page of a file is built the first time
 * the file is shown, kept for the next times: its header label (the key), then for an object definition one button
 * per trait opening the page of the trait (a back button, then its parameters, read through the schema of the trait in
 * the registry of the game), or for another file the parameters of the schema of its format, its {@code format} and
 * {@code version} left out; on touch, only the {@code basic} parameters. The widgets follow the document at each new
 * revision. Each change of a widget posts a group of one operation at once; the changes of one widget during one
 * gesture (from the press of the pointer or of a direction to the step where nothing is held) are posted to merge into
 * one undo step. After a refusal the widgets show the document again. Runtime thread only.
 * </p>
 */
final class Inspector implements UiListener
{
    /** Label of the back button of the page of a trait. */
    static final String BACK = "BACK";
    /** Separator of a trait in the ids of the widgets. */
    static final String TRAIT_SEPARATOR = "#";
    /** Suffix of the id of a back button. */
    private static final String BACK_ID = "#back";
    /** Separator of the tokens of a pointer. */
    private static final String SLASH = "/";
    /** The directions of the input. */
    private static final Direction[] DIRECTIONS =
    {
        Direction.UP, Direction.DOWN, Direction.LEFT, Direction.RIGHT
    };

    /**
     * Escapes a token of a JSON pointer.
     *
     * @param token The token.
     * @return The token with {@code ~} and {@code /} escaped.
     */
    private static String escape(String token)
    {
        return token.replace("~", "~0").replace(SLASH, "~1");
    }

    /** The editor. */
    private final LiveEditor editor;
    /** The screen of the pages. */
    private final UiScreen screen;
    /** The registry of the traits, {@code null} if none. */
    private final TraitFactoryRegistry traits;
    /** {@code true} on touch: the {@code basic} parameters only. */
    private final boolean touch;
    /** The height of a row. */
    private final int row;
    /** The empty page under the page of the file. */
    private final Page base;
    /** The pages of the files built, by key. */
    private final Map<ResourceKey, FilePage> files = new HashMap<>();
    /** The directions held at the last update. */
    private final boolean[] held = new boolean[DIRECTIONS.length];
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
     * @param traits The registry of the traits, {@code null} if none.
     * @param touch {@code true} on touch.
     * @param row The height of a row.
     */
    Inspector(LiveEditor editor, UiScreen screen, TraitFactoryRegistry traits, boolean touch, int row)
    {
        this.editor = editor;
        this.screen = screen;
        this.traits = traits;
        this.touch = touch;
        this.row = row;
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
            final boolean present = parent != null && parent.has(parameter.getName());
            final OperationGroup group = new OperationGroup(List.of(parameter.change(present)), parameter.getName());
            editor.post(key, group, widget == gesture);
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
     * Opens the page of a file, built the first time.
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
                file = build(key, document);
                files.put(key, file);
            }
            file.refresh(document);
            screen.open(file.getPage());
            shown = file;
        }
        catch (final DefinitionException | ResourceException exception)
        {
            editor.report(key, exception);
        }
    }

    /**
     * Builds the pages of a file.
     *
     * @param key The key of the file.
     * @param document Its document.
     * @return The pages.
     */
    private FilePage build(ResourceKey key, EditDocument document)
    {
        final Page page = new Page(screen);
        final FilePage file = new FilePage(key, page);
        page.add(new Label(key.path(), key.path()));
        if (ObjectDefinition.FORMAT.equals(document.getFormat()))
        {
            final JsonObject list = FilePage.traits(document.getRoot());
            for (int i = 0; list != null && i < list.size(); i++)
            {
                final String trait = list.getKey(i);
                page.add(new Button(key.path() + TRAIT_SEPARATOR + trait, trait, buildTrait(file, trait)));
            }
        }
        else
        {
            addParameters(file, page, document.getSchema(), null);
        }
        place(page);
        return file;
    }

    /**
     * Builds the page of a trait.
     *
     * @param file The pages of the file.
     * @param trait The registry id of the trait.
     * @return The page.
     */
    private Page buildTrait(FilePage file, String trait)
    {
        final Page page = new Page(screen);
        final Button back = new Button(file.getKey().path() + TRAIT_SEPARATOR + trait + BACK_ID, BACK);
        page.add(back);
        file.addBack(back);
        addParameters(file, page, schemaOf(file.getKey(), trait), trait);
        place(page);
        return page;
    }

    /**
     * Adds the widgets of the parameters of a schema to a page.
     *
     * @param file The pages of the file.
     * @param page The page.
     * @param schema The schema, {@code null} if none.
     * @param trait The registry id of the trait, {@code null} for the parameters of the file.
     */
    private void addParameters(FilePage file, Page page, Schema schema, String trait)
    {
        final String path = file.getKey().path();
        final String id = trait == null ? path : path + TRAIT_SEPARATOR + trait;
        final String prefix = trait == null ? "" : SLASH + ObjectDefinition.TRAITS + SLASH + escape(trait);
        for (int i = 0; schema != null && i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (isShown(parameter, trait))
            {
                final String name = parameter.getName();
                final ParameterWidget widget = new ParameterWidget(id + SLASH + name,
                                                                   parameter,
                                                                   trait,
                                                                   prefix + SLASH + escape(name));
                page.add(widget.getWidget());
                file.add(widget);
            }
        }
    }

    /**
     * Tells whether a parameter is shown.
     *
     * @param parameter The parameter.
     * @param trait The registry id of its trait, {@code null} for a parameter of the file.
     * @return {@code true} if shown: {@code basic} on touch, not the header of a file.
     */
    private boolean isShown(Parameter<?> parameter, String trait)
    {
        final String name = parameter.getName();
        final boolean header = trait == null
                               && (Configuration.FORMAT.equals(name) || Configuration.VERSION.equals(name));
        return !header && (!touch || parameter.isBasic());
    }

    /**
     * Returns the schema of a trait.
     *
     * @param key The key of the file, for a refusal.
     * @param trait The registry id of the trait.
     * @return The schema, {@code null} without registry or schema; a registry id not registered is reported.
     */
    private Schema schemaOf(ResourceKey key, String trait)
    {
        Schema schema = null;
        if (traits != null)
        {
            try
            {
                schema = traits.getSchema(trait);
            }
            catch (final DefinitionException exception)
            {
                editor.report(key, exception);
            }
        }
        return schema;
    }

    /**
     * Places the widgets of a page in the column of the panel.
     *
     * @param page The page.
     */
    private void place(Page page)
    {
        page.column(0, 2 * (row + LiveEditor.SPACING), LiveEditor.PANEL_WIDTH, row, LiveEditor.SPACING);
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
        for (int i = 0; i < DIRECTIONS.length; i++)
        {
            final boolean down = input.isHeld(DIRECTIONS[i]);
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
