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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;

/**
 * Requirement of the tests that need a real display, a window system or a graphics context (tag {@code platform},
 * docs/testing.md).
 *
 * <p>
 * Without what it needs, such a test is skipped, so that the default build runs anywhere. Under the
 * {@code platform-tests} profile the build sets the system property {@value #REQUIRED_PROPERTY}: the same test then
 * fails with the reason, so that a job whose display is broken turns red instead of passing with every platform test
 * skipped.
 * </p>
 */
public final class PlatformRequirement
{
    /** System property set by the {@code platform-tests} profile: a missing display fails the test. */
    public static final String REQUIRED_PROPERTY = "lionengine.platform.required";

    /**
     * Requires what a platform test needs: skips the test without it, or fails it when the platform tests are
     * required.
     *
     * @param available {@code true} if the test can run.
     * @param reason Why it cannot, for the report.
     */
    public static void require(boolean available, String reason)
    {
        if (!available && Boolean.getBoolean(REQUIRED_PROPERTY))
        {
            Assertions.fail("Platform tests are required (" + REQUIRED_PROPERTY + ") but cannot run: " + reason);
        }
        Assumptions.assumeTrue(available, reason);
    }

    /**
     * Private constructor.
     */
    private PlatformRequirement()
    {
        throw new UnsupportedOperationException();
    }
}
