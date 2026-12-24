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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ParticleWindExample}: the smoke goes straight up in the calm and leans in the wind, and a quarter of it is
 * left over the dying fire (REQ-DOC-001, REQ-PART-007, REQ-PART-008).
 */
final class ParticleWindExampleTest
{
    /** Smoke over the whole fire. */
    private static final double WHOLE = ParticleWindExample.RATE * ParticleWindExample.LIFE;

    /**
     * Creates the test.
     */
    ParticleWindExampleTest()
    {
        super();
    }

    /**
     * Runs the example.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();

        final ParticleWindExample.Result result = ParticleWindExample.run(backend);

        assertEquals(0.0, result.calm(), 0.05);
        assertTrue(result.leaning() > 1.0, () -> "Leaning: " + result.leaning());
        assertTrue(result.leaning() < ParticleWindExample.WIND, () -> "Leaning: " + result.leaning());
        assertEquals(WHOLE, result.whole(), 1.0);
        assertEquals(WHOLE * ParticleWindExample.EMBERS, result.embers(), 1.0);
        assertFalse(backend.isAlive(1));
    }
}
