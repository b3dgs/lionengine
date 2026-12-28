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
package com.b3dgs.lionengine.classlib.web.javax.crypto.spec;

import java.util.Arrays;

import com.b3dgs.lionengine.classlib.web.java.security.TKey;

/**
 * {@code javax.crypto.spec.SecretKeySpec} in the browser: the bytes of a key.
 *
 * @since 11.0.0
 */
public class TSecretKeySpec implements TKey
{
    /** Bytes. */
    private final byte[] key;

    /**
     * Creates the key.
     *
     * @param key The array that holds the bytes.
     * @param offset The first index.
     * @param length The number of bytes.
     * @param algorithm The name of the algorithm, not used.
     */
    public TSecretKeySpec(byte[] key, int offset, int length, String algorithm)
    {
        super();
        this.key = Arrays.copyOfRange(key, offset, offset + length);
    }

    @Override
    public byte[] getEncoded()
    {
        return key.clone();
    }
}
