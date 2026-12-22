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
package com.b3dgs.lionengine.showcase.reef.app;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.reef.Round;

/**
 * The sounds of the events of a round, over the {@link GameSounds} of the game: the pearls eaten one after the other
 * alternate two pitches.
 */
final class Sounds
{
    /** Sound of a pearl eaten. */
    private static final ResourceKey PEARL = new ResourceKey("sounds/pearl.wav");
    /** Sound of the next pearl eaten, a lower pitch. */
    private static final ResourceKey PEARL2 = new ResourceKey("sounds/pearl2.wav");
    /** Sound of a sea star eaten. */
    private static final ResourceKey STAR = new ResourceKey("sounds/star.wav");
    /** Sound of a jelly eaten. */
    private static final ResourceKey GULP = new ResourceKey("sounds/gulp.wav");
    /** Sound of a puffer caught. */
    private static final ResourceKey CAUGHT = new ResourceKey("sounds/caught.wav");
    /** Jingle of the start of a level. */
    private static final ResourceKey START = new ResourceKey("sounds/start.wav");
    /** Jingle of the end of a level. */
    private static final ResourceKey CLEAR = new ResourceKey("sounds/clear.wav");
    /** Sound of a menu choice. */
    private static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music, OGG Vorbis. */
    private static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Event of the sounds only: a pearl eaten, heard with the other pitch. */
    private static final int OTHER_PEARL = Round.EVENT_HIT << 1;
    /** Events with a sound, the most important first: the first one of a step is played. */
    private static final int[] EVENTS =
    {
        Round.EVENT_CAUGHT,
        Round.EVENT_START,
        Round.EVENT_CLEAR,
        Round.EVENT_GULP,
        Round.EVENT_STAR,
        Round.EVENT_PEARL,
        OTHER_PEARL
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECTS =
    {
        CAUGHT, START, CLEAR, GULP, STAR, PEARL, PEARL2
    };

    /**
     * Creates the sounds of the game, silent until a backend is attached.
     *
     * @param resources The resources of the game.
     * @return The sounds.
     */
    static GameSounds create(Resources resources)
    {
        return new GameSounds(resources, MUSIC, MENU, EVENTS, EFFECTS);
    }

    /** The sounds of the game. */
    private final GameSounds gameSounds;
    /** {@code true} to play the other pitch at the next pearl. */
    private boolean alternate;

    /**
     * Creates the sounds of the rounds.
     *
     * @param gameSounds The sounds of the game.
     */
    Sounds(GameSounds gameSounds)
    {
        this.gameSounds = gameSounds;
    }

    /**
     * Plays the sound of the most important event of a step. Any other sound than a pearl brings back the first pitch.
     *
     * @param events The events, a combination of the event flags of {@link Round}.
     */
    void play(int events)
    {
        if (events != 0)
        {
            final boolean pearl = events == Round.EVENT_PEARL;
            gameSounds.play(pearl && alternate ? OTHER_PEARL : events);
            alternate = pearl && !alternate;
        }
    }
}
