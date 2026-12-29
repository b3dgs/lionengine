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
package com.b3dgs.lionengine.examples.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link TweenSequenceExample}: a banner that comes, stays and goes, and a prompt that blinks (REQ-DOC-001,
 * REQ-TWEEN-004).
 */
final class TweenSequenceExampleTest
{
    /**
     * The banner is in place after half a second, exactly, gone after two, and the prompt blinks twice a second.
     */
    @Test
    void testRun()
    {
        final TweenSequenceExample.Result expected = new TweenSequenceExample.Result(128,
                                                                                     32,
                                                                                     TweenSequenceExample.SHOWN_Y,
                                                                                     1.0,
                                                                                     TweenSequenceExample.HIDDEN_Y,
                                                                                     4);
        assertEquals(expected, TweenSequenceExample.run());
    }
}
