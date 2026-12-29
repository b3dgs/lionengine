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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPrivateKeySpec;
import java.util.Arrays;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Test {@link Handshake} against messages computed by another implementation of the Noise Protocol Framework, the
 * Python package {@code noiseprotocol} 0.3.1 with the curve P-256 of the package {@code cryptography} (REQ-NET-022,
 * ADR-0613).
 */
final class HandshakeTest
{
    /** Number of the session. */
    private static final long NONCE = 0x0123456789ABCDEFL;
    /** Public key of the client, its private key being {@code 0x11} repeated. */
    private static final String CLIENT = "040217e617f0b6443928278f96999e69a23a4f2c152bdf6d6cdf66e5b80282d4ed"
                                         + "194a7debcb97712d2dda3ca85aa8765a56f45fc758599652f2897c65306e5794";
    /** Public key of the server for the handshake, its private key being {@code 0x22} repeated. */
    private static final String SERVER = "04d65a93977caa3d1b081852ff57a79e465f1660577304baead505dd3a48589cf3"
                                         + "50185e895372df6221ea3a137557e473fddb6755f05bd507c3c533fce9c91285";
    /** Public key of the host, its private key being {@code 0x33} repeated. */
    private static final String HOST = "0451a7580833898ea1b183cbd7350a4099078c6ef1c1e18e970cd7683035f25e7d"
                                       + "0110522712b0b5a7cff081685486984a94e6831edac46e7360fa9d834a7a81a1";
    /** Message of the server. */
    private static final String ANSWER = SERVER
                                         + "20feafe8ad226006ac27507b18f284801af00b2afd2c4da296c47f3dd149593d"
                                         + "93c586e1bc1be35cbc9eeef4d70905058fc64c91133aa20cb274f2182a79f291"
                                         + "f098544d884a8ef08bd01cb94ec0c8d265"
                                         + "e11748a788f559ecda8ba247ff518b27";

    /**
     * Creates the keys of a private key made of one repeated byte.
     *
     * @param repeated The byte, in hexadecimal.
     * @param publicKey The public key.
     * @return The keys.
     * @throws GeneralSecurityException If refused.
     */
    private static KeyPair keys(String repeated, String publicKey) throws GeneralSecurityException
    {
        final ECParameterSpec curve = ((ECPublicKey) Curve.generate().getPublic()).getParams();
        final BigInteger secret = new BigInteger(repeated.repeat(Primitives.HASH_BYTES), 16);
        final ECPrivateKey key = (ECPrivateKey) KeyFactory.getInstance(Curve.ALGORITHM)
                                                          .generatePrivate(new ECPrivateKeySpec(secret, curve));
        return new KeyPair(Curve.decode(hex(publicKey), curve), key);
    }

    /**
     * Reads bytes.
     *
     * @param text The hexadecimal text.
     * @return The bytes.
     */
    private static byte[] hex(String text)
    {
        return HexFormat.of().parseHex(text);
    }

    /**
     * Creates the host of the reference.
     *
     * @return The key.
     * @throws GeneralSecurityException If refused.
     */
    private static HostKey host() throws GeneralSecurityException
    {
        final byte[] secret = keys("33", HOST).getPrivate().getEncoded();
        final byte[] encoded = new byte[1 + Curve.PUBLIC_BYTES + secret.length];
        encoded[0] = 1;
        System.arraycopy(hex(HOST), 0, encoded, 1, Curve.PUBLIC_BYTES);
        System.arraycopy(secret, 0, encoded, 1 + Curve.PUBLIC_BYTES, secret.length);
        return HostKey.decode(encoded);
    }

    /**
     * Encrypts a text.
     *
     * @param session The session.
     * @param text The text.
     * @return The number of the datagram and its encrypted bytes, in hexadecimal.
     */
    private static String encrypt(SecureSession session, String text)
    {
        final NetWriter writer = new NetWriter(100);
        session.encrypt(text.getBytes(StandardCharsets.US_ASCII),
                        text.length(),
                        new byte[100],
                        writer);
        return HexFormat.of().formatHex(Wiretap.bytes(writer));
    }

