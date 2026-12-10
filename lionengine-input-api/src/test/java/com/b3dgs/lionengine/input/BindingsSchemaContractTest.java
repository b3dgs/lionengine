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
package com.b3dgs.lionengine.input;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the bindings format: a format read by a loader is not a registry, so the binding
 * names the file ({@code bindings}) and creates it as the loader does (REQ-EDIT-002, REQ-IN-001, ADR-0331, ADR-0338,
 * ADR-0340).
 *
 * <p>
 * The actions are those of the game, so the binding gives the member of the actions: one digital action bound with a
 * code name and one analog action bound with an object, to exercise each form of the union.
 * </p>
 */
final class BindingsSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String BINDINGS = "bindings";
    /** The actions of the game. */
    private static final List<Action> ACTIONS = List.of(new Action(0, "jump", ActionKind.DIGITAL),
                                                        new Action(1, "move", ActionKind.ANALOG));

    @Override
    protected List<String> getIds()
    {
        return List.of(BINDINGS);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return BindingsSchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"actions\": {\"jump\": [\"KEY_SPACE\"], "
               + "\"move\": [\"-KEY_LEFT\", {\"code\": \"GAMEPAD_AXIS_LEFT_X\", \"deadZone\": 0.2}]}}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        Bindings.read(parameters, ACTIONS, null);
    }
}
