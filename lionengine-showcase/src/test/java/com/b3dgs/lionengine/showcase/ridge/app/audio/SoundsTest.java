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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.EventKind;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * Tests the sounds of the events and of the loops of a match, read from a recording backend: which file is played,
 * where, how loud and at which pitch.
 */
final class SoundsTest
{
    /** Horizontal center of the view, in meters. */
    private static final double X = 40.0;
    /** Vertical center of the view, in meters. */
    private static final double Y = 12.0;
    /** Width of the view, in meters. */
    private static final double WIDTH = 20.0;
    /** Bytes before the samples of a file. */
    private static final int HEADER = 44;

    /** The rules. */
    private final Fixtures fixtures = new Fixtures();
    /** The output. */
    private final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
    /** The sounds. */
    private final Sounds sounds = new Sounds(PackagedResources.create(RidgeData.class));
    /** The match. */
    private final Match match = fixtures.start(3L, Landscape.FIELDS);

    /**
     * Attaches the output and looks at the ridge.
     */
    @BeforeEach
    void attach()
    {
        sounds.attach(backend);
        sounds.setView(X, Y, WIDTH);
    }

    /**
     * Releases the sounds.
     */
    @AfterEach
    void close()
    {
        sounds.release();
        assertTrue(backend.getStreamVoices().isEmpty());
        fixtures.close();
    }

    /**
     * Reads the samples of an effect from its file.
     *
     * @param file The name of the file.
     * @return Their hash, by which a buffer is known.
     */
    private static int hash(String file)
    {
        try (InputStream input = RidgeData.class.getResourceAsStream(Effects.FOLDER + file + Effects.EXTENSION))
        {
            final byte[] bytes = input.readAllBytes();
            final short[] samples = new short[(bytes.length - HEADER) / 2];
            ByteBuffer.wrap(bytes, HEADER, samples.length * 2)
                      .order(ByteOrder.LITTLE_ENDIAN)
                      .asShortBuffer()
                      .get(samples);
            return Arrays.hashCode(samples);
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(file, exception);
        }
    }

    /**
     * Reads the samples of a buffer.
     *
     * @param buffer The buffer.
     * @return Their hash.
     */
    private static int hash(PcmBuffer buffer)
    {
        final short[] samples = new short[buffer.getFrames() * buffer.getFormat().channels()];
        buffer.readFrames(0, samples, 0, buffer.getFrames());
        return Arrays.hashCode(samples);
    }

    /**
     * Plays an event.
     *
     * @param kind The kind.
     * @param x Its horizontal place, in meters.
     * @param value Its value.
     * @return Its voice.
     */
    private int play(EventKind kind, double x, double value)
    {
        Fixtures.tell(match, kind, x, Y, value, Crop.APPLE, 0);
        final int before = backend.getPlayed().size();
        sounds.play(match, 0);
        assertEquals(before + 1, backend.getPlayed().size());
        return last();
    }

    /**
     * Returns the last voice started.
     *
     * @return The voice.
     */
    private int last()
    {
        return backend.getPlayingVoices().stream().mapToInt(Integer::intValue).max().orElseThrow();
    }

    /**
     * Follows the match for steps.
     *
     * @param steps The number of steps.
     * @param heard {@code true} to hear more than its wind.
     */
    private void follow(int steps, boolean heard)
    {
        for (int i = 0; i < steps; i++)
        {
            fixtures.step(match);
            sounds.update(match, heard, Fixtures.STEP);
        }
    }

    /**
     * Finds the voice of a loop.
     *
     * @param file The name of its file.
     * @return Its voice, {@code -1} if it is not heard.
     */
    private int findLoop(String file)
    {
        final List<PcmBuffer> played = backend.getPlayed();
        int voice = -1;
        for (int i = 0; i < played.size() && voice < 0; i++)
        {
            if (hash(played.get(i)) == hash(file))
            {
                voice = backend.getPlayingVoices()
                               .stream()
                               .mapToInt(Integer::intValue)
                               .filter(backend::isLooping)
                               .filter(v -> !backend.getStreamVoices().contains(v))
                               .findFirst()
                               .orElse(-1);
            }
        }
        return voice;
    }

    /**
     * Each event plays its effect.
     *
     * @param kind The event.
     * @param value Its value.
     * @param file The name of the file played.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "TURN, 0, turn", "FIRE, 0.5, fire", "LEAP, 1, leap", "BOUNCE, 6, bounce", "BLAST, 1.5, blast",
        "BLAST, 3, blast-big", "SPLIT, 6, berries", "HEAP, 1.75, heap", "SPLASH, 0, splash", "HURT, 20, hurt",
        "LAND, 10, hurt", "LOST, 0, lost", "SUNK, 0, sunk", "CRATE_LANDED, 0, crate", "CRATE_LOST, 0, crate",
        "PICKUP, 0, pickup", "TICK, 3, tick", "OVER, 0, draw", "TIDE, 1, splash"
    })
    void testEvents(EventKind kind, double value, String file)
    {
        play(kind, X, value);
        assertEquals(hash(file), hash(backend.getPlayed().getLast()), file);
        assertEquals(0.0, backend.getPan(last()), 1.0E-9);
    }

    /**
     * An event is heard on its side of the view, quieter out of it and not at all far from it; what belongs to the
     * match is heard in the middle.
     */
    @Test
    void testPlace()
    {
        final int middle = play(EventKind.BLAST, X, 1.5);
        final int left = play(EventKind.BLAST, X - WIDTH / 2.0, 1.5);
        final int right = play(EventKind.BLAST, X + WIDTH / 2.0, 1.5);
        final int out = play(EventKind.BLAST, X + WIDTH * 0.8, 1.5);
        assertTrue(backend.getPan(left) < -0.3);
        assertEquals(-backend.getPan(left), backend.getPan(right), 1.0E-9);
        assertEquals(backend.getGain(middle), backend.getGain(left), 1.0E-9);
        assertTrue(backend.getGain(out) < backend.getGain(middle) * 0.7);
        assertTrue(backend.getPan(out) > backend.getPan(right));
        assertEquals(0.0, backend.getGain(play(EventKind.BLAST, X + WIDTH * 2.0, 1.5)), 1.0E-9);
        assertEquals(0.0, backend.getPan(play(EventKind.TURN, X + WIDTH, 0.0)), 1.0E-9);
    }

