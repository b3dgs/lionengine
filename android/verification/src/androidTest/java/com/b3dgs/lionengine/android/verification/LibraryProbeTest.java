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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assume.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.Inflater;

import org.junit.Test;
import org.junit.function.ThrowingRunnable;
import org.junit.runner.RunWith;

import android.os.Build;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

/**
 * Java library APIs called from code compiled at level 21 and dexed for API 26 with core library desugaring
 * (ADR-0044, ADR-0162, docs/android-compatibility.md).
 *
 * <p>
 * Each probe is a separate class, so that a missing class or method fails its own test only: on API 26 the call
 * throws a {@link LinkageError} ({@code NoSuchMethodError}, {@code NoClassDefFoundError}) when it runs. A probe of an
 * API that works asserts its result; a probe of an API that does not exist on API 26 asserts the failure (the tests
 * named {@code ...Fails} and {@code ...Missing}), so that the tables of docs/android-compatibility.md stay true when the
 * toolchain changes: a failure that disappears fails the test and the tables are updated. {@code VarHandle} has no probe: its
 * signature-polymorphic calls failed the D8 build below API 26 and are not verified since.
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class LibraryProbeTest
{
    /** Text of the probes. */
    private static final String TEXT = "a\nb";

    /**
     * Probe of the immutable collection factories (verified by the owner).
     */
    private static final class Factories
    {
        static Object run()
        {
            return List.of(1, 2).size() + Set.of(3).size() + Map.of("k", 4).get("k");
        }
    }

    /**
     * Probe of the immutable copies {@code List.copyOf}, {@code Set.copyOf}, {@code Map.copyOf}.
     */
    private static final class CopyOf
    {
        static Object run()
        {
            return List.copyOf(Arrays.asList(1, 2)).size() + Set.copyOf(Arrays.asList(3)).size()
                   + Map.copyOf(Map.of("k", 4)).get("k");
        }
    }

    /**
     * Probe of {@code Stream.toList()} and {@code Collectors} (streams are native from API 24, {@code toList()} is
     * Java 16).
     */
    private static final class Streams
    {
        static Object run()
        {
            return Stream.of(1, 2, 3).map(i -> i * 2).toList() + " "
                   + Stream.of("a", "b").collect(Collectors.joining(","));
        }
    }

    /**
     * Probe of {@code Collectors.teeing} (Java 12).
     */
    private static final class Teeing
    {
        static Object run()
        {
            return Stream.of(1, 2, 3).collect(Collectors.teeing(Collectors.counting(),
                                                                 Collectors.summingInt(i -> i),
                                                                 (count, sum) -> count + "/" + sum));
        }
    }

    /**
     * Probe of {@code Math.clamp} (Java 21, verified by the owner).
     */
    private static final class Clamp
    {
        static Object run()
        {
            return Math.clamp(5L, 0, 3) + Math.clamp(-1L, 0, 3);
        }
    }

    /**
     * Probe of {@code String.isBlank}, {@code strip} and {@code repeat} (Java 11).
     */
    private static final class StringMethods
    {
        static Object run()
        {
            return " \t".isBlank() + " " + " x ".strip() + "ab".repeat(2);
        }
    }

    /**
     * Probe of {@code String.formatted} (Java 15).
     */
    private static final class Formatted
    {
        static Object run()
        {
            return "%d-%s".formatted(1, "a");
        }
    }

    /**
     * Probe of {@code java.util.function}, {@code Optional} and {@code java.time} (API 24 and 26).
     */
    private static final class Desugared
    {
        static Object run()
        {
            final java.util.function.IntUnaryOperator twice = i -> i * 2;
            return twice.applyAsInt(java.util.Optional.of(2).map(i -> i + 1).orElse(0)) + " "
                   + java.time.Duration.ofMillis(1500).getSeconds();
        }
    }

    /**
     * Probe of {@code java.util.zip} (PNG decoder and Tiled loader, docs/android-compatibility.md).
     */
    private static final class Zip
    {
        static Object run()
        {
            final byte[] data = "zip zip zip zip".getBytes(StandardCharsets.UTF_8);
            final Deflater deflater = new Deflater();
            deflater.setInput(data);
            deflater.finish();
            final byte[] packed = new byte[64];
            final int packedLength = deflater.deflate(packed);
            deflater.end();
            final Inflater inflater = new Inflater();
            inflater.setInput(packed, 0, packedLength);
            final byte[] unpacked = new byte[data.length];
            try
            {
                inflater.inflate(unpacked);
            }
            catch (final java.util.zip.DataFormatException exception)
            {
                throw new IllegalStateException(exception);
            }
            finally
            {
                inflater.end();
            }
            final CRC32 crc = new CRC32();
            crc.update(unpacked, 0, unpacked.length);
            return new String(unpacked, StandardCharsets.UTF_8) + " " + Long.toHexString(crc.getValue()) + " "
                   + gzip(data).length;
        }

        private static byte[] gzip(byte[] data)
        {
            try
            {
                final ByteArrayOutputStream packed = new ByteArrayOutputStream();
                try (GZIPOutputStream output = new GZIPOutputStream(packed))
                {
                    output.write(data);
                }
                final ByteArrayOutputStream unpacked = new ByteArrayOutputStream();
                try (InputStream input = new GZIPInputStream(new ByteArrayInputStream(packed.toByteArray())))
                {
                    int read = input.read();
                    while (read >= 0)
                    {
                        unpacked.write(read);
                        read = input.read();
                    }
                }
                return unpacked.toByteArray();
            }
            catch (final IOException exception)
            {
                throw new UncheckedIOException(exception);
            }
        }
    }

    /**
     * Probe of {@code ArrayDeque} as a {@code Deque} (API 9): the {@code addFirst} family of {@code Deque} is not the
     * sequenced-collection one.
     */
    private static final class DequeMethods
    {
        static Object run()
        {
            final Deque<Integer> deque = new ArrayDeque<>();
            deque.addFirst(1);
            deque.addLast(2);
            return deque.removeFirst() + deque.removeLast();
        }
    }

    /**
     * Probe of {@code java.util.Base64} (API 26).
     */
    private static final class Base64Probe
    {
        static Object run()
        {
            return java.util.Base64.getEncoder().encodeToString(new byte[] {1, 2, 3});
        }
    }

    /**
     * Probe of {@code SplittableRandom} (API 24).
     */
    private static final class SplittableRandomProbe
    {
        static Object run()
        {
            return Integer.valueOf(new java.util.SplittableRandom(1L).nextInt(1, 2));
        }
    }

    /**
     * Probe of {@code java.lang.ref.Cleaner} (API 33).
     */
    private static final class CleanerProbe
    {
        static Object run()
        {
            return java.lang.ref.Cleaner.create().register(new Object(), () ->
            {
                // Nothing to release.
            });
        }
    }

    /**
     * Probe of {@code java.nio.file} (API 26).
     */
    private static final class NioFiles
    {
        static Object run()
        {
            final File folder = InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir();
            try
            {
                final java.nio.file.Path path = java.nio.file.Paths.get(folder.getPath(), "nio.txt");
                java.nio.file.Files.write(path, TEXT.getBytes(StandardCharsets.UTF_8));
                final String read = new String(java.nio.file.Files.readAllBytes(path), StandardCharsets.UTF_8);
                java.nio.file.Files.delete(path);
                return read;
            }
            catch (final IOException exception)
            {
                throw new UncheckedIOException(exception);
            }
        }
    }

    /**
     * Probe of {@code Files.move} with {@code ATOMIC_MOVE} replacing an existing file in the same folder (API 26), the
     * atomic replace of {@code FileStorageProvider} (ADR-0189, ADR-0192).
     */
    private static final class AtomicMove
    {
        static Object run()
        {
            final File folder = InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir();
            try
            {
                final java.nio.file.Path target = java.nio.file.Paths.get(folder.getPath(), "move.txt");
                final java.nio.file.Path source = java.nio.file.Paths.get(folder.getPath(), "move.txt.part");
                java.nio.file.Files.write(target, "previous".getBytes(StandardCharsets.UTF_8));
                java.nio.file.Files.write(source, TEXT.getBytes(StandardCharsets.UTF_8));
                java.nio.file.Files.move(source, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                final String read = new String(java.nio.file.Files.readAllBytes(target), StandardCharsets.UTF_8);
                final boolean left = java.nio.file.Files.exists(source);
                java.nio.file.Files.delete(target);
                return read + " " + left;
            }
            catch (final IOException exception)
            {
                throw new UncheckedIOException(exception);
            }
        }
    }

    /**
     * Probe of {@code FileDescriptor.sync()} (API 1) on a file output stream, as {@code FileStorageProvider} forces its
     * temporary file to the device before the rename (ADR-0189, ADR-0192).
     */
    private static final class FileSync
    {
        static Object run()
        {
            final File file = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                                       "sync.txt");
            try
            {
                try (java.io.FileOutputStream output = new java.io.FileOutputStream(file))
                {
                    output.write(TEXT.getBytes(StandardCharsets.UTF_8));
                    output.flush();
                    output.getFD().sync();
                }
                final long length = file.length();
                if (!file.delete())
                {
                    throw new IOException("Not deleted: " + file);
                }
                return Long.valueOf(length);
            }
            catch (final IOException exception)
            {
                throw new UncheckedIOException(exception);
            }
        }
    }

    /**
     * Probe of {@code InputStream.readAllBytes} (Java 9, API 33).
     */
    private static final class ReadAllBytes
    {
        static Object run()
        {
            try
            {
                final InputStream input = new ByteArrayInputStream(new byte[3]);
                return Integer.valueOf(input.readAllBytes().length);
            }
            catch (final IOException exception)
            {
                throw new UncheckedIOException(exception);
            }
        }
    }

    /**
     * Probe of {@code CharSequence.isEmpty} called on a {@code StringBuilder} (Java 15, API 35), the call that lint
     * NewApi found in DisplayState.
     */
    private static final class CharSequenceIsEmpty
    {
        static Object run()
        {
            return Boolean.valueOf(new StringBuilder().isEmpty());
        }
    }

    /**
     * Probe of {@code String.lines} (Java 11; forbidden, ADR-0044).
     */
    private static final class Lines
    {
        static Object run()
        {
            return Long.valueOf(TEXT.lines().count());
        }
    }

    /**
     * Probe of {@code java.util.HexFormat} (Java 17; forbidden, ADR-0044).
     */
    private static final class Hex
    {
        static Object run()
        {
            return java.util.HexFormat.of().formatHex(new byte[] {1});
        }
    }

    /**
     * Probe of the sequenced-collection reads of {@code List} (Java 21; forbidden, ADR-0044).
     */
    private static final class SequencedRead
    {
        static Object run()
        {
            final List<Integer> list = new ArrayList<>(Arrays.asList(1, 2));
            return list.getFirst() + list.getLast() + list.reversed().get(0);
        }
    }

    /**
     * Probe of the sequenced-collection writes of {@code List} (Java 21; avoided as a precaution, ADR-0044).
     */
    private static final class SequencedListWrite
    {
        static Object run()
        {
            final List<Integer> list = new ArrayList<>();
            list.addFirst(1);
            list.addLast(2);
            return list.removeFirst() + list.removeLast();
        }
    }

    /**
     * Probe of the sequenced-collection writes of {@code LinkedHashSet} (Java 21; avoided as a precaution, ADR-0044).
     */
    private static final class SequencedSetWrite
    {
        static Object run()
        {
            final LinkedHashSet<Integer> set = new LinkedHashSet<>();
            set.addFirst(1);
            return set.removeFirst();
        }
    }

    /**
     * Probe of {@code Map.putIfAbsent} (API 24, used by TiledObjects): the first value stays.
     */
    private static final class PutIfAbsent
    {
        static Object run()
        {
            final Map<String, String> map = new java.util.LinkedHashMap<>();
            final String first = map.putIfAbsent("a", "1");
            final String second = map.putIfAbsent("a", "2");
            return first + " " + second + " " + map.get("a") + " " + map.size();
        }
    }

    /**
     * Probe of {@code Map.getOrDefault} (API 24, used by AwtFilters, RecordingBackend and TiledObject).
     */
    private static final class GetOrDefault
    {
        static Object run()
        {
            final Map<String, Integer> map = new java.util.HashMap<>();
            map.put("a", 1);
            return map.getOrDefault("a", 0) + map.getOrDefault("b", 9);
        }
    }

    /**
     * Probe of {@code Collection.stream().toList()} on a list (API 24 for {@code stream}).
     */
    private static final class CollectionStream
    {
        static Object run()
        {
            final List<Integer> list = new ArrayList<>(Arrays.asList(1, 2, 3));
            return list.stream().filter(i -> i > 1).toList().toString();
        }
    }

    /**
     * Probe of {@code Math.floorDiv} on {@code int} and {@code long} (API 24, used by BitmapFont).
     */
    private static final class FloorDiv
    {
        static Object run()
        {
            final int divisor = TEXT.length() - 1;
            return Math.floorDiv(-7, divisor) + " " + Math.floorDiv(7, divisor) + " "
                   + Math.floorDiv(-7L, (long) divisor);
        }
    }

    /**
     * Probe of {@code Double.hashCode} (API 24, used by ColorTransform and ServerInfo).
     */
    private static final class DoubleHash
    {
        static Object run()
        {
            final double value = TEXT.length() - 1.5;
            return Boolean.valueOf(Double.hashCode(value) == Double.valueOf(value).hashCode())
                   + " " + Integer.toHexString(Double.hashCode(value));
        }
    }

    /**
     * Probe of {@code Integer.toUnsignedString} (API 26, used by PngChunks and PngHeader).
     */
    private static final class UnsignedString
    {
        static Object run()
        {
            return Integer.toUnsignedString(TEXT.length() - 4) + " " + Integer.toUnsignedString(7);
        }
    }

    /**
     * Creates the test.
     */
    public LibraryProbeTest()
    {
        super();
    }

    /**
     * {@code List.of}, {@code Set.of}, {@code Map.of}.
     */
    @Test
    public void testFactories()
    {
        assertEquals(Integer.valueOf(7), Factories.run());
    }

    /**
     * {@code List.copyOf}, {@code Set.copyOf}, {@code Map.copyOf}.
     */
    @Test
    public void testCopyOf()
    {
        assertEquals(Integer.valueOf(7), CopyOf.run());
    }

    /**
     * Checks that a probe fails to link on API 26, the minimum of the engine; skipped on a later Android, which may have
     * what API 26 lacks.
     *
     * @param probe The probe.
     */
    private static void assertMissing(ThrowingRunnable probe)
    {
        assumeTrue("API 26 only", Build.VERSION.SDK_INT == Build.VERSION_CODES.O);
        assertThrows(LinkageError.class, probe);
    }

    /**
     * {@code Stream.toList()} and {@code Collectors.joining}.
     */
    @Test
    public void testStreams()
    {
        assertEquals("[2, 4, 6] a,b", Streams.run());
    }

    /**
     * {@code Collectors.teeing} is missing from desugar_jdk_libs 2.1.5: {@code NoSuchMethodError}.
     */
    @Test
    public void testTeeingMissing()
    {
        assertMissing(Teeing::run);
    }

    /**
     * {@code Math.clamp}.
     */
    @Test
    public void testClamp()
    {
        assertEquals(Integer.valueOf(3), Clamp.run());
    }

    /**
     * {@code String.isBlank}, {@code strip}, {@code repeat}.
     */
    @Test
    public void testStringMethods()
    {
        assertEquals("true xabab", StringMethods.run());
    }

    /**
     * {@code String.formatted} is missing on API 26: {@code NoSuchMethodError}.
     */
    @Test
    public void testFormattedMissing()
    {
        assertMissing(Formatted::run);
    }

    /**
     * {@code java.util.function}, {@code Optional}, {@code java.time} through core library desugaring.
     */
    @Test
    public void testDesugared()
    {
        assertEquals("6 1", Desugared.run());
    }

    /**
     * {@code Deflater}, {@code Inflater}, {@code CRC32}, {@code GZIPInputStream}.
     */
    @Test
    public void testZip()
    {
        assertEquals("zip zip zip zip 8d3b2554 15", Zip.run());
    }

    /**
     * {@code Deque.addFirst} family on {@code ArrayDeque}.
     */
    @Test
    public void testDeque()
    {
        assertEquals(Integer.valueOf(3), DequeMethods.run());
    }

    /**
     * {@code java.util.Base64}.
     */
    @Test
    public void testBase64()
    {
        assertEquals("AQID", Base64Probe.run());
    }

    /**
     * {@code SplittableRandom} (API 24) exists on API 26 (it is missing on API 21, ADR-0162).
     */
    @Test
    public void testSplittableRandom()
    {
        assertEquals(Integer.valueOf(1), SplittableRandomProbe.run());
    }

    /**
     * {@code Cleaner} is missing on API 26: {@code NoClassDefFoundError}.
     */
    @Test
    public void testCleanerMissing()
    {
        assertMissing(CleanerProbe::run);
    }

    /**
     * {@code java.nio.file} (API 26) writes, reads and deletes a file (it is missing on API 21, ADR-0162).
     */
    @Test
    public void testNioFiles()
    {
        assertEquals(TEXT, NioFiles.run());
    }

    /**
     * {@code Files.move} with {@code ATOMIC_MOVE} (API 26) replaces an existing file with the moved one and leaves no
     * source.
     */
    @Test
    public void testAtomicMove()
    {
        assertEquals(TEXT + " false", AtomicMove.run());
    }

    /**
     * {@code FileDescriptor.sync()} (API 1) forces a written file output stream to the device without failing.
     */
    @Test
    public void testFileSync()
    {
        assertEquals(Long.valueOf(TEXT.length()), FileSync.run());
    }

    /**
     * {@code InputStream.readAllBytes} is missing on API 26: {@code NoSuchMethodError}.
     */
    @Test
    public void testReadAllBytesMissing()
    {
        assertMissing(ReadAllBytes::run);
    }

    /**
     * {@code CharSequence.isEmpty} on a {@code StringBuilder} is missing on API 26: {@code NoSuchMethodError}.
     */
    @Test
    public void testCharSequenceIsEmptyMissing()
    {
        assertMissing(CharSequenceIsEmpty::run);
    }

    /**
     * {@code String.lines} fails on API 26 (forbidden list).
     */
    @Test
    public void testLinesFails()
    {
        assertMissing(Lines::run);
    }

    /**
     * {@code HexFormat} fails on API 26 (forbidden list).
     */
    @Test
    public void testHexFormatFails()
    {
        assertMissing(Hex::run);
    }

    /**
     * {@code getFirst}, {@code getLast}, {@code reversed} on a {@code List} fail on API 26 (forbidden list).
     */
    @Test
    public void testSequencedReadFails()
    {
        assertMissing(SequencedRead::run);
    }

    /**
     * {@code addFirst}, {@code addLast}, {@code removeFirst}, {@code removeLast} on a {@code List} are missing on API 26:
     * {@code NoSuchMethodError}.
     */
    @Test
    public void testSequencedListWriteMissing()
    {
        assertMissing(SequencedListWrite::run);
    }

    /**
     * {@code addFirst}, {@code removeFirst} on a {@code LinkedHashSet} are missing on API 26: {@code NoSuchMethodError}.
     */
    @Test
    public void testSequencedSetWriteMissing()
    {
        assertMissing(SequencedSetWrite::run);
    }

    /**
     * {@code Map.putIfAbsent} keeps the first value and returns the existing one.
     */
    @Test
    public void testPutIfAbsent()
    {
        assertEquals("null 1 1 1", PutIfAbsent.run());
    }

    /**
     * {@code Map.getOrDefault}.
     */
    @Test
    public void testGetOrDefault()
    {
        assertEquals(Integer.valueOf(10), GetOrDefault.run());
    }

    /**
     * {@code Collection.stream().toList()}.
     */
    @Test
    public void testCollectionStream()
    {
        assertEquals("[2, 3]", CollectionStream.run());
    }

    /**
     * {@code Math.floorDiv} rounds toward negative infinity.
     */
    @Test
    public void testFloorDiv()
    {
        assertEquals("-4 3 -4", FloorDiv.run());
    }

    /**
     * {@code Double.hashCode} equals the one of the boxed value (bits 0x3FF8000000000000 of 1.5 fold to 0x3FF80000).
     */
    @Test
    public void testDoubleHash()
    {
        assertEquals("true 3ff80000", DoubleHash.run());
    }

    /**
     * {@code Integer.toUnsignedString} prints the {@code int} as unsigned.
     */
    @Test
    public void testUnsignedString()
    {
        assertEquals("4294967295 7", UnsignedString.run());
    }
}
