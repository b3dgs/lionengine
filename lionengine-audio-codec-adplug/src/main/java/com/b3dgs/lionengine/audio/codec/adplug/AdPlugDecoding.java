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
package com.b3dgs.lionengine.audio.codec.adplug;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.adplug.AdPlug;

/**
 * The checks of the decoder settings (ADR-0368).
 */
final class AdPlugDecoding
{
    /**
     * Checks the sample rate and frame limit of a decoder.
     *
     * @param sampleRate The output rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the rate is outside the range of AdPlug, or the limit is not positive.
     */
    static void checkSettings(int sampleRate, int maxFrames)
    {
        if (sampleRate < AdPlug.RATE_MIN || sampleRate > AdPlug.RATE_MAX)
        {
            throw new IllegalArgumentException("Sample rate out of [" + AdPlug.RATE_MIN + ", " + AdPlug.RATE_MAX + "]: "
                                               + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }

    /**
     * Checks an extension against those of AdPlug.
     *
     * @param extension The extension, without dot, case ignored.
     * @return The extension in lowercase.
     * @throws IllegalArgumentException If the extension is {@code null} or not one of AdPlug.
     * @throws UnsatisfiedLinkError If the AdPlug natives of the running system are missing.
     */
    static String extension(String extension)
    {
        if (extension == null)
        {
            throw new IllegalArgumentException("Extension must not be null");
        }
        final String lower = extension.toLowerCase(Locale.ROOT);
        if (!AdPlug.getExtensions().contains(lower))
        {
            throw new IllegalArgumentException("Extension not played by AdPlug: " + extension);
        }
        return lower;
    }

    /**
     * Checks and copies the companion files of a decoder.
     *
     * @param companions The files by name.
     * @return The copy, unmodifiable, the arrays copied too, in the order of the map.
     * @throws IllegalArgumentException If the map, a name or a file is {@code null}, there are more than
     *             {@link AdPlugDecoder#MAX_COMPANIONS} files, a name is empty, longer than
     *             {@link AdPlugDecoder#MAX_NAME} characters or holds a folder separator, or a file is empty or above
     *             {@link AdPlugDecoder#MAX_FILE_BYTES} bytes.
     */
    static Map<String, byte[]> companions(Map<String, byte[]> companions)
    {
        if (companions == null)
        {
            throw new IllegalArgumentException("Companions must not be null");
        }
        if (companions.size() > AdPlugDecoder.MAX_COMPANIONS)
        {
            throw new IllegalArgumentException("More than " + AdPlugDecoder.MAX_COMPANIONS + " companions: "
                                               + companions.size());
        }
        final Map<String, byte[]> copy = new LinkedHashMap<>();
        for (final Map.Entry<String, byte[]> companion : companions.entrySet())
        {
            final String name = companion.getKey();
            checkName(name);
            copy.put(name, checkData(name, companion.getValue()).clone());
        }
        return Collections.unmodifiableMap(copy);
    }

    /**
     * Checks the name of a companion file.
     *
     * @param name The name.
     * @throws IllegalArgumentException If the name is {@code null}, empty, too long or holds a folder separator.
     */
    private static void checkName(String name)
    {
        if (name == null)
        {
            throw new IllegalArgumentException("Companion name must not be null");
        }
        final boolean folder = name.indexOf('/') >= 0 || name.indexOf('\\') >= 0;
        if (name.isEmpty() || name.length() > AdPlugDecoder.MAX_NAME || folder)
        {
            throw new IllegalArgumentException("Companion name of 1 to " + AdPlugDecoder.MAX_NAME
                                               + " characters without folder expected: " + name);
        }
    }

    /**
     * Checks the bytes of a companion file.
     *
     * @param name The name, for the messages.
     * @param data The bytes.
     * @return The bytes.
     * @throws IllegalArgumentException If the bytes are {@code null}, empty or above the size limit.
     */
    private static byte[] checkData(String name, byte[] data)
    {
        if (data == null || data.length == 0 || data.length > AdPlugDecoder.MAX_FILE_BYTES)
        {
            throw new IllegalArgumentException("Companion " + name + " empty or above " + AdPlugDecoder.MAX_FILE_BYTES
                                               + " bytes");
        }
        return data;
    }

    /**
     * Private constructor.
     */
    private AdPlugDecoding()
    {
        throw new UnsupportedOperationException();
    }
}
