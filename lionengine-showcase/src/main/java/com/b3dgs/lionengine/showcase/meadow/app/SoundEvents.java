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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.meadow.Stage;

/**
 * The sounds of Fox Hop: the music of the meadow and of the menu, and the effect of each event of the stage that has
 * one, by priority.
 */
final class SoundEvents
{
    /** Events with a sound, by priority. */
    private static final int[] EVENTS =
    {
        Stage.EVENT_OVER,
        Stage.EVENT_DIE,
        Stage.EVENT_CLEAR,
        Stage.EVENT_LIFE,
        Stage.EVENT_HURT,
        Stage.EVENT_HEART,
        Stage.EVENT_STOMP,
        Stage.EVENT_COIN,
        Stage.EVENT_BUMP,
        Stage.EVENT_JUMP,
        Stage.EVENT_SPLASH
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECTS =
    {
        Assets.OVER,
        Assets.DIE,
        Assets.CLEAR,
        Assets.LIFE,
        Assets.HURT,
        Assets.HEART,
        Assets.STOMP,
        Assets.COIN,
        Assets.BUMP,
        Assets.JUMP,
        Assets.SPLASH
    };

    /**
     * Creates the sounds of the game: the music of the meadow and of the menu, and the effects of the events of the
     * stage, by priority.
     *
     * @param resources The resources of the files of the game.
     * @return The sounds, not attached to a backend.
     */
    static GameSounds createSounds(Resources resources)
    {
        return new GameSounds(resources, Assets.MUSIC, Assets.MENU, EVENTS, EFFECTS);
    }

    /**
     * Private constructor.
     */
    private SoundEvents()
    {
        throw new UnsupportedOperationException();
    }
}
