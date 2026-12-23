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
package com.b3dgs.lionengine.audio.codec.adlmidi;

import java.io.IOException;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.audio.AudioDecoder;
import com.b3dgs.lionengine.audio.AudioDecoderContract;
import com.b3dgs.lionengine.audio.DecoderSettings;
import com.b3dgs.lionengine.audio.PcmBuffer;

/**
 * The decoder contract on {@link AdlMidiDecoder} (ADR-0045, ADR-0369): the MIDI tune, its expected samples read through
 * a streaming source of another decoder.
 */
final class AdlMidiDecoderContractTest extends AudioDecoderContract
{
    /** The sound. */
    private static final byte[] SOUND = AdlMidiTestMusic.tone();
    /** The expected samples. */
    private static final PcmBuffer EXPECTED = stream(SOUND);

    /**
     * Decodes a sound through its streaming source.
     *
     * @param sound The sound.
     * @return Its samples.
     */
    private static PcmBuffer stream(byte[] sound)
    {
        try
        {
            return AdlMidiTestMusic.stream(new AdlMidiDecoder("mid").open(AdlMidiTestMusic.input(sound)));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    protected AudioDecoder createDecoder()
    {
        return new AdlMidiDecoder("mid");
    }

    @Override
    protected AudioDecoder createDecoder(int maxFrames)
    {
        return new AdlMidiDecoder("mid",
                                  AdlMidiDecoder.DEFAULT_BANK,
                                  AdlMidiEmulator.NUKED,
                                  new DecoderSettings(DecoderSettings.DEFAULT_SAMPLE_RATE, maxFrames));
    }

    @Override
    protected byte[] getSound()
    {
        return SOUND.clone();
    }

    @Override
    protected PcmBuffer getExpected()
    {
        return EXPECTED;
    }
}
