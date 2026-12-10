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
 * Binds the {@link SchemaContract} to the sprite sheet definition format: a format read by a loader is not a registry,
 * so the binding names two ids, the file ({@code sheet}) and the value of an entry of its animations
 * ({@code sheet-animation}), and creates each as the loader does (REQ-EDIT-002, ADR-0331, ADR-0338, ADR-0339).
 */
final class SheetSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String SHEET = "sheet";
    /** Id of an animation of the file. */
    private static final String ANIMATION = "sheet-animation";

    @Override
    protected List<String> getIds()
    {
        return List.of(SHEET, ANIMATION);
    }

    @Override
    protected Schema getSchema(String id)
    {
        final Schema schema;
        if (SHEET.equals(id))
        {
            schema = SheetDefinition.SCHEMA;
        }
        else
        {
            schema = SheetAnimations.ANIMATION;
        }
        return schema;
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        if (SHEET.equals(id))
        {
            assertNotNull(new SheetDefinition(parameters).getImage());
        }
        else
        {
            SheetAnimations.readAnimation(parameters);
            parameters.checkAllRead();
        }
    }
}
