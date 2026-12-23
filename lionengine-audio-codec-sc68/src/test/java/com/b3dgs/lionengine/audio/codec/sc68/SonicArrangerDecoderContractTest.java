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
package com.b3dgs.lionengine.audio.codec.sc68;

import java.io.IOException;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.audio.AudioDecoder;
import com.b3dgs.lionengine.audio.AudioDecoderContract;
import com.b3dgs.lionengine.audio.DecoderSettings;
import com.b3dgs.lionengine.audio.PcmBuffer;

/**
 * The decoder contract on {@link SonicArrangerDecoder} (ADR-0045, ADR-0358): a module with the stand-in player, whose
 * subsong 1 plays the square wave of the tone as long as track 1 of the tone, so it decodes to the samples of the tone
 * decoded by {@link Sc68Decoder}.
 */
final class SonicArrangerDecoderContractTest extends AudioDecoderContract
{
    /** The sound: the module with its player. */
    private static final byte[] SOUND = Sc68TestMusic.withPlayer(Sc68TestMusic.player(), Sc68TestMusic.twoSubsongs());
    /** The expected samples: the tone. */
    private static final PcmBuffer EXPECTED = tone();

    /**
     * Decodes track 1 of the tone.
     *
     * @return Its samples.
     */
    private static PcmBuffer tone()
    {
        try
        {
            return new Sc68Decoder().decode(Sc68TestMusic.input(Sc68TestMusic.tone()));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    protected AudioDecoder createDecoder()
    {
        return new SonicArrangerDecoder();
    }

    @Override
    protected AudioDecoder createDecoder(int maxFrames)
    {
        final DecoderSettings settings = new DecoderSettings(DecoderSettings.DEFAULT_SAMPLE_RATE, maxFrames);
        return new SonicArrangerDecoder(new byte[0], settings);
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
