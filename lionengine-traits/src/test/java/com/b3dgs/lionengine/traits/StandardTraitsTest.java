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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of {@link StandardTraits}: the ids of the standard traits, the storages created or reused (REQ-DEF-002,
 * ADR-0137, ADR-0463).
 */
final class StandardTraitsTest
{
    /** The ids, fixed: definition files hold them. */
    private static final List<String> IDS = List.of("lionengine:transformable",
                                                    "lionengine:movable",
                                                    "lionengine:gravity",
                                                    "lionengine:jumpable",
                                                    "lionengine:collidable",
                                                    "lionengine:lifetime",
                                                    "lionengine:steerer",
                                                    "lionengine:depth",
                                                    "lionengine:track-rider",
                                                    "lionengine:hanger",
                                                    "lionengine:projectile");

    /**
     * Every standard trait is registered with its id; the types the world has keep their storages, the others are
     * registered in it.
     */
    @Test
    void testRegister()
    {
        final World world = new World();
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);

        StandardTraits.register(registry);

        assertEquals(IDS, registry.getIds());
        assertEquals(IDS.size(), world.getTraitTypeCount());
        assertSame(movables, registry.getStorage(Movable.TYPE));
        assertSame(world.getStorage(Projectile.TYPE), registry.getStorage(Projectile.TYPE));
        assertSame(world, registry.getWorld());
    }

    /**
     * No registry and a registry that has one of the ids are refused.
     */
    @Test
    void testRefused()
    {
        final World world = new World();
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(Gravity.ID, world.register(Gravity.TYPE), Gravity.FACTORY);

        assertThrows(IllegalArgumentException.class, () -> StandardTraits.register(null));
        assertThrows(DefinitionException.class, () -> StandardTraits.register(registry));
    }
}