    /**
     * A wider blast is louder and lower, and the last second is the loudest and the highest.
     */
    @Test
    void testStrength()
    {
        final int small = play(EventKind.BLAST, X, 0.6);
        final int wide = play(EventKind.BLAST, X, 1.75);
        assertTrue(backend.getGain(small) < backend.getGain(wide));
        assertTrue(backend.getPitch(small) > backend.getPitch(wide));
        final int early = play(EventKind.TICK, X, 5.0);
        final int late = play(EventKind.TICK, X, 1.0);
        assertTrue(backend.getGain(early) < backend.getGain(late));
        assertTrue(backend.getPitch(early) < backend.getPitch(late));
    }

    /**
     * The tone of a charge climbs with the power, from the place of the cart, and ends with the shot.
     */
    @Test
    void testCharge()
    {
        Fixtures.setWind(match, 0);
        fixtures.play(match, Phase.AIM);
        fixtures.getCommand().setCharge(true);
        follow(20, true);
        assertTrue(match.isCharging());
        final int voice = findLoop("charge");
        final double low = backend.getPitch(voice);
        final double x = match.getCart(match.getPlayer()).getX(1.0);
        assertEquals(Math.signum(x - X), Math.signum(backend.getPan(voice)), 0.0);
        follow(20, true);
        assertTrue(backend.getPitch(voice) > low + 0.1);
        fixtures.getCommand().setCharge(false);
        follow(40, true);
        assertFalse(backend.isPlaying(voice));
    }

    /**
     * The wheels of a cart are heard while it drives, but not behind the menu.
     */
    @Test
    void testRoll()
    {
        Fixtures.setWind(match, 0);
        fixtures.play(match, Phase.AIM);
        fixtures.getCommand().setDrive(1);
        follow(10, false);
        assertEquals(-1, findLoop("roll"));
        follow(10, true);
        final int voice = findLoop("roll");
        assertTrue(backend.isPlaying(voice));
        fixtures.getCommand().setDrive(0);
        follow(60, true);
        assertFalse(backend.isPlaying(voice));
    }

    /**
     * The wind is as loud as it is strong, on both sides, and silent without any; a pause holds it.
     */
    @Test
    void testWind()
    {
        Fixtures.setWind(match, 0);
        follow(10, false);
        assertEquals(-1, findLoop("wind"));
        Fixtures.setWind(match, -5);
        follow(60, false);
        final int voice = findLoop("wind");
        assertEquals(0.0, backend.getPan(voice), 0.0);
        assertEquals(Ambience.WIND_GAIN / 2.0, backend.getGain(voice), 1.0E-6);
        Fixtures.setWind(match, Tuning.WIND_MOST);
        follow(60, false);
        assertEquals(Ambience.WIND_GAIN, backend.getGain(voice), 1.0E-6);
        sounds.setPaused(true);
        assertTrue(backend.isPaused(voice));
        sounds.setPaused(false);
        assertFalse(backend.isPaused(voice));
        sounds.stop();
        assertFalse(backend.isPlaying(voice));
    }

    /**
     * The music plays in a loop, muffled by a pause, and both volumes apply to their sounds.
     */
    @Test
    void testMusic()
    {
        final int music = backend.getStreamVoices().getFirst();
        assertEquals(Music.GAIN, backend.getGain(music), 1.0E-9);
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(music), 0.0);
        sounds.setPaused(true);
        assertEquals(Sounds.MUFFLED, backend.getLowPass(music), 0.0);
        sounds.setPaused(false);
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(music), 0.0);
        final int full = play(EventKind.BLAST, X, 1.75);
        final double gain = backend.getGain(full);
        sounds.setVolumes(5, 2, 10);
        assertEquals(Music.GAIN / 2.0, backend.getGain(music), 1.0E-9);
        assertEquals(gain / 5.0, backend.getGain(play(EventKind.BLAST, X, 1.75)), 1.0E-9);
        sounds.playMenu(1.0);
        assertEquals(hash("menu"), hash(backend.getPlayed().getLast()));
    }

    /**
     * Every file differs from the others, so that a buffer tells its file.
     */
    @Test
    void testFiles()
    {
        final Set<String> files = new HashSet<>();
        final Set<Integer> hashes = new HashSet<>();
        for (final Cue cue : Cue.values())
        {
            files.add(cue.getFile());
            hashes.add(hash(cue.getFile()));
        }
        assertEquals(files.size(), hashes.size());
    }

    /**
     * Without a sound device every event is played in silence.
     *
     * @param kind The event.
     */
    @ParameterizedTest
    @EnumSource
    void testSilent(EventKind kind)
    {
        final Sounds silent = new Sounds(PackagedResources.create(RidgeData.class));
        final Audio before = silent.getAudio();
        silent.attach(new SilentAudioBackend());
        assertNotSame(before, silent.getAudio());
        silent.setVolumes(1, 1, 2);
        Fixtures.tell(match, kind, X, Y, 1.0, Crop.APPLE, Events.NO_CART);
        silent.play(match, 0);
        silent.update(match, true, Fixtures.STEP);
        silent.stop();
        silent.release();
        assertEquals(1, match.getEvents().getCount());
    }
}
