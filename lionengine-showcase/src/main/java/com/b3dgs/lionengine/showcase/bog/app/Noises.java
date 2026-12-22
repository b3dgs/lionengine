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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.Arrays;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.bog.Events;

/**
 * The sounds of the world (ADR-0272, "Sounds"; ADR-0213, ADR-0284), batch 2: a stroke on a tree, a tree
 * felled, gold and wood dropped at the hall, a worker into the mine, a hammer stroke, a construction complete, a
 * training complete, a mine caved in, a building placed; batch 4 (ADR-0286): the cleaver and the sword of a blow, the
 * whirl of a sling, the bow of an arrow, hits on flesh, on bone and on a building, a goblin's death, a skeleton falling
 * apart, a building falling.
 *
 * <p>
 * Each is positional: an emitter of its own placed where its event happened, the listener at the middle of the view,
 * full within {@value #NEAR} m (half the width of the view) and silent {@value #FAR} m away (half a view outside it),
 * its pan the offset over {@value #FAR} m (the pan law of ADR-0213: {@code -0.5} at the left edge of the view). At
 * most {@value #PER_STEP} sounds of the world start a step, the most important first, each at most once a step and not
 * again within {@link #REPEAT} s.
 * </p>
 */
final class Noises
{
    /** Most sounds of the world started a step. */
    static final int PER_STEP = 4;
    /** Least time between two starts of one sound, in seconds. */
    static final double REPEAT = 0.1;
    /** Distance within which a sound is full, in meters: half the width of the view. */
    static final double NEAR = Lens.VIEW / 2.0;
    /** Distance at which a sound is silent, in meters: half a view outside it. */
    static final double FAR = Lens.VIEW;
    /** The sounds. */
    private static final Noise[] VALUES = Noise.values();
    /** The rank of the sound of each event kind, {@code -1} for none. */
    private static final int[] OF_EVENT = new int[Events.FIRST_MESSAGE];

    static
    {
        Arrays.fill(OF_EVENT, -1);
        for (final Noise noise : VALUES)
        {
            OF_EVENT[noise.event] = noise.ordinal();
        }
    }

    /**
     * Loads the sounds of the world.
     *
     * @param cache The cache of the short sounds.
     * @param audio The audio.
     * @return The sounds.
     */
    static Noises load(ShortSoundCache cache, Audio audio)
    {
        final ShortSound[] sounds = new ShortSound[VALUES.length];
        final SoundEmitter[] emitters = new SoundEmitter[VALUES.length];
        for (int i = 0; i < VALUES.length; i++)
        {
            sounds[i] = cache.load(new ResourceKey("sounds/" + VALUES[i].file + ".wav"));
            emitters[i] = new SoundEmitter();
        }
        audio.setSpatialRange(NEAR, FAR);
        return new Noises(audio, sounds, emitters);
    }

    /**
     * Returns the sound of an event.
     *
     * @param kind The kind of the event.
     * @return The rank of its sound, {@code -1} if none.
     */
    static int of(int kind)
    {
        return kind >= 0 && kind < OF_EVENT.length ? OF_EVENT[kind] : -1;
    }

    /** The audio. */
    private final Audio audio;
    /** The sounds, the most important first. */
    private final ShortSound[] sounds;
    /** The emitter of each sound. */
    private final SoundEmitter[] emitters;
    /** The time of the last start of each sound, in seconds. */
    private final double[] played;
    /** {@code true} for each sound asked at the step. */
    private final boolean[] asked;
    /** The place of each sound asked, {@code x, y} pairs. */
    private final double[] places;

    /**
     * Creates the sounds of the world.
     *
     * @param audio The audio.
     * @param sounds The sounds.
     * @param emitters The emitter of each sound.
     */
    private Noises(Audio audio, ShortSound[] sounds, SoundEmitter[] emitters)
    {
        this.audio = audio;
        this.sounds = sounds;
        this.emitters = emitters;
        played = new double[sounds.length];
        asked = new boolean[sounds.length];
        places = new double[sounds.length * 2];
        Arrays.fill(played, Double.NEGATIVE_INFINITY);
    }

    /**
     * Asks for a sound at a place of the world, started by {@link #play(double)}; a sound asked twice in a step keeps
     * its first place.
     *
     * @param sound The rank of the sound.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void ask(int sound, double x, double y)
    {
        if (!asked[sound])
        {
            asked[sound] = true;
            places[sound * 2] = x;
            places[sound * 2 + 1] = y;
        }
    }

    /**
     * Starts the sounds asked at the step, the most important first, at most {@value #PER_STEP}.
     *
     * @param time The time of the sounds, in seconds.
     */
    void play(double time)
    {
        int started = 0;
        for (int sound = 0; sound < sounds.length; sound++)
        {
            if (asked[sound] && started < PER_STEP && time - played[sound] >= REPEAT)
            {
                played[sound] = time;
                emitters[sound].setPosition(places[sound * 2], places[sound * 2 + 1]);
                audio.play(sounds[sound], 0, emitters[sound]);
                started++;
            }
            asked[sound] = false;
        }
    }

    /**
     * Releases the sounds.
     */
    void release()
    {
        for (final ShortSound sound : sounds)
        {
            sound.release();
        }
    }

    /**
     * The sounds, the most important first.
     */
    private enum Noise
    {
        /** A building falling. */
        FALLEN("building_fall", Events.FALLEN),
        /** A construction complete. */
        BUILT("built", Events.BUILT),
        /** A training complete. */
        TRAINED("trained", Events.TRAINED),
        /** A mine caved in. */
        CAVED("caved", Events.CAVED),
        /** A goblin's death. */
        GOBLIN_DEATH("goblin_death", Events.GOBLIN_DEATH),
        /** A skeleton falling apart. */
        SKELETON_DEATH("skeleton_collapse", Events.SKELETON_DEATH),
        /** A tree felled. */
        FELLED("felled", Events.FELLED),
        /** A building placed. */
        PLACED("placed", Events.PLACED),
        /** A hit on a building. */
        HIT_BUILDING("hit_building", Events.HIT_BUILDING),
        /** A hit on flesh. */
        HIT_FLESH("hit_flesh", Events.HIT_FLESH),
        /** A hit on bone. */
        HIT_BONE("hit_bone", Events.HIT_BONE),
        /** The cleaver of a goblin's blow. */
        CLEAVER("cleaver", Events.CLEAVER),
        /** The sword of a skeleton's blow. */
        SWORD("sword", Events.SWORD),
        /** The bow of an arrow. */
        BOW("bow", Events.BOW),
        /** The whirl of a sling. */
        SLING("sling", Events.SLING),
        /** Gold dropped at the hall. */
        GOLD("gold_drop", Events.GOLD_DROPPED),
        /** Wood dropped at the hall. */
        WOOD("wood_drop", Events.WOOD_DROPPED),
        /** A worker into a mine. */
        MINE("mine_in", Events.ENTERED),
        /** A hammer stroke. */
        HAMMER("hammer", Events.HAMMER),
        /** A stroke on a tree. */
        STROKE("stroke", Events.STROKE);

        /** The name of its file. */
        private final String file;
        /** The kind of the event it plays for. */
        private final int event;

        /**
         * Creates a sound.
         *
         * @param file The name of its file.
         * @param event The kind of the event it plays for.
         */
        Noise(String file, int event)
        {
            this.file = file;
            this.event = event;
        }
    }
}
