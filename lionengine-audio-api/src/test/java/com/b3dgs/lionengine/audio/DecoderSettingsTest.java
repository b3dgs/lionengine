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
package com.b3dgs.lionengine.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link DecoderSettings} (ADR-0473).
 */
final class DecoderSettingsTest
{
    /**
     * The default is 44,100 Hz and the frame limit of the other decoders.
     */
    @Test
    void testDefault()
    {
        assertEquals(44_100, DecoderSettings.DEFAULT.sampleRate());
        assertEquals(WavDecoder.DEFAULT_MAX_FRAMES, DecoderSettings.DEFAULT.maxFrames());
        assertSame(DecoderSettings.DEFAULT, PcmDecoding.checkSettings(DecoderSettings.DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> PcmDecoding.checkSettings(null));
    }

    /**
     * The rate goes from 8,000 to 96,000 Hz, the frame limit is positive.
     */
    @Test
    void testRange()
    {
        assertEquals(8_000, new DecoderSettings(8_000, 1).sampleRate());
        assertEquals(96_000, new DecoderSettings(96_000, 1).sampleRate());
        assertThrows(IllegalArgumentException.class, () -> new DecoderSettings(7_999, 1));
        assertThrows(IllegalArgumentException.class, () -> new DecoderSettings(96_001, 1));
        assertThrows(IllegalArgumentException.class, () -> new DecoderSettings(44_100, 0));
    }
}
