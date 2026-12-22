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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ManualLoopDriver} against the {@link LoopDriver} contract.
 */
final class ManualLoopDriverTest extends LoopDriverContract
{
    @Override
    protected LoopDriver createDriver()
    {
        return new ManualLoopDriver();
    }

    /**
     * The driver records iterations and requests.
     */
    @Test
    void testRecords()
    {
        final ManualLoopDriver driver = new ManualLoopDriver();
        driver.iterate();
        driver.iterate();
        driver.pause();
        driver.setTimeScale(0.5);

        assertEquals(2, driver.getIterationCount());
        assertTrue(driver.isPauseRequested());
        assertEquals(0.5, driver.getTimeScale());
        assertFalse(driver.isStopRequested());

        assertEquals(0, driver.getLagDropCount());

        driver.resume();
        driver.dropLag();
        driver.stop();
        assertEquals(1, driver.getLagDropCount());
        assertFalse(driver.isPauseRequested());
        assertTrue(driver.isStopRequested());
    }
}
