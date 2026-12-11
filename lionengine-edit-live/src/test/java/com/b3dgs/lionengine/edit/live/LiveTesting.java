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

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitInitializer;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Files, formats and test traits of the tests of the module.
 */
final class LiveTesting
{
    /** Key of the particle file. */
    static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** The particle file, at a rate of 8 particles a second, a speed from 0.5 to 1.5. */
    static final String DUST_FILE = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "rate": 8,
          "speed": [0.5, 1.5],
          "life": [0.4, 0.8],
          "drag": 4
        }
        """;
    /** Rate of the particle file. */
    static final long OLD_RATE = 8L;
    /** Rate after the change. */
    static final long NEW_RATE = 32L;
    /** Key of the object definition file. */
    static final ResourceKey CRATE = new ResourceKey("objects/crate.json");
    /** Registry id of the speed. */
    static final String SPEED = "test:speed";
    /** Registry id of the mass. */
    static final String MASS = "test:mass";
    /** The object definition file: a speed of 2 and a mass of 3. */
    static final String CRATE_FILE = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "test:speed": {"value": 2.0},
            "test:mass": {"value": 3.0}
          }
        }
        """;
    /** Edit format of the particle files. */
    static final EditFormat PARTICLES = new EditFormat(ParticleLoader.FORMAT,
                                                       ParticleLoader.getSchema(),
                                                       (root, resources, key) -> ParticleLoader.load(resources, key));
    /** Pointer of the rate. */
    static final String RATE = "/rate";
    /** Pointer of the speed. */
    static final String SPEED_VALUE = "/traits/test:speed/value";

    /** Name of the value of an amount. */
    private static final String VALUE = "value";

    /**
     * Private constructor.
     */
    private LiveTesting()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the bytes of a text.
     *
     * @param text The text.
     * @return Its UTF-8 bytes.
     */
    static byte[] bytes(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Returns a provider holding the particle file.
     *
     * @return The provider, read only.
     */
    static FakeResourceProvider files()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(DUST, bytes(DUST_FILE));
        provider.put(CRATE, bytes(CRATE_FILE));
        return provider;
    }

    /**
     * Returns the group that replaces the rate.
     *
     * @param rate The new rate.
     * @return The group.
     */
    static OperationGroup rate(long rate)
    {
        return new OperationGroup(List.of(Operation.replace(RATE, rate)));
    }

    /**
     * Returns the group that replaces the speed.
     *
     * @param speed The new speed.
     * @return The group.
     */
    static OperationGroup speed(double speed)
    {
        return new OperationGroup(List.of(Operation.replace(SPEED_VALUE, speed)));
    }

    /**
     * Returns the edit format of the object definitions read with a registry.
     *
     * @param registry The registry.
     * @return The format.
     */
    static EditFormat objects(TraitFactoryRegistry registry)
    {
        return new EditFormat(ObjectDefinition.FORMAT,
                              ObjectDefinition.getSchema(),
                              (root, resources, key) -> ObjectDefinition.read(root, registry));
    }

    /**
     * The world of the test traits: a speed and a mass, both {@link Amount}s.
     */
    static final class Traits
    {
        /** The world. */
        final World world = new World();
        /** The speeds. */
        final TraitStorage<Amount> speeds = world.register(new AmountType());
        /** The masses. */
        final TraitStorage<Amount> masses = world.register(new AmountType());
        /** The registry. */
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);

        /**
         * Creates the world and registers the factories.
         */
        Traits()
        {
            registry.register(SPEED, speeds, new AmountFactory());
            registry.register(MASS, masses, new AmountFactory());
        }
    }

    /**
     * A test trait: one real value.
     */
    static final class Amount
    {
        /** The value. */
        double value;

        /**
         * Creates a zero amount.
         */
        Amount()
        {
            super();
        }
    }

    /**
     * The type of an amount.
     */
    static final class AmountType implements TraitType<Amount>
    {
        /**
         * Creates the type.
         */
        AmountType()
        {
            super();
        }

        @Override
        public Amount create()
        {
            return new Amount();
        }

        @Override
        public void reset(Amount trait)
        {
            trait.value = 0.0;
        }
    }

    /**
     * The factory of an amount: {@code value}, a real from 0.
     */
    static final class AmountFactory implements TraitFactory<Amount>
    {
        /** The parameters. */
        private final Schema schema = new Schema();
        /** The value. */
        private final Parameter<Double> value = schema.real(VALUE).description("Value.").min(0.0).required();

        /**
         * Creates the factory.
         */
        AmountFactory()
        {
            super();
        }

        @Override
        public TraitInitializer<Amount> read(Configuration parameters)
        {
            final double read = value.readDouble(parameters);
            return trait -> trait.value = read;
        }

        @Override
        public Schema getSchema()
        {
            return schema;
        }
    }
}
