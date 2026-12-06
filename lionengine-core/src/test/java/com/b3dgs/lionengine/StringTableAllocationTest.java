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

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Allocation measure of {@link StringTable}: reading and formatting texts and plural forms, through a fallback,
 * allocate nothing (REQ-L10N-003, REQ-PERF-001, ADR-0030, ADR-0200).
 */
final class StringTableAllocationTest
{
    /** Measured formats of a round. */
    private static final int FORMATS = 10_000;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    StringTableAllocationTest()
    {
        super();
    }

    /**
     * Rounds of formats into a builder of enough capacity, with an argument array kept by the caller, allocate nothing
     * in steady state, measured by {@link AllocationMeasure}.
     */
    @Test
    void testFormatAllocatesNothing()
    {
        final StringTable english = new StringTableBuilder("en").put("score", "{0}: {1}")
                                                                .putPlural("coins", PluralCategory.ONE, "{n} coin")
                                                                .putPlural("coins", PluralCategory.OTHER, "{n} coins")
                                                                .build();
        final StringTable table = new StringTableBuilder("ru").put("start", "Start {{0}}")
                                                              .build()
                                                              .withFallback(english);
        final StringBuilder target = new StringBuilder(64);
        final CharSequence[] arguments =
        {
            "Ann", "12"
        };
        final long[] length = new long[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            long sum = 0L;
            for (int i = 0; i < FORMATS; i++)
            {
                target.setLength(0);
                table.append(target, "start");
                table.append(target, "score", arguments);
                table.appendPlural(target, "coins", i);
                sum += target.length() + table.get("start").length() + table.getPlural("coins", i).length();
            }
            length[0] = sum;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(length[0] > 0L);
    }
}
