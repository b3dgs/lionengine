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

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

/**
 * The two messages of the handshake, pattern {@code NX} of the Noise Protocol Framework: the client sends a key made
 * for the occasion; the server answers with another one, then its own key, encrypted, and the proof that it holds it.
 */
final class Handshake
{
    /** Bytes of the message of the client. */
    static final int HELLO_BYTES = Curve.PUBLIC_BYTES;
    /** Bytes of the message of the server: a key, the key of the host encrypted, the proof. */
    static final int ANSWER_BYTES = 2 * Curve.PUBLIC_BYTES + 2 * Primitives.TAG_BYTES;

    /** Text both sides agree on, with the number of the session: another version of the layout is another text. */
    private static final String PROLOGUE = "LionEngine secure transport 1";
    /** Content of the messages, the engine sending none. */
    private static final byte[] NO_CONTENT = new byte[0];

    /**
     * Answers a client.
     *
     * @param host The key of the host.
     * @param nonce The number the client gave to the session.
     * @param hello The message of the client.
     * @return The session and the message to send.
     * @throws GeneralSecurityException If the message holds no key.
     */
    static Answer answer(HostKey host, long nonce, byte[] hello) throws GeneralSecurityException
    {
        return answer(host, Curve.generate(), nonce, hello);
    }

    /**
     * Answers a client.
     *
     * @param host The key of the host.
     * @param own The keys of the server made for this handshake.
     * @param nonce The number the client gave to the session.
     * @param hello The message of the client.
     * @return The session and the message to send.
     * @throws GeneralSecurityException If the message holds no key.
     */
    static Answer answer(HostKey host, KeyPair own, long nonce, byte[] hello) throws GeneralSecurityException
    {
        final PublicKey client = Curve.decode(hello, host.getParameters());
        final NoiseState state = begin(nonce, hello);
        final byte[] ownKey = Curve.encode(own.getPublic());
        state.mixHash(ownKey);
        state.mixKey(Curve.agree(own.getPrivate(), client));
        final byte[] hostKey = state.encrypt(host.getPublicKey());
        state.mixKey(Curve.agree(host.getPrivateKey(), client));
        final byte[] proof = state.encrypt(NO_CONTENT);
        final ByteBuffer message = ByteBuffer.allocate(ANSWER_BYTES);
        message.put(ownKey).put(hostKey).put(proof);
        return new Answer(state.split(nonce, false), message.array());
    }

    /**
     * Reads the answer of a server.
     *
     * @param own The keys of the client made for this handshake.
     * @param nonce The number of the session.
     * @param answer The message of the server.
     * @return The session and the fingerprint of the key the server holds.
     * @throws GeneralSecurityException If the message does not answer the one of the client.
     */
    static Proof finish(KeyPair own, long nonce, byte[] answer) throws GeneralSecurityException
    {
        final int hostEnd = answer.length - Primitives.TAG_BYTES;
        final byte[] serverKey = Arrays.copyOf(answer, Curve.PUBLIC_BYTES);
        final NoiseState state = begin(nonce, Curve.encode(own.getPublic()));
        state.mixHash(serverKey);
        state.mixKey(Curve.agree(own.getPrivate(), decode(serverKey, own)));
        final byte[] hostKey = state.decrypt(Arrays.copyOfRange(answer, Curve.PUBLIC_BYTES, hostEnd));
        state.mixKey(Curve.agree(own.getPrivate(), decode(hostKey, own)));
        state.decrypt(Arrays.copyOfRange(answer, hostEnd, answer.length));
        return new Proof(state.split(nonce, true), Fingerprints.of(hostKey));
    }

    /**
     * Starts the state from the message of the client, which has no encrypted part.
     *
     * @param nonce The number of the session.
     * @param hello The message.
     * @return The state.
     */
    private static NoiseState begin(long nonce, byte[] hello)
    {
        final byte[] text = PROLOGUE.getBytes(StandardCharsets.US_ASCII);
        final NoiseState state = new NoiseState(ByteBuffer.allocate(text.length + Long.BYTES)
                                                          .put(text)
                                                          .putLong(nonce)
                                                          .array());
        state.mixHash(hello);
        state.mixHash(NO_CONTENT);
        return state;
    }

    /**
     * Reads a key of the server.
     *
     * @param key The bytes.
     * @param own The keys of the client, on the same curve.
     * @return The key.
     * @throws GeneralSecurityException If no key.
     */
    private static PublicKey decode(byte[] key, KeyPair own) throws GeneralSecurityException
    {
        return Curve.decode(key, ((ECPublicKey) own.getPublic()).getParams());
    }

    /**
     * Private constructor.
     */
    private Handshake()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * What a server gets from a handshake.
     */
    static final class Answer
    {
        /** The session. */
        private final SecureSession session;
        /** The message to send. */
        private final byte[] message;

        /**
         * Creates the result.
         *
         * @param session The session.
         * @param message The message to send, owned by the result.
         */
        Answer(SecureSession session, byte[] message)
        {
            this.session = session;
            this.message = message;
        }

        /**
         * Returns the session.
         *
         * @return The session.
         */
        SecureSession session()
        {
            return session;
        }

        /**
         * Returns the message.
         *
         * @return The message to send, shared.
         */
        byte[] message()
        {
            return message;
        }
    }

    /**
     * What a client gets from a handshake.
     *
     * @param session The session.
     * @param fingerprint The fingerprint of the key the server holds.
     */
    record Proof(SecureSession session, String fingerprint)
    {
        // Values only.
    }
}
