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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryContract;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Binds the {@link TraitFactoryContract} to {@link RigidBody#FACTORY} (REQ-RT-007, REQ-DEF-002, ADR-0137, ADR-0257),
 * and checks the circle, the polygon, the types and the sleep of a definition.
 */
final class RigidBodyFactoryContractTest extends TraitFactoryContract<RigidBody>
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;
    /** The registry id. */
    private static final String ID = "lionengine:rigid-body";

    @Override
    protected TraitType<RigidBody> getType()
    {
        return RigidBody.TYPE;
    }

    @Override
    protected String getId()
    {
        return ID;
    }

    @Override
    protected TraitFactory<RigidBody> createFactory()
    {
        return RigidBody.FACTORY;
    }

    @Override
    protected String getParameters()
    {
        return "{\"type\": \"dynamic\", \"halfWidth\": 0.5, \"halfHeight\": 0.25, \"density\": 2.0, \"friction\": 0.3, "
               + "\"restitution\": 0.4, \"linearDamping\": 0.1, \"angularDamping\": 0.2, \"gravityScale\": -0.5, "
               + "\"fixedRotation\": true, \"trigger\": true, \"swept\": true, \"sleeping\": false, \"layer\": 4, "
               + "\"mask\": 10, \"angle\": 30, \"velocityX\": 1.5, \"velocityY\": -2, \"angularVelocity\": 45}";
    }

    @Override
    protected void assertParameters(RigidBody trait)
    {
        assertEquals(BodyType.DYNAMIC, trait.getType());
        assertFalse(trait.isCircle());
        final OrientedBox box = (OrientedBox) trait.getConvexShape();
        assertEquals(0.5, box.getHalfWidth(), EPSILON);
        assertEquals(0.25, box.getHalfHeight(), EPSILON);
        assertEquals(2.0, trait.getDensity(), EPSILON);
        assertEquals(1.0, trait.getMass(), EPSILON);
        assertEquals(0.3, trait.getFriction(), EPSILON);
        assertEquals(0.4, trait.getRestitution(), EPSILON);
        assertEquals(0.1, trait.getLinearDamping(), EPSILON);
        assertEquals(0.2, trait.getAngularDamping(), EPSILON);
        assertEquals(-0.5, trait.getGravityScale(), EPSILON);
        assertTrue(trait.isFixedRotation());
        assertTrue(trait.isTrigger());
        assertTrue(trait.isSwept());
        assertFalse(trait.isSleeping());
        assertEquals(4, trait.getLayer());
        assertEquals(10, trait.getMask());
        assertEquals(30.0, trait.getAngle(), EPSILON);
        assertEquals(1.5, trait.getVelocityX(), EPSILON);
        assertEquals(-2.0, trait.getVelocityY(), EPSILON);
        assertEquals(45.0, trait.getAngularVelocity(), EPSILON);
    }

    @Override
    protected String getRequiredParameters()
    {
        return "{}";
    }

    @Override
    protected void assertDefaults(RigidBody trait)
    {
        assertEquals(BodyType.DYNAMIC, trait.getType());
        assertFalse(trait.hasShape());
        assertEquals(RigidBody.DEFAULT_DENSITY, trait.getDensity(), EPSILON);
        assertEquals(RigidBody.DEFAULT_FRICTION, trait.getFriction(), EPSILON);
        assertEquals(RigidBody.DEFAULT_RESTITUTION, trait.getRestitution(), EPSILON);
        assertEquals(0.0, trait.getLinearDamping(), EPSILON);
        assertEquals(0.0, trait.getAngularDamping(), EPSILON);
        assertEquals(RigidBody.DEFAULT_GRAVITY_SCALE, trait.getGravityScale(), EPSILON);
        assertFalse(trait.isFixedRotation());
        assertFalse(trait.isTrigger());
        assertFalse(trait.isSwept());
        assertFalse(trait.isSleeping());
        assertEquals(Collidable.DEFAULT_LAYER, trait.getLayer());
        assertEquals(Collidable.ALL_LAYERS, trait.getMask());
        assertEquals(0.0, trait.getAngle(), EPSILON);
        assertEquals(0.0, trait.getVelocityX(), EPSILON);
        assertEquals(0.0, trait.getVelocityY(), EPSILON);
        assertEquals(0.0, trait.getAngularVelocity(), EPSILON);
    }

    @Override
    protected List<InvalidParameters> getInvalidParameters()
    {
        return List.of(new InvalidParameters("{\"type\": \"ghost\"}", "type"),
                       new InvalidParameters("{\"type\": \"DYNAMIC\"}", "type"),
                       new InvalidParameters("{\"type\": 1}", "type"),
                       new InvalidParameters("{\"radius\": 0}", "radius"),
                       new InvalidParameters("{\"radius\": \"big\"}", "radius"),
                       new InvalidParameters("{\"radius\": 1, \"halfWidth\": 1, \"halfHeight\": 1}", "halfWidth"),
                       new InvalidParameters("{\"radius\": 1, \"vertices\": [0, 0, 1, 0, 0, 1]}", "vertices"),
                       new InvalidParameters("{\"halfWidth\": 1, \"vertices\": [0, 0, 1, 0, 0, 1]}", "vertices"),
                       new InvalidParameters("{\"halfWidth\": 1}", "halfHeight"),
                       new InvalidParameters("{\"halfHeight\": 1}", "halfWidth"),
                       new InvalidParameters("{\"halfWidth\": -1, \"halfHeight\": 1}", "halfWidth"),
                       new InvalidParameters("{\"vertices\": [0, 0, 1, 0]}", "vertices"),
                       new InvalidParameters("{\"vertices\": [0, 0, 0, 1, 1, 0]}", "vertices"),
                       new InvalidParameters("{\"vertices\": 3}", "vertices"),
                       new InvalidParameters("{\"vertices\": [0, 0, 1, 0, 0, 1, 1]}", "vertices"),
                       new InvalidParameters("{\"vertices\": [0, 0, 1, 0, 2, 1, 2, 2, 1, 3, 0, 3, -1, 2, -1, 1, 0, 1]}",
                                             "vertices"),
                       new InvalidParameters("{\"vertices\": [0, 0, 1, 0, \"up\", 1]}", "vertices"),
                       new InvalidParameters("{\"radius\": -1}", "radius"),
                       new InvalidParameters("{\"outline\": [0, 0, 1, 0]}", "outline"),
                       new InvalidParameters("{\"outline\": [0, 0, 0, 1, 1, 0]}", "outline"),
                       new InvalidParameters("{\"outline\": [0, 0, 2, 2, 2, 0, 0, 2]}", "outline"),
                       new InvalidParameters("{\"radius\": 1, \"parts\": [{\"radius\": 1}]}", "parts"),
                       new InvalidParameters("{\"parts\": []}", "parts"),
                       new InvalidParameters("{\"parts\": [{\"x\": 1}]}", "shape"),
                       new InvalidParameters("{\"parts\": [{\"radius\": 0}]}", "radius"),
                       new InvalidParameters("{\"parts\": [{\"vertices\": [0, 0, 0, 1, 1, 0]}]}", "vertices"),
                       new InvalidParameters("{\"parts\": [{\"radius\": 1, \"size\": 1}]}", "size"),
                       new InvalidParameters("{\"halfHeight\": 0, \"halfWidth\": 1}", "halfHeight"),
                       new InvalidParameters("{\"density\": -1}", "density"),
                       new InvalidParameters("{\"density\": 0}", "density"),
                       new InvalidParameters("{\"friction\": -0.1}", "friction"),
                       new InvalidParameters("{\"restitution\": -0.1}", "restitution"),
                       new InvalidParameters("{\"linearDamping\": -1}", "linearDamping"),
                       new InvalidParameters("{\"angularDamping\": -1}", "angularDamping"),
                       new InvalidParameters("{\"gravityScale\": \"none\"}", "gravityScale"),
                       new InvalidParameters("{\"trigger\": 1}", "trigger"),
                       new InvalidParameters("{\"mask\": 3000000000}", "mask"),
                       new InvalidParameters("{\"angle\": \"up\"}", "angle"));
    }

    /**
     * A circle, a polygon, a static body of zero density and a sleeping dynamic body are read and set.
     */
    @Test
    void testShapesTypesAndSleep()
    {
        final RigidBody round = create("{\"radius\": 0.5, \"type\": \"kinematic\", \"sleeping\": true}");
        assertTrue(round.isCircle());
        assertEquals(0.5, round.getCircle().getRadius(), EPSILON);
        assertEquals(BodyType.KINEMATIC, round.getType());
        assertFalse(round.isSleeping());

        final RigidBody polygon = create("{\"vertices\": [0, 0, 2, 0, 0, 1], \"type\": \"static\", \"density\": 0}");
        assertEquals(3, polygon.getConvexShape().getVertexCount());
        assertEquals(BodyType.STATIC, polygon.getType());
        assertEquals(0.0, polygon.getDensity());

        final RigidBody asleep = create("{\"halfWidth\": 1, \"halfHeight\": 1, \"velocityX\": 3, \"sleeping\": true}");
        assertTrue(asleep.isSleeping());
        assertEquals(0.0, asleep.getVelocityX());
    }

    /**
     * An outline and a list of parts give a compound, each part at its place, around the center of mass of the whole.
     */
    @Test
    void testCompounds()
    {
        final RigidBody corner = create("{\"outline\": [0, 0, 2, 0, 2, 1, 1, 1, 1, 2, 0, 2], \"density\": 2}");
        assertTrue(corner.isCompound());
        assertEquals(6.0, corner.getMass(), EPSILON);
        assertEquals(-5.0 / 6.0, corner.getCompoundShape().getMinX(), EPSILON);

        final RigidBody body = create("{\"parts\": [{\"radius\": 1, \"x\": -4},"
                                      + " {\"halfWidth\": 2, \"halfHeight\": 1, \"x\": 4, \"angle\": 90},"
                                      + " {\"vertices\": [-1, -1, 1, -1, 1, 1, -1, 1], \"y\": 3}]}");
        final CompoundShape shape = body.getCompoundShape();
        assertEquals(3, shape.getPartCount());
        assertEquals(Math.PI + 8.0 + 4.0, body.getMass(), EPSILON);
        final double shift = shape.getCircle(0).getX() + 4.0;
        assertEquals(4.0 + shift + 1.0, shape.getPolygon(1).getMaxX(), EPSILON);
        assertEquals(4.0, shape.getPolygon(1).getMaxY() - shape.getPolygon(1).getMinY(), EPSILON);
        assertEquals(shape.getCircle(0).getY() + 3.0 + 1.0, shape.getPolygon(2).getMaxY(), EPSILON);
    }

    /**
     * Creates a body from the parameters of a definition.
     *
     * @param parameters The parameters.
     * @return The body, flushed.
     */
    private static RigidBody create(String parameters)
    {
        final World world = new World();
        final TraitStorage<RigidBody> storage = world.register(RigidBody.TYPE);
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(ID, storage, RigidBody.FACTORY);
        final String text = TraitFactoryContract.file(ID, parameters);
        final long id = ObjectDefinition.read(new JsonReader().read(text, "objects/body.json"), registry).create();
        world.flush();
        return storage.get(id);
    }
}
