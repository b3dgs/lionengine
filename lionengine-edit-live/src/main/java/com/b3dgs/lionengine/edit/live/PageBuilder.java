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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Builds the pages of a file of the inspector from the schemas (ADR-0354, nested parameters and pages of 2026-12-11).
 *
 * <p>
 * The page of a file holds its header label (the key), then for an object definition one button per trait opening
 * the page of the trait (a back button, then its parameters, read through the schema of the trait in the registry of
 * the game), or for another file the parameters of the schema of its format, its {@code format} and {@code version}
 * left out; on touch, only the {@code basic} parameters, a {@code basic} group with all its members.
 * </p>
 *
 * <p>
 * Rows of a parameter: a group ({@code OBJECT} with a schema) gives the rows of its members, named
 * {@code group.member}; a range gives two rows, {@code name.min} and {@code name.max}, of the widget of its element; a
 * list of fixed count (its minimum count equal to its maximum) whose element is a number, a boolean or a choice gives
 * one row per item, {@code name.0}, {@code name.1}; every other parameter is one row of the widget of its type. So the
 * rows that stay read-only labels are the texts, resource keys, registry ids, colors, maps, unions, free values,
 * registered objects, lists of variable count and lists of other elements.
 * </p>
 *
 * <p>
 * A page holds at most {@link #getCapacity()} rows, from the top of the panel to the bottom of a frame of
 * {@value #FRAME_HEIGHT} pixels: when the rows of a page are more, its last row is a {@value #MORE} button opening the
 * page of the next rows, which starts with a back button, as the page of a trait.
 * </p>
 */
final class PageBuilder
{
    /** Label of the back button of a page opened from another. */
    static final String BACK = "BACK";
    /** Label of the button opening the page of the next rows. */
    static final String MORE = "MORE";
    /** Separator of a trait in the ids of the widgets. */
    static final String TRAIT_SEPARATOR = "#";
    /** Height of the frame the pages fit in, in pixels (a frame of 640 by 360). */
    static final int FRAME_HEIGHT = 360;
    /** Width of the frame the interface is drawn in, in pixels: the width of the background of the bar. */
    static final int FRAME_WIDTH = 640;
    /** The fewest rows of a page: its first row, a row and the button of the next rows. */
    private static final int MIN_ROWS = 3;
    /** Suffix of the id of a back button. */
    private static final String BACK_ID = "#back";
    /** Suffix of the id of a button opening the next rows. */
    private static final String MORE_ID = "#more";
    /** Separator of the tokens of a pointer and of the ids. */
    private static final String SLASH = "/";

    /**
     * Tells whether a type is edited by a widget.
     *
     * @param type The type.
     * @return {@code true} for a number, a boolean or a choice.
     */
    private static boolean isScalar(Parameter.Type type)
    {
        return MemberPath.isNumber(type) || type == Parameter.Type.BOOLEAN || type == Parameter.Type.CHOICE;
    }

    /**
     * Tells whether a list has one row per item.
     *
     * @param list The list.
     * @return {@code true} for a list of fixed count of numbers, booleans or choices.
     */
    private static boolean isFixed(Parameter<?> list)
    {
        return list.getMinCount() == list.getMaxCount() && isScalar(list.getElement().getType());
    }

    /**
     * Adds the rows of a value: its members, its items or itself.
     *
     * @param rows The rows.
     * @param path The value.
     */
    static void expand(List<MemberPath> rows, MemberPath path)
    {
        final Parameter<?> parameter = path.getParameter();
        final Parameter.Type type = parameter.getType();
        if (type == Parameter.Type.OBJECT && parameter.getSchema() != null)
        {
            final Schema schema = parameter.getSchema();
            for (int i = 0; i < schema.getCount(); i++)
            {
                expand(rows, path.member(schema.get(i)));
            }
        }
        else if (type == Parameter.Type.RANGE && MemberPath.isNumber(parameter.getElement().getType()))
        {
            rows.add(path.item(0));
            rows.add(path.item(1));
        }
        else if (type == Parameter.Type.LIST && isFixed(parameter))
        {
            for (int i = 0; i < parameter.getMinCount(); i++)
            {
                rows.add(path.item(i));
            }
        }
        else
        {
            rows.add(path);
        }
    }

    /** The editor, for a refusal. */
    private final LiveEditor editor;
    /** The screen of the pages. */
    private final UiScreen screen;
    /** The registry of the traits, {@code null} if none. */
    private final TraitFactoryRegistry traits;
    /** {@code true} on touch: the {@code basic} parameters only. */
    private final boolean touch;
    /** The height of a row. */
    private final int row;

    /**
     * Creates the builder.
     *
     * @param editor The editor.
     * @param screen The screen of the pages.
     * @param traits The registry of the traits, {@code null} if none.
     * @param touch {@code true} on touch.
     * @param row The height of a row.
     */
    PageBuilder(LiveEditor editor, UiScreen screen, TraitFactoryRegistry traits, boolean touch, int row)
    {
        this.editor = editor;
        this.screen = screen;
        this.traits = traits;
        this.touch = touch;
        this.row = row;
    }

    /**
     * Returns the number of rows of a page.
     *
     * @return The rows from the top of the panel to the bottom of the frame, at least {@code 3}.
     */
    int getCapacity()
    {
        final int pitch = row + LiveEditor.SPACING;
        return Math.max(MIN_ROWS, (FRAME_HEIGHT - 2 * pitch) / pitch);
    }

    /**
     * Builds the pages of a file.
     *
     * @param key The key of the file.
     * @param document Its document.
     * @return The pages.
     */
    FilePage build(ResourceKey key, EditDocument document)
    {
        final Page page = new Page(screen);
        final FilePage file = new FilePage(key, page);
        page.add(new Label(key.path(), key.path()));
        final List<Widget> rows = new ArrayList<>();
        if (ObjectDefinition.FORMAT.equals(document.getFormat()))
        {
            final JsonObject list = FilePage.traits(document.getRoot());
            for (int i = 0; list != null && i < list.size(); i++)
            {
                final String trait = list.getKey(i);
                rows.add(new Button(key.path() + TRAIT_SEPARATOR + trait, trait, buildTrait(file, trait)));
            }
        }
        else
        {
            addParameters(file, rows, document.getSchema(), null);
        }
        fill(file, page, rows, key.path());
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
        final String id = file.getKey().path() + TRAIT_SEPARATOR + trait;
        final Page page = new Page(screen);
        final Button back = new Button(id + BACK_ID, BACK);
        page.add(back);
        file.addBack(back);
        final List<Widget> rows = new ArrayList<>();
        addParameters(file, rows, schemaOf(file.getKey(), trait), trait);
        fill(file, page, rows, id);
        return page;
    }

    /**
     * Adds the widgets of the rows of the parameters of a schema.
     *
     * @param file The pages of the file.
     * @param rows The rows of the page.
     * @param schema The schema, {@code null} if none.
     * @param trait The registry id of the trait, {@code null} for the parameters of the file.
     */
    private void addParameters(FilePage file, List<Widget> rows, Schema schema, String trait)
    {
        final String path = file.getKey().path();
        final String id = trait == null ? path : path + TRAIT_SEPARATOR + trait;
        final String prefix = trait == null ? ""
                                            : SLASH + ObjectDefinition.TRAITS + SLASH + MemberPath.escape(trait);
        final List<MemberPath> paths = new ArrayList<>();
        for (int i = 0; schema != null && i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (isShown(parameter, trait))
            {
                expand(paths, new MemberPath(prefix, parameter));
            }
        }
        for (int i = 0; i < paths.size(); i++)
        {
            final MemberPath member = paths.get(i);
            final ParameterWidget widget = new ParameterWidget(id + SLASH + member.getName(), member, trait);
            rows.add(widget.getWidget());
            file.add(widget);
        }
    }

    /**
     * Adds rows to a page holding its first row, and the pages of the rows past its capacity.
     *
     * @param file The pages of the file, for the back buttons.
     * @param page The page, holding its first row.
     * @param rows The rows.
     * @param id The id of the page, prefix of the ids of the buttons added.
     */
    private void fill(FilePage file, Page page, List<Widget> rows, String id)
    {
        final int room = getCapacity() - 1;
        Page current = page;
        int index = 0;
        int count = 0;
        while (rows.size() - index > room)
        {
            for (final int end = index + room - 1; index < end; index++)
            {
                current.add(rows.get(index));
            }
            count++;
            final Page next = new Page(screen);
            final Button back = new Button(id + BACK_ID + count, BACK);
            next.add(back);
            file.addBack(back);
            current.add(new Button(id + MORE_ID + count, MORE, next));
            place(current);
            current = next;
        }
        for (; index < rows.size(); index++)
        {
            current.add(rows.get(index));
        }
        place(current);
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
}