    /**
     * Decrypts a datagram.
     *
     * @param session The session.
     * @param datagram The number and the encrypted bytes, in hexadecimal.
     * @return The text, {@code null} if refused.
     */
    private static String decrypt(SecureSession session, String datagram)
    {
        final byte[] bytes = hex(datagram);
        final NetReader reader = new NetReader(100);
        reader.load(bytes, 0, bytes.length);
        final byte[] text = new byte[100];
        final int size = session.decrypt(reader, new byte[100], text);
        return size < 0 ? null : new String(text, 0, size, StandardCharsets.US_ASCII);
    }

    /**
     * Both sides give the messages of the reference, byte for byte, and the same keys.
     *
     * @throws GeneralSecurityException If a message is refused.
     */
    @Test
    void testReference() throws GeneralSecurityException
    {
        final HostKey host = host();
        final Handshake.Answer answer = Handshake.answer(host, keys("22", SERVER), NONCE, hex(CLIENT));

        assertArrayEquals(hex(ANSWER), answer.message());

        final Handshake.Proof proof = Handshake.finish(keys("11", CLIENT), NONCE, hex(ANSWER));

        assertEquals(host.getFingerprint(), proof.fingerprint());
        assertEquals(NONCE, proof.session().getNonce());

        final String first = encrypt(proof.session(), "first");
        final String second = encrypt(proof.session(), "second");

        assertEquals("000000000000000017e85e1ab9d4b404e01fe98549fba000ee7782bc9d", first);
        assertEquals("000000000000000130bdd5268dd95129eb5580a48e473813188c29687ec0", second);
        assertEquals("second", decrypt(answer.session(), second));
        assertEquals("first", decrypt(answer.session(), first));

        final String reply = encrypt(answer.session(), "reply");

        assertEquals("0000000000000000b84d7726901157bd7af07293bf66d24deac1f4a0aa", reply);
        assertEquals("reply", decrypt(proof.session(), reply));
    }

    /**
     * A message changed anywhere is refused: the key of the handshake, the key of the host, the proof.
     *
     * @param index The byte changed.
     * @throws GeneralSecurityException If the keys are refused.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 40, 64, 65, 100, 145, 146, 161
    })
    void testChanged(int index) throws GeneralSecurityException
    {
        final byte[] answer = hex(ANSWER);
        answer[index] ^= 1;
        final KeyPair client = keys("11", CLIENT);

        assertThrows(GeneralSecurityException.class, () -> Handshake.finish(client, NONCE, answer));
    }

    /**
     * An answer to another session, or to another client, is refused.
     *
     * @throws GeneralSecurityException If the keys are refused.
     */
    @Test
    void testAnotherHandshake() throws GeneralSecurityException
    {
        final KeyPair client = keys("11", CLIENT);
        final KeyPair other = Curve.generate();
        final byte[] answer = hex(ANSWER);

        assertThrows(GeneralSecurityException.class, () -> Handshake.finish(client, NONCE + 1L, answer));
        assertThrows(GeneralSecurityException.class, () -> Handshake.finish(other, NONCE, answer));
    }

    /**
     * A key that is no point of the curve is refused before any agreement.
     *
     * @throws GeneralSecurityException If the host is refused.
     */
    @Test
    void testInvalidPoint() throws GeneralSecurityException
    {
        final HostKey host = host();
        final byte[] moved = hex(CLIENT);
        moved[Curve.PUBLIC_BYTES - 1] ^= 1;
        final byte[] compressed = hex(CLIENT);
        compressed[0] = 2;
        final byte[] beyond = new byte[Curve.PUBLIC_BYTES];
        Arrays.fill(beyond, (byte) 0xFF);
        beyond[0] = 4;
        final byte[] zero = new byte[Curve.PUBLIC_BYTES];
        zero[0] = 4;

        for (final byte[] key : new byte[][]
        {
            moved, compressed, beyond, zero
        })
        {
            assertThrows(GeneralSecurityException.class, () -> Handshake.answer(host, NONCE, key));
        }
    }
}
