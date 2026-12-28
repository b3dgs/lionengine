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
package com.b3dgs.lionengine.graphics.effect;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;

/**
 * Binds the {@link SchemaContract} to the particle effect format, the file and one part of it (REQ-EDIT-002,
 * REQ-PART-015).
 */
final class ParticleEffectSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String FILE = "effect";
    /** Id of a part. */
    private static final String PART = "effect-part";

    @Override
    protected List<String> getIds()
    {
        return List.of(FILE, PART);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return PART.equals(id) ? ParticleEffectSchema.PART : ParticleEffectSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        // A part throws something.
        return PART.equals(id) ? "{\"burst\": 1}" : "{\"parts\": [{\"particles\": \"a.json\", \"burst\": 1}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        final ParticleSource source = key -> new ParticleDefinitionBuilder().build();
        if (PART.equals(id))
        {
            ParticleEffectFile.readPart(parameters, source);
            parameters.checkAllRead();
        }
        else
        {
            ParticleEffectFile.read(parameters, source);
        }
    }
}
