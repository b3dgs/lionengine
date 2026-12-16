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

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages of a file in the inspector: its page, the pages of its traits and of the elements of its lists of groups
 * (ADR-0356), the widgets of their parameters and the back buttons, and the revision of the document they show
 * (ADR-0354). Runtime thread only.
 */
final class FilePage
{
    /**
     * Returns the object holding the members of a trait or of the file.
     *
     * @param root The root of the document.
     * @param trait The registry id of the trait, {@code null} for the file.
     * @return The object, {@code null} if absent.
     */
    static JsonObject parent(JsonObject root, String trait)
    {
        JsonObject parent = root;
        if (trait != null)
        {
            final JsonObject traits = child(root, ObjectDefinition.TRAITS);
            parent = traits == null ? null : child(traits, trait);
        }
        return parent;
    }

    /**
     * Returns the traits of an object definition.
     *
     * @param root The root of the document.
     * @return The object of the traits, {@code null} if absent.
     */
    static JsonObject traits(JsonObject root)
    {
        return child(root, ObjectDefinition.TRAITS);
    }

    /**
     * Returns an object member.
     *
     * @param object The object.
     * @param name The name of the member.
     * @return The member, {@code null} if absent or not an object.
     */
    private static JsonObject child(JsonObject object, String name)
    {
        JsonObject child = null;
        final JsonValue value = object.get(name);
        if (value != null && value.getKind() == JsonValue.Kind.OBJECT)
        {
            child = value.asObject();
        }
        return child;
    }

    /** The key of the file. */
    private final ResourceKey key;
    /** The page of the file. */
    private final Page page;
    /** The widgets of the parameters, of every page of the file. */
    private final List<ParameterWidget> widgets = new ArrayList<>();
    /** The back buttons of the pages of the traits, of the elements and of the next rows. */
    private final List<Widget> backs = new ArrayList<>();
    /** The revision shown, {@code -1} before the first refresh. */
    private int revision = -1;

    /**
     * Creates the pages of a file.
     *
     * @param key The key of the file.
     * @param page The page of the file.
     */
    FilePage(ResourceKey key, Page page)
    {
        this.key = key;
        this.page = page;
    }

    /**
     * Tells whether the pages show no value of the file.
     *
     * @return {@code true} if no widget of a value was added.
     */
    boolean isEmpty()
    {
        return widgets.isEmpty();
    }

    /**
     * Returns the key of the file.
     *
     * @return The key.
     */
    ResourceKey getKey()
    {
        return key;
    }

    /**
     * Returns the page of the file.
     *
     * @return The page.
     */
    Page getPage()
    {
        return page;
    }

    /**
     * Adds the widget of a parameter.
     *
     * @param widget The widget.
     */
    void add(ParameterWidget widget)
    {
        widgets.add(widget);
    }

    /**
     * Adds a back button.
     *
     * @param back The button.
     */
    void addBack(Widget back)
    {
        backs.add(back);
    }

    /**
     * Tells whether a widget is a back button of the file.
     *
     * @param widget The widget.
     * @return {@code true} if it is one.
     */
    boolean isBack(Widget widget)
    {
        boolean back = false;
        for (int i = 0; i < backs.size() && !back; i++)
        {
            back = backs.get(i) == widget;
        }
        return back;
    }

    /**
     * Returns the parameter of a widget. Allocates nothing.
     *
     * @param widget The widget.
     * @return The parameter, {@code null} if the widget is none of the file.
     */
    ParameterWidget find(Widget widget)
    {
        ParameterWidget found = null;
        for (int i = 0; i < widgets.size() && found == null; i++)
        {
            if (widgets.get(i).getWidget() == widget)
            {
                found = widgets.get(i);
            }
        }
        return found;
    }

    /**
     * Forgets the revision shown, so that the next refresh shows the document again: after a refused change, whose
     * widget shows a value the document does not hold.
     */
    void invalidate()
    {
        revision = -1;
    }

    /**
     * Shows the values of a document in the widgets, when its revision differs from the one shown. Allocates nothing
     * while the revision is the same.
     *
     * @param document The document of the file.
     */
    void refresh(EditDocument document)
    {
        if (document.getRevision() != revision)
        {
            final JsonObject root = document.getRoot();
            for (int i = 0; i < widgets.size(); i++)
            {
                final ParameterWidget widget = widgets.get(i);
                widget.refresh(parent(root, widget.getTrait()));
            }
            revision = document.getRevision();
        }
    }
}
