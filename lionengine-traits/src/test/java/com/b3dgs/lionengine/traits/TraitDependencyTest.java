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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Dependencies of the standard traits and systems, checked on their declared signatures (fields, constructors and
 * methods, with their generic arguments, synthetic members skipped): no circular dependency between traits, no trait
 * depending on a system, no system depending on another system, and nothing outside {@code core}, {@code ecs},
 * {@code physics}, {@code traits} and {@code java.lang} (REQ-STD-008, REQ-TRAIT-002, ADR-0011, ADR-0085).
 *
 * <p>
 * The only dependency between traits is {@code Collidable} on {@code Transformable} (its box is placed at the
 * position, package-private {@code toBox}); the graph of the traits must stay without cycle, so each trait can be
 * registered with the traits it names only. Each system names traits, its own listener, and the types of
 * {@code ecs}, {@code physics} and {@code core}, never another system, a rendering, input, platform or frontend type.
 * The check reads the signatures by reflection; the code inside the methods is covered by the module rules of
 * {@code scripts/check-modules.py} (the module path of {@code traits} holds only {@code ecs}, {@code physics} and
 * {@code core}).
 * </p>
 */
final class TraitDependencyTest
{
    /** The standard traits. */
    private static final List<Class<?>> TRAITS = Arrays.asList(Transformable.class,
                                                               Movable.class,
                                                               Gravity.class,
                                                               Jumpable.class,
                                                               Collidable.class,
                                                               Lifetime.class,
                                                               Depth.class,
                                                               TrackRider.class,
                                                               Hanger.class,
                                                               Projectile.class);
    /** The standard systems, in slot order. */
    private static final List<Class<?>> SYSTEMS = Arrays.asList(TransformCaptureSystem.class,
                                                                DepthCaptureSystem.class,
                                                                JumpSystem.class,
                                                                GravitySystem.class,
                                                                MovementSystem.class,
                                                                TrackSystem.class,
                                                                HangSystem.class,
                                                                CollisionSystem.class,
                                                                ProjectileSystem.class,
                                                                LifetimeSystem.class);
    /** The packages a standard trait or system may name. */
    private static final List<String> ALLOWED = Arrays.asList("java.lang",
                                                              "com.b3dgs.lionengine",
                                                              "com.b3dgs.lionengine.ecs",
                                                              "com.b3dgs.lionengine.physics",
                                                              "com.b3dgs.lionengine.traits");

    /**
     * Collects the classes named by a type, with its generic arguments, bounds and array components.
     *
     * @param type The type.
     * @param classes The classes found.
     */
    private static void collect(Type type, List<Class<?>> classes)
    {
        if (type instanceof final Class<?> raw)
        {
            Class<?> component = raw;
            while (component.isArray())
            {
                component = component.getComponentType();
            }
            if (!component.isPrimitive())
            {
                classes.add(component);
            }
        }
        else if (type instanceof final ParameterizedType parameterized)
        {
            collect(parameterized.getRawType(), classes);
            for (final Type argument : parameterized.getActualTypeArguments())
            {
                collect(argument, classes);
            }
        }
        else if (type instanceof final GenericArrayType array)
        {
            collect(array.getGenericComponentType(), classes);
        }
        else if (type instanceof final WildcardType wildcard)
        {
            collectAll(wildcard.getUpperBounds(), classes);
            collectAll(wildcard.getLowerBounds(), classes);
        }
    }

    /**
     * Collects the classes named by types.
     *
     * @param types The types.
     * @param classes The classes found.
     */
    private static void collectAll(Type[] types, List<Class<?>> classes)
    {
        for (final Type type : types)
        {
            collect(type, classes);
        }
    }

    /**
     * Returns the classes named by the declared signatures of a class, other than itself.
     *
     * @param type The class.
     * @return The classes named by its fields, constructors and methods, with their generic arguments.
     */
    private static List<Class<?>> references(Class<?> type)
    {
        final List<Class<?>> classes = new ArrayList<>();
        for (final Field field : type.getDeclaredFields())
        {
            if (!field.isSynthetic())
            {
                collect(field.getGenericType(), classes);
            }
        }
        for (final Constructor<?> constructor : type.getDeclaredConstructors())
        {
            collectAll(constructor.getGenericParameterTypes(), classes);
            collectAll(constructor.getGenericExceptionTypes(), classes);
        }
        for (final Method method : type.getDeclaredMethods())
        {
            if (!method.isSynthetic())
            {
                collect(method.getGenericReturnType(), classes);
                collectAll(method.getGenericParameterTypes(), classes);
                collectAll(method.getGenericExceptionTypes(), classes);
            }
        }
        classes.removeIf(found -> found == type);
        return classes;
    }

    /**
     * Tells whether a trait reaches itself through the traits it names.
     *
     * @param trait The trait the path started from.
     * @param current The trait reached.
     * @param path The traits on the path, to stop on a cycle that does not include the start.
     * @return {@code true} if the start is reached again.
     */
    private static boolean reaches(Class<?> trait, Class<?> current, List<Class<?>> path)
    {
        boolean found = false;
        path.add(current);
        for (final Class<?> next : references(current))
        {
            if (next == trait)
            {
                found = true;
            }
            else if (TRAITS.contains(next) && !path.contains(next))
            {
                found = reaches(trait, next, path);
            }
            if (found)
            {
                break;
            }
        }
        return found;
    }

    /**
     * No trait names a system, and the traits named by the traits form no cycle.
     */
    @Test
    void testTraitsWithoutCycle()
    {
        for (final Class<?> trait : TRAITS)
        {
            for (final Class<?> found : references(trait))
            {
                assertFalse(SYSTEMS.contains(found), () -> trait.getSimpleName() + " names " + found.getSimpleName());
            }
            assertFalse(reaches(trait, trait, new ArrayList<>()), () -> trait.getSimpleName() + " is on a cycle");
        }
        assertTrue(references(Collidable.class).contains(Transformable.class));
        assertFalse(references(Transformable.class).contains(Collidable.class));
    }

    /**
     * No system names another system; each names at least one trait.
     */
    @Test
    void testSystemsIndependent()
    {
        for (final Class<?> system : SYSTEMS)
        {
            final List<Class<?>> found = references(system);
            for (final Class<?> other : found)
            {
                assertFalse(SYSTEMS.contains(other), () -> system.getSimpleName() + " names " + other.getSimpleName());
            }
            assertTrue(found.stream().anyMatch(TRAITS::contains), () -> system.getSimpleName() + " names no trait");
        }
    }

    /**
     * Traits and systems name only {@code java.lang}, {@code core}, {@code ecs}, {@code physics} and {@code traits}
     * types: no rendering, input, platform or frontend type (REQ-STD-008).
     */
    @Test
    void testNoFrontendType()
    {
        final List<Class<?>> checked = new ArrayList<>(TRAITS);
        checked.addAll(SYSTEMS);
        checked.add(CollisionListener.class);
        for (final Class<?> type : checked)
        {
            for (final Class<?> found : references(type))
            {
                assertTrue(ALLOWED.contains(found.getPackageName()),
                           () -> type.getSimpleName() + " names " + found.getName());
            }
        }
        assertEquals(TRAITS.size(), SYSTEMS.size());
    }
}
