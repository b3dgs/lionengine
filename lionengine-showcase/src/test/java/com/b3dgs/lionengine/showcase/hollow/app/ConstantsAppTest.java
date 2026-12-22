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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.hollow.Fixtures;

/**
 * Tests of the application classes that only hold constants or functions, which cannot be created, and of the size of
 * the view the tests of the rules read (REQ-DOC-001, ADR-0183).
 */
final class ConstantsAppTest
{
    /**
     * Creates the test.
     */
    ConstantsAppTest()
    {
        super();
    }

    /**
     * Tries to create an instance of a class with a private constructor.
     *
     * @param type The class.
     * @return The exception thrown by its constructor.
     * @throws ReflectiveOperationException If the constructor cannot be called.
     */
    private static Throwable create(Class<?> type) throws ReflectiveOperationException
    {
        final Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return assertThrows(InvocationTargetException.class, constructor::newInstance).getCause();
    }

    /**
     * The classes of constants refuse to be created.
     *
     * @throws ReflectiveOperationException If a constructor cannot be called.
     */
    @Test
    void testPrivateConstructors() throws ReflectiveOperationException
    {
        assertInstanceOf(UnsupportedOperationException.class, create(Palette.class));
        assertInstanceOf(UnsupportedOperationException.class, create(Sounds.class));
    }

    /**
     * The view of the game has the size the tests of the rules compare the tuning with.
     */
    @Test
    void testViewSize()
    {
        assertEquals(Game.WIDTH, Fixtures.WIDTH);
        assertEquals(Game.HEIGHT, Fixtures.HEIGHT);
    }
}
