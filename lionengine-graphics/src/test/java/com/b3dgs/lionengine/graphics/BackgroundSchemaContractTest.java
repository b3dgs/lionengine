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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the background definition format: a format read by a loader is not a registry,
 * so the binding names three ids and creates each as the loader does (REQ-EDIT-002, ADR-0331, ADR-0339, ADR-0355).
 *
 * <p>
 * The file ({@code background}) is written without parallax layer: the suite writes every optional member, and a
 * parallax layer with both {@code follow} and {@code factor.x} is refused. A parallax layer is bound twice instead:
 * without {@code follow}, its factors read ({@code parallax}), and with {@code follow}, its horizontal factor left out
 * ({@code follower}); the plane it names is checked by the reader of the file, with the names.
 * </p>
 */
final class BackgroundSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String BACKGROUND = "background";
    /** Id of a parallax layer that follows no plane. */
    private static final String PARALLAX = "parallax";
    /** Id of a parallax layer that follows a plane. */
    private static final String FOLLOWER = "follower";

    /**
     * Creates the test.
     */
    BackgroundSchemaContractTest()
    {
        super();
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(BACKGROUND, PARALLAX, FOLLOWER);
    }

    @Override
    protected Schema getSchema(String id)
    {
        final Schema schema;
        if (BACKGROUND.equals(id))
        {
            schema = BackgroundSchema.SCHEMA;
        }
        else
        {
            schema = BackgroundSchema.PARALLAX_LAYER;
        }
        return schema;
    }

    @Override
    protected String getValues(String id)
    {
        final String values;
        if (BACKGROUND.equals(id))
        {
            values = "{\"parallax\": []}";
        }
        else if (PARALLAX.equals(id))
        {
            values = "{\"follow\": null}";
        }
        else
        {
            values = "{\"factor\": {\"y\": 0.5}}";
        }
        return values;
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        if (BACKGROUND.equals(id))
        {
            BackgroundDefinitionFile.read(parameters);
        }
        else
        {
            assertNotNull(new BackgroundParallax(parameters).image);
            parameters.checkAllRead();
        }
    }
}
