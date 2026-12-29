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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.zip.CRC32;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ConnectionStats;
import com.b3dgs.lionengine.network.Discovery;
import com.b3dgs.lionengine.network.DropCause;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.ServerInfo;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.secure.HostKey;
import com.b3dgs.lionengine.network.secure.HostVerifier;
import com.b3dgs.lionengine.network.secure.SecureServerTransport;
import com.b3dgs.lionengine.network.secure.SecureState;
import com.b3dgs.lionengine.network.secure.SecureTransport;

/**
 * Runs the wire code path of {@code network} on Android API 26 (ADR-0039, ADR-0044, ADR-0100): the exact big-endian
 * bytes of every value type, the varint and zigzag forms at the edges of the {@code int} and {@code long} ranges,
 * {@code float} and {@code double} with their raw bits (a NaN payload kept), UTF-8 strings with two-, three- and
 * four-byte sequences through {@code Character.isSurrogate} and {@code new String(bytes, UTF_8)}, the strict refusals
 * (overlong, surrogate code point, cut sequence, varint too long or not in its shortest form, boolean byte), the read
 * past the end and the sticky failure, and the salted CRC32 of the reference packet with {@code java.util.zip.CRC32},
 * also with another protocol id and version. The packet header codec itself is package-private pure Java over these
 * calls and is run on the JVM. Expected values are the ones of the JVM tests of {@code lionengine-network}
 * (NetWriterTest, NetReaderTest, PacketCodecTest).
 *
 * <p>
 * Transports (ADR-0101): IP literals parsed without lookup and formatted as RFC 5952 states, the
 * IPv4-mapped form turned into IPv4 by {@code InetAddress.getByAddress}; two {@code UdpTransport} on {@code 127.0.0.1}
 * and one on the wildcard address through the {@code DatagramChannel} calls of API 1 ({@code open()},
 * {@code socket().bind}, {@code configureBlocking(false)}, {@code send}, {@code receive}) and the {@code Buffer}
 * methods {@code clear}, {@code limit} and {@code position}, with the sender reported, the same instance for a known
 * sender and an oversized datagram dropped and counted; a {@code LoopbackNetwork} delivering at the next poll; a
 * {@code ConditionedTransport} on a controlled time, its exact latency, and its arrivals for a seed equal to the JVM
 * ones (the {@code RandomSource} draws and the rounding of the delays). The application declares
 * {@code android.permission.INTERNET}.
 * </p>
 *
 * <p>
 * Sessions (ADR-0103): {@code new SecureRandom()} of the platform, self-seeded, giving distinct
 * values; a {@code NetworkServer} and {@code NetworkClient} created with their public constructors, so that their
 * session tokens and nonces come from {@code SecureRandom}, joining over a loopback network on a controlled time
 * (acceptance, a name taken ignoring case with {@code Locale.ROOT}, keepalives, statistics, a graceful leave) and over
 * UDP on {@code 127.0.0.1}.
 * </p>
 *
 * <p>
 * Discovery (ADR-0110): a server answering the information requests of a {@code Discovery} over a
 * loopback network on a controlled time (broadcast and known address), over UDP on {@code 127.0.0.1}, and through a
 * real broadcast to {@code 255.255.255.255} from {@code UdpTransport.openBroadcast()} ({@code socket().setBroadcast} on
 * the wildcard address) to a server bound to the wildcard address, which receives the copy of the broadcast that
 * the system delivers locally.
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class NetworkTest
{
    /** Capacity of the test buffers. */
    private static final int CAPACITY = 256;
    /** Reference packet of PacketCodecTest, checksum computed independently with Python zlib.crc32. */
    private static final String REFERENCE = "BD934EBF" + "05" + "0123456789ABCDEF" + "1234" + "FFFF" + "80000001"
                                            + "AC02" + "0A4C696F6E456E67696E65";
    /** Longest wait for a UDP datagram, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Pause between two polls, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Local IPv4 loopback address. */
    private static final String LOOPBACK = "127.0.0.1";
    /** Nanoseconds per millisecond. */
    private static final long MILLIS = 1_000_000L;
    /** Values drawn from {@code SecureRandom}. */
    private static final int RANDOM_VALUES = 1000;
    /** Game id of the session tests. */
    private static final String GAME = "test:arena";
    /** One step at 60 Hz, in nanoseconds. */
    private static final long STEP = 16_666_667L;
    /** Steps of one second at 60 Hz. */
    private static final int SECOND = 60;
    /** CRC32 of the arrivals of the conditioned scenario, computed on the JVM. */
    private static final int CONDITIONED_ARRIVALS = 0x7381_142C;

    /**
     * Returns bytes from their hexadecimal form.
     *
     * @param hex The bytes, two hexadecimal digits each.
     * @return The bytes.
     */
    private static byte[] hex(String hex)
    {
        final byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return bytes;
    }

    /**
     * Returns a string from its UTF-16 code units, unpaired surrogates included.
     *
     * @param units The code units.
     * @return The string.
     */
    private static String text(int... units)
    {
        final char[] chars = new char[units.length];
        for (int i = 0; i < units.length; i++)
        {
            chars[i] = (char) units[i];
        }
        return new String(chars);
    }

    /**
     * Returns the bytes written, read back one by one through a reader.
     *
     * @param writer The writer.
     * @return The bytes written.
     */
    private static byte[] written(NetWriter writer)
    {
        final NetReader reader = new NetReader(writer.getCapacity());
        reader.load(writer);
        final byte[] bytes = new byte[writer.getSize()];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = reader.readByte();
        }
        return bytes;
    }

    /**
     * Returns a reader loaded with bytes.
     *
     * @param data The bytes, in hexadecimal.
     * @return The reader.
     */
    private static NetReader reader(String data)
    {
        final byte[] bytes = hex(data);
        final NetReader reader = new NetReader(bytes.length + 1);
        reader.load(bytes, 0, bytes.length);
        return reader;
    }

    /**
     * Returns the salted checksum of a packet.
     *
     * @param id The protocol id.
     * @param version The protocol version.
     * @param packet The packet, checksum first.
     * @return The checksum.
     */
    private static int checksum(int id, int version, byte[] packet)
    {
        final NetWriter salt = new NetWriter(8);
        salt.writeInt(id);
        salt.writeInt(version);
        final CRC32 crc = new CRC32();
        crc.update(written(salt), 0, 8);
        crc.update(packet, 4, packet.length - 4);
        return (int) crc.getValue();
    }

    /**
     * Fixed-size values are written big-endian with their exact bits, and read back.
     */
    @Test
    public void testFixedValues()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) -2);
        writer.writeBoolean(true);
        writer.writeBoolean(false);
        writer.writeInt(0x01020304);
        writer.writeLong(0x0102030405060708L);
        writer.writeFloat(Float.intBitsToFloat(0x7FC12345));
        writer.writeDouble(Double.longBitsToDouble(0x7FF8000012345678L));
        writer.writeDouble(-0.0);

        assertArrayEquals(hex("FE0100" + "01020304" + "0102030405060708" + "7FC12345" + "7FF8000012345678"
                              + "8000000000000000"),
                          written(writer));

        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);

        assertEquals(-2, reader.readByte());
        assertTrue(reader.readBoolean());
        assertFalse(reader.readBoolean());
        assertEquals(0x01020304, reader.readInt());
        assertEquals(0x0102030405060708L, reader.readLong());
        assertEquals(0x7FC12345, Float.floatToRawIntBits(reader.readFloat()));
        assertEquals(0x7FF8000012345678L, Double.doubleToRawLongBits(reader.readDouble()));
        assertEquals(0x8000000000000000L, Double.doubleToRawLongBits(reader.readDouble()));
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * Varints and zigzag at the edges of the ranges, with the bytes of the JVM tests.
     */
    @Test
    public void testVarints()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeVarInt(300);
        writer.writeVarInt(-1);
        writer.writeVarInt(Integer.MIN_VALUE);
        writer.writeSignedVarInt(-65);
        writer.writeSignedVarInt(Integer.MAX_VALUE);
        writer.writeVarLong(-1L);
        writer.writeSignedVarLong(Long.MIN_VALUE);

        assertArrayEquals(hex("AC02" + "FFFFFFFF0F" + "8080808008" + "8101" + "FEFFFFFF0F" + "FFFFFFFFFFFFFFFFFF01"
                              + "FFFFFFFFFFFFFFFFFF01"),
                          written(writer));

        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);

        assertEquals(300, reader.readVarInt());
        assertEquals(-1, reader.readVarInt());
        assertEquals(Integer.MIN_VALUE, reader.readVarInt());
        assertEquals(-65, reader.readSignedVarInt());
        assertEquals(Integer.MAX_VALUE, reader.readSignedVarInt());
        assertEquals(-1L, reader.readVarLong());
        assertEquals(Long.MIN_VALUE, reader.readSignedVarLong());
        assertFalse(reader.hasFailed());
    }

    /**
     * Strings: the UTF-8 byte count, then the bytes; read back with the JDK decoder after the strict check.
     */
    @Test
    public void testStrings()
    {
        final String value = text(0x41, 0xE9, 0x20AC, 0xD83D, 0xDE00);
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeString(value, 5);
        writer.writeString("", 0);

        assertArrayEquals(hex("0A41C3A9E282ACF09F9880" + "00"), written(writer));

        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);

        assertEquals(value, reader.readString(5));
        assertEquals("", reader.readString(0));
        assertFalse(reader.hasFailed());

        reader.load(writer);

        assertEquals("", reader.readString(4));
        assertTrue(reader.hasFailed());
        assertThrows(IllegalArgumentException.class, () -> writer.writeString(text(0x61, 0xD83D), 8));
        assertThrows(IllegalArgumentException.class, () -> writer.writeString("abc", 2));
    }

    /**
     * Malformed UTF-8 fails without exception: overlong, surrogate code point, above {@code U+10FFFF}, cut.
     */
    @Test
    public void testMalformedStrings()
    {
        final String[] malformed =
        {
            "0180", "02C080", "03E08080", "03EDA080", "04F4908080", "02E282", "03F09F98", "01FF"
        };
        for (final String data : malformed)
        {
            final NetReader reader = reader(data);

            assertEquals(data, "", reader.readString(8));
            assertTrue(data, reader.hasFailed());
        }
        assertEquals(text(0xD7FF), reader("03ED9FBF").readString(1));
        assertEquals(text(0xDBFF, 0xDFFF), reader("04F48FBFBF").readString(2));
    }

    /**
     * A read past the end, a varint too long or not in its shortest form and a boolean byte other than 0 or 1 fail;
     * the failure is sticky until the next load; a codec can fail the reader.
     */
    @Test
    public void testFailures()
    {
        final NetReader reader = reader("010203");

        assertEquals(0, reader.readInt());
        assertTrue(reader.hasFailed());
        assertEquals(0, reader.readByte());

        reader.load(hex("05"), 0, 1);

        assertFalse(reader.hasFailed());
        assertEquals(5, reader.readByte());

        reader.fail();

        assertTrue(reader.hasFailed());

        final String[] varints =
        {
            "8000", "8080808010", "FFFFFFFF8F01", "80"
        };
        for (final String data : varints)
        {
            final NetReader varint = reader(data);

            assertEquals(data, 0, varint.readVarInt());
            assertTrue(data, varint.hasFailed());
        }
        final NetReader varLong = reader("FFFFFFFFFFFFFFFFFF02");

        assertEquals(0L, varLong.readVarLong());
        assertTrue(varLong.hasFailed());

        final NetReader bool = reader("02");

        assertFalse(bool.readBoolean());
        assertTrue(bool.hasFailed());
        assertThrows(IllegalArgumentException.class, () -> new NetWriter(0).getCapacity());
        assertThrows(IllegalArgumentException.class, () -> new NetWriter(1).writeInt(1));
    }

    /**
     * The salted CRC32 of the reference packet, written field by field, matches the independent value, and differs
     * with another protocol id or version.
     */
    @Test
    public void testChecksum()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeInt(0);
        writer.writeByte((byte) 5);
        writer.writeLong(0x0123456789ABCDEFL);
        writer.writeByte((byte) 0x12);
        writer.writeByte((byte) 0x34);
        writer.writeByte((byte) 0xFF);
        writer.writeByte((byte) 0xFF);
        writer.writeInt(0x80000001);
        writer.writeVarInt(300);
        writer.writeString("LionEngine", 16);
        final byte[] packet = written(writer);

        assertEquals(0xBD934EBF, checksum(0x4C494F4E, 1, packet));
        assertEquals(0x720D5977, checksum(0x4C494F4F, 1, packet));
        assertEquals(0xAEBB77CC, checksum(0x4C494F4E, 2, packet));

        final byte[] reference = hex(REFERENCE);
        System.arraycopy(reference, 0, packet, 0, 4);

        assertArrayEquals(reference, packet);
    }

    /**
     * Polls a transport until a datagram arrives.
     *
     * @param transport The transport.
     * @param into The reader.
     * @return The sender, {@code null} if nothing arrived before the timeout.
     */
    private static NetAddress receive(Transport transport, NetReader into)
    {
        NetAddress sender = transport.poll(into);
        final long start = System.nanoTime();
        while (sender == null && System.nanoTime() - start < TIMEOUT)
        {
            LockSupport.parkNanos(PAUSE);
            sender = transport.poll(into);
        }
        return sender;
    }

    /**
     * Runs the conditioned scenario: 2,000 datagrams, one per millisecond, to a receiver with latency, jitter, loss,
     * duplication and reordering, polled every millisecond on a controlled time.
     *
     * @return The CRC32 of the arrivals, each as its poll time in milliseconds then its index.
     */
    private static int conditionedArrivals()
    {
        final long[] now = new long[1];
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport sender = network.open(UdpTransport.EPHEMERAL_PORT);
        final NetworkConditions conditions = new NetworkConditions(0.05, 0.02, 0.1, 0.05, 0.05, 11L);
        final Transport receiver = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), conditions, time);
        final NetWriter writer = new NetWriter(Integer.BYTES);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetWriter log = new NetWriter(Integer.BYTES * 2);
        final CRC32 crc = new CRC32();
        for (int millis = 0; millis < 3000; millis++)
        {
            if (millis < 2000)
            {
                writer.clear();
                writer.writeInt(millis);
                sender.send(writer, receiver.getLocalAddress());
            }
            while (receiver.poll(reader) != null)
            {
                log.clear();
                log.writeInt(millis);
                log.writeInt(reader.readInt());
                crc.update(written(log), 0, Integer.BYTES * 2);
            }
            now[0] += MILLIS;
        }
        receiver.close();
        sender.close();
        return (int) crc.getValue();
    }

    /**
     * IP literals are parsed without lookup and formatted as RFC 5952 states; an IPv4-mapped literal gives the IPv4
     * address.
     */
    @Test
    public void testAddresses()
    {
        assertEquals("2001:db8::1", NetAddress.parse("2001:0DB8:0:0:0:0:0:1", UdpTransport.DEFAULT_PORT).getHost());
        assertEquals("[::1]:19880", NetAddress.parse("::1", UdpTransport.DEFAULT_PORT).toString());
        assertEquals("192.0.2.1:0", NetAddress.parse("::ffff:192.0.2.1", 0).toString());
        assertEquals(NetAddress.parse(LOOPBACK, UdpTransport.DEFAULT_PORT),
                     NetAddress.parse("::ffff:127.0.0.1", UdpTransport.DEFAULT_PORT));
        assertThrows(IllegalArgumentException.class, () -> NetAddress.parse("localhost", UdpTransport.DEFAULT_PORT));
    }

    /**
     * Two UDP transports on {@code 127.0.0.1} exchange datagrams, each sender reported as the local address of the
     * other and as the same instance when seen again; a datagram above the maximum payload of the receiver is dropped
     * and counted; a transport on the wildcard address receives on the loopback address.
     */
    @Test
    public void testUdpTransport()
    {
        try (Transport a = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.HIGHEST_MAX_PAYLOAD);
             Transport b = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.LOWEST_MAX_PAYLOAD);
             Transport wildcard = UdpTransport.open(UdpTransport.EPHEMERAL_PORT))
        {
            final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);
            final NetWriter writer = new NetWriter(Integer.BYTES);
            writer.writeInt(42);

            a.send(writer, b.getLocalAddress());
            final NetAddress sender = receive(b, reader);
            assertEquals(a.getLocalAddress(), sender);
            assertEquals(42, reader.readInt());
            b.send(writer, sender);
            assertEquals(b.getLocalAddress(), receive(a, reader));
            a.send(writer, b.getLocalAddress());
            assertSame(sender, receive(b, reader));

            final NetWriter large = new NetWriter(1000);
            while (large.getRemaining() > 0)
            {
                large.writeByte((byte) 1);
            }
            a.send(large, b.getLocalAddress());
            a.send(writer, b.getLocalAddress());
            assertEquals(a.getLocalAddress(), receive(b, reader));
            assertEquals(Integer.BYTES, reader.getSize());
            assertEquals(1, b.getOversizedDrops());

            a.send(writer, NetAddress.parse(LOOPBACK, wildcard.getLocalAddress().getPort()));
            assertEquals(a.getLocalAddress(), receive(wildcard, reader));
            assertEquals(0, a.getSendFailures());
        }
    }

    /**
     * A loopback network delivers at the next poll; a conditioned transport delays by its latency exactly, and gives
     * the arrivals of the JVM for the same seed and times.
     */
    @Test
    public void testLoopbackConditioned()
    {
        final long[] now = new long[1];
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport a = network.open(UdpTransport.EPHEMERAL_PORT);
        final Transport b = network.open(UdpTransport.DEFAULT_PORT);
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.0, 0.0, 0.0, 0.0, 1L);
        final Transport c = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), conditions, time);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetWriter writer = new NetWriter(Integer.BYTES);
        writer.writeInt(7);

        a.send(writer, b.getLocalAddress());
        assertEquals("[100::]:49152", b.poll(reader).toString());
        assertEquals(7, reader.readInt());
        assertNull(b.poll(reader));

        a.send(writer, c.getLocalAddress());
        assertNull(c.poll(reader));
        now[0] += 100 * MILLIS - 1L;
        assertNull(c.poll(reader));
        now[0] += 1L;
        assertEquals(a.getLocalAddress(), c.poll(reader));

        assertEquals(CONDITIONED_ARRIVALS, conditionedArrivals());
    }

    /**
     * {@code new SecureRandom()} works without seeding and gives distinct values.
     */
    @Test
    public void testSecureRandom()
    {
        final SecureRandom random = new SecureRandom();
        final Set<Long> values = new HashSet<>();
        for (int i = 0; i < RANDOM_VALUES; i++)
        {
            values.add(Long.valueOf(random.nextLong()));
        }
        assertEquals(RANDOM_VALUES, values.size());
        assertTrue(random.getAlgorithm().length() > 0);
        assertTrue(new SecureRandom().nextLong() != new SecureRandom().nextLong());
    }

    /**
     * A server and clients created with their public constructors join over a loopback network on a controlled time:
     * acceptance, a name taken ignoring case, keepalives in both directions, statistics, and a graceful leave.
     */
    @Test
    public void testLoopbackSession()
    {
        final long[] now = new long[1];
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        final NetAddress address = transport.getLocalAddress();
        final NetworkClient ann = new NetworkClient(new ClientConfig(address, "Ann", GAME, 1),
                                                    network.open(UdpTransport.EPHEMERAL_PORT),
                                                    time);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Device", GAME, 1), transport, time);
             NetworkClient other = new NetworkClient(new ClientConfig(address, "ANN", GAME, 1),
                                                     network.open(UdpTransport.EPHEMERAL_PORT),
                                                     time))
        {
            final String[] refusal = new String[1];
            other.addConnectionListener(new ConnectionListener()
            {
                @Override
                public void onRejected(RejectReason reason, String text)
                {
                    refusal[0] = reason.name();
                }
            });
            ann.connect();
            other.connect();
            for (int i = 0; i < SECOND; i++)
            {
                now[0] += STEP;
                server.update();
                ann.update();
                other.update();
            }
            assertEquals(ConnectionState.CONNECTED, ann.getState());
            assertEquals(1, ann.getPlayerId());
            assertEquals("Device", ann.getServerName());
            assertEquals("NAME_TAKEN", refusal[0]);
            final ConnectionStats stats = server.getStats(1);
            assertTrue(stats.getRoundTrip() > 0.0);
            assertEquals(0.0, stats.getPacketLoss(), 0.0);
            assertTrue(ann.getStats().getSentBytesPerSecond() > 0.0);
            assertEquals(0, stats.getDrops(DropCause.TOKEN));

            ann.close();
            now[0] += STEP;
            server.update();
            assertEquals(0, server.getConnectionCount());
            assertEquals(2, server.getDrops(DropCause.ADDRESS));
        }
        finally
        {
            ann.close();
        }
    }

    /**
     * A client joins a server over UDP on {@code 127.0.0.1}.
     */
    @Test
    public void testUdpSession()
    {
        final Clock time = System::nanoTime;
        final Transport transport = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Device", GAME, 1), transport, time);
             NetworkClient client = new NetworkClient(new ClientConfig(transport.getLocalAddress(), "Ann", GAME, 1),
                                                      UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                        UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                      time))
        {
            client.connect();
            final long start = System.nanoTime();
            while (server.getConnectionCount() == 0 && System.nanoTime() - start < TIMEOUT)
            {
                server.update();
                client.update();
                LockSupport.parkNanos(PAUSE);
            }
            assertEquals(ConnectionState.CONNECTED, client.getState());
            assertEquals(1, client.getPlayerId());
            assertEquals(1, server.getConnectionCount());
        }
    }

    /**
     * A client joins an encrypted server over UDP on {@code 127.0.0.1}, its key read back from its bytes, and one that
     * expects another host is refused: the platform has the algorithms of the encryption (ADR-0613).
     */
    @Test
    public void testSecureSession()
    {
        final Clock time = System::nanoTime;
        final HostKey key = HostKey.decode(HostKey.generate().encode());
        final Transport transport = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetAddress address = transport.getLocalAddress();
        final SecureTransport known = secure(HostVerifier.trusting(key.getFingerprint()), time);
        final SecureTransport other = secure(HostVerifier.trusting(HostKey.generate().getFingerprint()), time);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Device", GAME, 1),
                                                      new SecureServerTransport(transport, key, time),
                                                      time);
             NetworkClient ann = new NetworkClient(new ClientConfig(address, "Ann", GAME, 1), known, time);
             NetworkClient bob = new NetworkClient(new ClientConfig(address, "Bob", GAME, 1), other, time))
        {
            ann.connect();
            bob.connect();
            final long start = System.nanoTime();
            while ((server.getConnectionCount() == 0 || other.getState() != SecureState.REFUSED)
                   && System.nanoTime() - start < TIMEOUT)
            {
                server.update();
                ann.update();
                bob.update();
                LockSupport.parkNanos(PAUSE);
            }
            assertEquals(ConnectionState.CONNECTED, ann.getState());
            assertEquals(SecureState.SECURED, known.getState());
            assertEquals(SecureState.REFUSED, other.getState());
            assertEquals(key.getFingerprint(), other.getFingerprint());
            assertEquals(1, server.getConnectionCount());
        }
    }

    /**
     * Opens the encrypted transport of a client on {@code 127.0.0.1}.
     *
     * @param verifier Tells the hosts to trust.
     * @param time The time.
     * @return The transport.
     */
    private static SecureTransport secure(HostVerifier verifier, Clock time)
    {
        final Transport below = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        return new SecureTransport(below, verifier, time);
    }

    /**
     * A discovery finds a server of a loopback network by broadcast and by its address, on a controlled time.
     */
    @Test
    public void testDiscoveryLoopback()
    {
        final long[] now = new long[1];
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Device", GAME, 3).withMaxPlayers(4),
                                                      transport,
                                                      time);
             Discovery discovery = new Discovery(network.open(UdpTransport.EPHEMERAL_PORT), time))
        {
            discovery.start();
            discovery.broadcast(UdpTransport.DEFAULT_PORT);
            discovery.query(transport.getLocalAddress());
            while (discovery.isSearching())
            {
                now[0] += STEP;
                server.update();
                discovery.update();
            }
            assertEquals(1, discovery.getServers().size());
            final ServerInfo info = discovery.getServers().get(0);
            assertEquals(transport.getLocalAddress(), info.getAddress());
            assertEquals("Device", info.getServerName());
            assertEquals(GAME, info.getGameId());
            assertEquals(3, info.getGameVersion());
            assertEquals(0, info.getPlayerCount());
            assertEquals(4, info.getMaxPlayers());
            assertTrue(info.isJoinable());
            assertTrue(info.isCompatible(new ClientConfig(info.getAddress(), "Ann", GAME, 3)));
            assertEquals(STEP / 1e9, info.getRoundTrip(), 1e-9);
        }
    }

    /**
     * A discovery finds a server over UDP on {@code 127.0.0.1} by its address.
     */
    @Test
    public void testDiscoveryUdp()
    {
        final Clock time = System::nanoTime;
        final Transport transport = UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Device", GAME, 1), transport, time);
             Discovery discovery = new Discovery(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                   UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                 time))
        {
            discovery.start(Discovery.HIGHEST_DURATION);
            discovery.query(transport.getLocalAddress());
            search(server, discovery);
            assertEquals(1, discovery.getServers().size());
            assertEquals(transport.getLocalAddress(), discovery.getServers().get(0).getAddress());
            assertEquals("Device", discovery.getServers().get(0).getServerName());
        }
    }

    /**
     * A discovery broadcasts to {@code 255.255.255.255} from a transport allowed to broadcast, and a server bound to
     * the wildcard address receives the local copy and answers.
     */
    @Test
    public void testDiscoveryBroadcast()
    {
        final Clock time = System::nanoTime;
        final Transport transport = UdpTransport.open(UdpTransport.EPHEMERAL_PORT);
        final UdpTransport broadcast = UdpTransport.openBroadcast();
        final String wildcard = broadcast.getLocalAddress().getHost();
        assertTrue(wildcard, "0.0.0.0".equals(wildcard) || "::".equals(wildcard));
        try (NetworkServer server = new NetworkServer(new ServerConfig("Device", GAME, 1), transport, time);
             Discovery discovery = new Discovery(broadcast, time))
        {
            discovery.start(Discovery.HIGHEST_DURATION);
            discovery.broadcast(transport.getLocalAddress().getPort());
            search(server, discovery);
            assertEquals(0, broadcast.getSendFailures());
            assertEquals(1, discovery.getServers().size());
            assertEquals("Device", discovery.getServers().get(0).getServerName());
            assertEquals(transport.getLocalAddress().getPort(), discovery.getServers().get(0).getAddress().getPort());
        }
    }

    /**
     * Updates a server and a discovery until the discovery finds a server or its search ends.
     *
     * @param server The server.
     * @param discovery The discovery, searching.
     */
    private static void search(NetworkServer server, Discovery discovery)
    {
        while (discovery.isSearching() && discovery.getServers().isEmpty())
        {
            server.update();
            discovery.update();
            LockSupport.parkNanos(PAUSE);
        }
    }
}
