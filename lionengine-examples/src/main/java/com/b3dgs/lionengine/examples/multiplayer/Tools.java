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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.multiplayer.DynamicsCodecs;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The schema of {@link ThrownToolsExample}, the same on both sides, and the shapes only its server knows.
 */
final class Tools
{
    /** The object type of the tools. */
    static final String TOOL = "demo:tool";

    /** Half length of the handle of the hammer, in meters. */
    private static final double HANDLE = 0.6;
    /** Half thickness of the handle of the hammer, in meters. */
    private static final double THICKNESS = 0.05;
    /** Half size of the head of the hammer, in meters. */
    private static final double HEAD = 0.2;

    /**
     * Builds the schema: a position and a rigid body. The factory adds nothing, the shapes come with the bodies.
     *
     * @return The schema.
     */
    static ReplicationSchema schema()
    {
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addTrait(DynamicsCodecs.RIGID_BODY)
                                             .addObjectType(TOOL, (objectId, ownerId) ->
                                             {
                                                 // A client would add the image of the tool here.
                                             })
                                             .build();
    }

    /**
     * Creates the shape of a hammer: a handle, a head and a round end.
     *
     * @return The compound.
     */
    static CompoundShape hammer()
    {
        final CompoundShape hammer = new CompoundShape();
        hammer.add(new OrientedBox(0.0, 0.0, HANDLE, THICKNESS, 0.0));
        hammer.add(new OrientedBox(HANDLE, 0.0, HEAD / 2.0, HEAD, 0.0));
        hammer.add(new Circle(-HANDLE, 0.0, THICKNESS * 2.0));
        return hammer;
    }

    /**
     * Creates the shape of a wedge.
     *
     * @return The polygon.
     */
    static ConvexPolygon wedge()
    {
        return new ConvexPolygon(new double[]
        {
            0.0, 0.0, HANDLE, 0.0, 0.0, HEAD
        });
    }

    /**
     * Private constructor.
     */
    private Tools()
    {
        throw new UnsupportedOperationException();
    }
}
