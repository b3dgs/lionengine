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

import java.util.Locale;

import com.b3dgs.adlmidi.AdlMidi;

/**
 * The checks of the decoder settings (ADR-0369).
 */
final class AdlMidiDecoding
{
    /**
     * Checks the sample rate and frame limit of a decoder.
     *
     * @param sampleRate The output rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the rate is outside the range of libADLMIDI, or the limit is not positive.
     */
    static void checkSettings(int sampleRate, int maxFrames)
    {
        if (sampleRate < AdlMidi.RATE_MIN || sampleRate > AdlMidi.RATE_MAX)
        {
            throw new IllegalArgumentException("Sample rate out of [" + AdlMidi.RATE_MIN + ", " + AdlMidi.RATE_MAX
                                               + "]: " + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }

    /**
     * Checks an emulator.
     *
     * @param emulator The emulator.
     * @return The emulator.
     * @throws IllegalArgumentException If the emulator is {@code null}.
     */
    static AdlMidiEmulator checkEmulator(AdlMidiEmulator emulator)
    {
        if (emulator == null)
        {
            throw new IllegalArgumentException("Emulator must not be null");
        }
        return emulator;
    }

    /**
     * Checks an extension against those of libADLMIDI.
     *
     * @param extension The extension, without dot, case ignored.
     * @return The extension in lowercase.
     * @throws IllegalArgumentException If the extension is {@code null} or not one of libADLMIDI.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    static String extension(String extension)
    {
        if (extension == null)
        {
            throw new IllegalArgumentException("Extension must not be null");
        }
        final String lower = extension.toLowerCase(Locale.ROOT);
        if (!AdlMidi.getExtensions().contains(lower))
        {
            throw new IllegalArgumentException("Extension not played by libADLMIDI: " + extension);
        }
        return lower;
    }

    /**
     * Checks the number of an embedded bank.
     *
     * @param bank The bank.
     * @return The bank.
     * @throws IllegalArgumentException If the bank is not one of {@link AdlMidiDecoder#getBanks()}.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    static int bank(int bank)
    {
        final int banks = AdlMidi.getBanks();
        if (bank < 0 || bank >= banks)
        {
            throw new IllegalArgumentException("Bank " + bank + " out of [0, " + (banks - 1) + ']');
        }
        return bank;
    }

    /**
     * Checks and copies a bank file.
     *
     * @param bankFile The bytes of the bank file.
     * @return The copy.
     * @throws IllegalArgumentException If the bytes are {@code null}, empty or above
     *             {@link AdlMidiDecoder#MAX_FILE_BYTES}.
     */
    static byte[] bankFile(byte[] bankFile)
    {
        if (bankFile == null || bankFile.length == 0 || bankFile.length > AdlMidiDecoder.MAX_FILE_BYTES)
        {
            throw new IllegalArgumentException("Bank file of 1 to " + AdlMidiDecoder.MAX_FILE_BYTES
                                               + " bytes expected");
        }
        return bankFile.clone();
    }

    /**
     * Private constructor.
     */
    private AdlMidiDecoding()
    {
        throw new UnsupportedOperationException();
    }
}
