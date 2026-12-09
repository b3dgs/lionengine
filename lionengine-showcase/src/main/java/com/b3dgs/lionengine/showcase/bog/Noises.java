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
package com.b3dgs.lionengine.showcase.bog;

import java.util.Arrays;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * * The sounds of the world (ADR-0272, "Sounds"; ADR-0213, ADR-0284), batch 2: a stroke on a tree, a tree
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
 * again within {@link Soundboard#REPEAT} s.
 * </p>
 */
final class Noises
{
    /** Sound of a stroke on a tree. */
    static final int STROKE = 0;
    /** Sound of a tree felled. */
    static final int FELLED = 1;
    /** Sound of gold dropped. */
    static final int GOLD = 2;
    /** Sound of wood dropped. */
    static final int WOOD = 3;
    /** Sound of a worker into a mine. */
    static final int MINE = 4;
    /** Sound of a hammer stroke. */
    static final int HAMMER = 5;
    /** Sound of a construction complete. */
    static final int BUILT = 6;
    /** Sound of a training complete. */
    static final int TRAINED = 7;
    /** Sound of a mine caved in. */
    static final int CAVED = 8;
    /** Sound of a building placed. */
    static final int PLACED = 9;
    /** The cleaver of a goblin's blow (batch 4). */
    static final int CLEAVER = 10;
    /** The sword of a skeleton's blow. */
    static final int SWORD = 11;
    /** The whirl of a sling. */
    static final int SLING = 12;
    /** The bow of an arrow. */
    static final int BOW = 13;
    /** A hit on flesh. */
    static final int HIT_FLESH = 14;
    /** A hit on bone. */
    static final int HIT_BONE = 15;
    /** A hit on a building. */
    static final int HIT_BUILDING = 16;
    /** A goblin's death. */
    static final int GOBLIN_DEATH = 17;
    /** A skeleton falling apart. */
    static final int SKELETON_DEATH = 18;
    /** A building falling. */
    static final int FALLEN = 19;
    /** Most sounds of the world started a step. */
    static final int PER_STEP = 4;
    /** Distance within which a sound is full, in meters: half the width of the view. */
    static final double NEAR = Lens.VIEW / 2.0;
    /** Distance at which a sound is silent, in meters: half a view outside it. */
    static final double FAR = Lens.VIEW;
    /** The files, by sound. */
    private static final String[] NAMES =
    {
        "stroke", "felled", "gold_drop", "wood_drop", "mine_in", "hammer", "built", "trained", "caved", "placed",
        "cleaver", "sword", "sling", "bow", "hit_flesh", "hit_bone", "hit_building", "goblin_death",
        "skeleton_collapse", "building_fall"
    };
    /** The sounds from the most important. */
    private static final int[] PRIORITY =
    {
        FALLEN, BUILT, TRAINED, CAVED, GOBLIN_DEATH, SKELETON_DEATH, FELLED, PLACED, HIT_BUILDING, HIT_FLESH, HIT_BONE,
        CLEAVER, SWORD, BOW, SLING, GOLD, WOOD, MINE, HAMMER, STROKE
    };
    /** The sound of each event kind, {@code -1} for none. */
    private static final int[] OF_EVENT =
    {
        -1, STROKE, FELLED, GOLD, WOOD, MINE, -1, HAMMER, -1, BUILT, TRAINED, CAVED, PLACED, CLEAVER, SWORD, SLING, BOW,
        HIT_FLESH, HIT_BONE, HIT_BUILDING, -1, GOBLIN_DEATH, SKELETON_DEATH, FALLEN
    };

    /**
     * Loads the sounds of the world.
     *
     * @param cache The cache of the short sounds.
     * @param audio The audio.
     * @return The sounds.
     */
    static Noises load(ShortSoundCache cache, Audio audio)
    {
        final ShortSound[] sounds = new ShortSound[NAMES.length];
        final SoundEmitter[] emitters = new SoundEmitter[NAMES.length];
        for (int i = 0; i < NAMES.length; i++)
        {
            sounds[i] = cache.load(new ResourceKey("sounds/" + NAMES[i] + ".wav"));
            emitters[i] = new SoundEmitter();
        }
        audio.setSpatialRange(NEAR, FAR);
        return new Noises(audio, sounds, emitters);
    }

    /**
     * Returns the sound of an event.
     *
     * @param kind The kind of the event.
     * @return The sound, {@code -1} if none.
     */
    static int of(int kind)
    {
        return kind >= 0 && kind < OF_EVENT.length ? OF_EVENT[kind] : -1;
    }

    /** The audio. */
    private final Audio audio;
    /** The sounds. */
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
     * @param sound The sound.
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
        for (final int sound : PRIORITY)
        {
            if (asked[sound] && started < PER_STEP && time - played[sound] >= Soundboard.REPEAT)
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
}
