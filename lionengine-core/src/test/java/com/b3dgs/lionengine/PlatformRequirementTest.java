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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

/**
 * Tests of {@link PlatformRequirement}: a platform test that cannot run is skipped by default and fails when the platform
 * tests are required (docs/testing.md).
 */
final class PlatformRequirementTest
{
    /** The reason given by the tests. */
    private static final String REASON = "no display";

    /** The value of the property before the test. */
    private String before;

    /**
     * Creates the test.
     */
    PlatformRequirementTest()
    {
        super();
    }

    /**
     * Keeps the property of the build.
     */
    @BeforeEach
    void keep()
    {
        before = System.getProperty(PlatformRequirement.REQUIRED_PROPERTY);
    }

    /**
     * Restores the property of the build.
     */
    @AfterEach
    void restore()
    {
        if (before == null)
        {
            System.clearProperty(PlatformRequirement.REQUIRED_PROPERTY);
        }
        else
        {
            System.setProperty(PlatformRequirement.REQUIRED_PROPERTY, before);
        }
    }

    /**
     * A test that can run goes on, required or not.
     */
    @Test
    void testAvailable()
    {
        System.clearProperty(PlatformRequirement.REQUIRED_PROPERTY);
        assertDoesNotThrow(() -> PlatformRequirement.require(true, REASON));
        System.setProperty(PlatformRequirement.REQUIRED_PROPERTY, Boolean.TRUE.toString());
        assertDoesNotThrow(() -> PlatformRequirement.require(true, REASON));
    }

    /**
     * Without the property, a test that cannot run is skipped with its reason.
     */
    @Test
    void testSkipped()
    {
        System.clearProperty(PlatformRequirement.REQUIRED_PROPERTY);

        final TestAbortedException skipped = assertThrows(TestAbortedException.class,
                                                          () -> PlatformRequirement.require(false, REASON));

        assertTrue(skipped.getMessage().contains(REASON), skipped.getMessage());
    }

    /**
     * With the property, a test that cannot run fails with its reason.
     */
    @Test
    void testRequired()
    {
        System.setProperty(PlatformRequirement.REQUIRED_PROPERTY, Boolean.TRUE.toString());

        final AssertionFailedError failed = assertThrows(AssertionFailedError.class,
                                                         () -> PlatformRequirement.require(false, REASON));

        assertEquals("Platform tests are required (lionengine.platform.required) but cannot run: no display",
                     failed.getMessage());
    }
}
