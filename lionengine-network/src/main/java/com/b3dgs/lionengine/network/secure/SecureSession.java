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
package com.b3dgs.lionengine.network.secure;

import java.security.GeneralSecurityException;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Keys of a link once its handshake ended, one for each way: each datagram is encrypted with its number, which goes
 * with it since datagrams may be lost or come in another order.
 */
final class SecureSession
{
    /** Number the client gave to the session. */
    private final long nonce;
    /** Key of what is sent. */
    private final SecretKeySpec sendKey;
    /** Key of what is received. */
    private final SecretKeySpec receiveKey;
    /** Encryption of what is sent. */
    private final Cipher encryption = Primitives.createCipher();
    /** Decryption of what is received. */
    private final Cipher decryption = Primitives.createCipher();
    /** Numbers received. */
    private final ReplayWindow window = new ReplayWindow();
    /** Number of the next datagram sent. */
    private long counter;

    /**
     * Creates a session.
     *
     * @param nonce The number the client gave to it.
     * @param sendKey The key of what is sent.
     * @param receiveKey The key of what is received.
     */
    SecureSession(long nonce, byte[] sendKey, byte[] receiveKey)
    {
        this.nonce = nonce;
        this.sendKey = Primitives.createKey(sendKey);
        this.receiveKey = Primitives.createKey(receiveKey);
    }

    /**
     * Returns the number of the session.
     *
     * @return The number.
     */
    long getNonce()
    {
        return nonce;
    }

    /**
     * Returns what names the session in each datagram.
     *
     * @return The low half of its number.
     */
    int getId()
    {
        return (int) nonce;
    }

    /**
     * Encrypts a datagram.
     *
     * @param text The datagram.
     * @param size Its bytes.
     * @param encrypted Where to encrypt it.
     * @param into Gets the number, then the encrypted datagram.
     */
    void encrypt(byte[] text, int size, byte[] encrypted, NetWriter into)
    {
        final long number = counter;
        counter++;
        try
        {
            Primitives.start(encryption, Cipher.ENCRYPT_MODE, sendKey, number);
            final int length = encryption.doFinal(text, 0, size, encrypted, 0);
            into.writeLong(number);
            into.writeBytes(encrypted, 0, length);
        }
        catch (final GeneralSecurityException exception)
        {
            throw Primitives.missing(exception);
        }
    }

    /**
     * Decrypts a datagram.
     *
     * @param from The reader, at the number.
     * @param encrypted Where to put the encrypted datagram.
     * @param text Gets the datagram.
     * @return Its bytes, or {@code -1} if it is not authentic or came already.
     */
    int decrypt(NetReader from, byte[] encrypted, byte[] text)
    {
        final long number = from.readLong();
        final int length = from.getRemaining();
        int size = -1;
        if (length >= Primitives.TAG_BYTES && window.isNew(number))
        {
            from.readBytes(encrypted, 0, length);
            size = open(number, encrypted, length, text);
        }
        if (size >= 0)
        {
            window.accept(number);
        }
        return size;
    }

    /**
     * Decrypts bytes.
     *
     * @param number The number of the datagram.
     * @param encrypted The bytes.
     * @param length Their count.
     * @param text Gets the datagram.
     * @return Its bytes, or {@code -1} if not authentic.
     */
    // Dropped and counted, as anyone can send one: nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    private int open(long number, byte[] encrypted, int length, byte[] text)
    {
        int size;
        try
        {
            Primitives.start(decryption, Cipher.DECRYPT_MODE, receiveKey, number);
            size = decryption.doFinal(encrypted, 0, length, text, 0);
        }
        catch (final GeneralSecurityException exception)
        {
            // Anyone can send such a datagram: it is dropped and counted, as a corrupted one.
            size = -1;
        }
        return size;
    }
}
