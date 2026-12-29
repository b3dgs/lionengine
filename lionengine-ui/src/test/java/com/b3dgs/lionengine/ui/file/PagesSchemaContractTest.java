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
package com.b3dgs.lionengine.ui.file;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Completeness of the schema of a file of pages: its reader reads every member declared and no other (REQ-EDIT-002).
 */
final class PagesSchemaContractTest extends SchemaContract
{
    /** The file. */
    private static final String FILE = "file";
    /** A page. */
    private static final String PAGE = "page";
    /** A widget, in each of its kinds but the slider. */
    private static final String WIDGET = "widget";
    /** A slider, whose highest value the schema cannot tell above the lowest. */
    private static final String SLIDER = "slider";
    /** The text the suite writes for an id. */
    private static final String ID = "t";

    /**
     * Creates the suite.
     */
    PagesSchemaContractTest()
    {
        super();
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(FILE, PAGE, WIDGET, SLIDER);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return switch (id)
        {
            case PAGE -> PagesSchema.PAGE_ENTRY;
            case WIDGET -> WidgetSchema.WIDGET;
            case SLIDER -> ValueKindSchema.SLIDER;
            default -> PagesSchema.SCHEMA;
        };
    }

    @Override
    protected String getValues(String id)
    {
        return switch (id)
        {
            case PAGE -> "{\"widgets\": []}";
            case WIDGET -> "{\"shortcut\": \"KEY_F1\", \"slider\": null}";
            case SLIDER -> "{\"max\": 1}";
            default -> "{\"pages\": [{\"id\": \"t\"}]}";
        };
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        final Set<String> ids = Set.of(ID);
        switch (id)
        {
            case PAGE -> new PagesReader(ids).readPage(parameters);
            case WIDGET -> new PagesReader(ids).readWidget(parameters, false, ids, new HashSet<>());
            case SLIDER -> ValueKinds.read(WidgetSchema.SLIDER, parameters);
            default -> PagesReader.read(parameters);
        }
        parameters.checkAllRead();
    }
}
