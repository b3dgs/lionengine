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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Fights;

/**
 * The sounds of Crimson Fell without their game, over the fake audio backend: what is heard is told by the name of its
 * file, with the pan, the gain and the pitch it starts with.
 */
final class SoundRig
{
    /** Half the width of the arena the tests show. */
    static final double HALF = 5.0;

    /** Frames of a step at the output rate of the sounds. */
    private static final int STEP_FRAMES = 22_050 / 60;
    /** The files, by their samples: read once for every test. */
    private static final Map<Integer, String> FILES = readFiles();

    /**
     * Something heard.
     *
     * @param file The name of the file.
     * @param pan The pan.
     * @param gain The gain, its group included.
     * @param pitch The pitch.
     */
    record Heard(String file, double pan, double gain, double pitch)
    {
        // Values only
    }

    /**
     * Reads every file of the effects.
     *
     * @return The name of each one, by its samples.
     */
    private static Map<Integer, String> readFiles()
    {
        final Map<Integer, String> files = new HashMap<>();
        final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
        final Audio audio = new Audio(backend);
        final ShortSoundCache cache = new ShortSoundCache(PackagedResources.create(Duel.class));
        for (final Cue cue : Cue.values())
        {
            for (int i = 0; i < cue.getCount(); i++)
            {
                audio.stop(audio.play(cache.load(new ResourceKey("sounds/" + cue.getFile(i) + ".wav"))));
                files.put(Integer.valueOf(hash(backend.getPlayed().getLast())), cue.getFile(i));
            }
        }
        return files;
    }

    /**
     * Returns the hash of the samples of a sound.
     *
     * @param buffer The sound.
     * @return The hash.
     */
    private static int hash(PcmBuffer buffer)
    {
        final short[] samples = new short[buffer.getFrames() * buffer.getFormat().channels()];
        buffer.readFrames(0, samples, 0, buffer.getFrames());
        return Arrays.hashCode(samples);
    }

    /** Inbox of the ends of the voices. */
    private final InboxSpy inbox = new InboxSpy();
    /** Audio backend. */
    private final FakeAudioBackend backend = new FakeAudioBackend(inbox);
    /** Sounds. */
    private final Sounds sounds;
    /** Effects already told. */
    private int told;

    /**
     * Creates the sounds of the game, attached.
     */
    SoundRig()
    {
        this(PackagedResources.create(Duel.class));
    }

    /**
     * Creates the sounds over other files, attached.
     *
     * @param resources The resources.
     */
    SoundRig(Resources resources)
    {
        sounds = new Sounds(resources);
        sounds.attach(backend);
    }

    /**
     * Returns what was heard since the last call.
     *
     * @return The effects, in the order they started.
     */
    List<Heard> listen()
    {
        final List<Heard> heard = new ArrayList<>();
        final List<PcmBuffer> played = backend.getPlayed();
        final List<Integer> voices = new ArrayList<>(backend.getPlayingVoices());
        voices.removeAll(backend.getStreamVoices());
        final int first = voices.size() - (played.size() - told);
        for (int i = told; i < played.size(); i++)
        {
            // The first ones are gone when more were heard than there are voices: only their names are told.
            final int rank = first + i - told;
            final int voice = rank < 0 ? AudioBackend.NO_VOICE : voices.get(rank).intValue();
            final String file = FILES.get(Integer.valueOf(hash(played.get(i))));
            heard.add(new Heard(file, backend.getPan(voice), backend.getGain(voice), backend.getPitch(voice)));
        }
        told = played.size();
        return heard;
    }

    /**
     * Returns the names of the files heard since the last call.
     *
     * @return The names, in the order they started.
     */
    List<String> listenFiles()
    {
        return listen().stream().map(Heard::file).toList();
    }

    /**
     * Returns the only effect heard since the last call.
     *
     * @return The effect.
     */
    Heard listenOne()
    {
        final List<Heard> heard = listen();
        assertEquals(1, heard.size(), heard.toString());
        return heard.getFirst();
    }

    /**
     * Lets the sounds play for the time of a step.
     */
    void advance()
    {
        backend.advance(STEP_FRAMES);
        inbox.deliverAll();
    }

    /**
     * Plays steps of a fight and their sounds, the frame in the middle of the arena, with blood and cuts.
     *
     * @param fight The fight.
     * @param count The number of steps.
     */
    void steps(Fights fight, int count)
    {
        for (int i = 0; i < count; i++)
        {
            advance();
            fight.step();
            sounds.play(fight.getDuel(), 0.0, HALF, true);
        }
    }

    /**
     * Returns the sounds.
     *
     * @return The sounds.
     */
    Sounds getSounds()
    {
        return sounds;
    }

    /**
     * Returns the audio backend.
     *
     * @return The backend.
     */
    FakeAudioBackend getBackend()
    {
        return backend;
    }
}
