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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.hollow.Events;

/**
 * The sounds of the game: the music, the sound of the menu and the sound of each event.
 */
final class Sounds
{
    /** Name of the sound of a blow on a monster, and of a blow on the shield. */
    private static final String BLOW = "hit";
    /** The sound of each event that has one, by decreasing priority. */
    private static final Cue[] CUES =
    {
        new Cue(Events.DEFEAT, "defeat"),
        new Cue(Events.VICTORY, "victory"),
        new Cue(Events.HURT, "hurt"),
        new Cue(Events.PARRY, BLOW),
        new Cue(Events.BURN, "burn"),
        new Cue(Events.START, "start"),
        new Cue(Events.SLAIN, "slain"),
        new Cue(Events.BREAK, "break"),
        new Cue(Events.TIRED, "tired"),
        new Cue(Events.DRINK, "drink"),
        new Cue(Events.EQUIP, "equip"),
        new Cue(Events.GOLD, "gold"),
        new Cue(Events.PICKUP, "pickup"),
        new Cue(Events.REFUSE, "refuse"),
        new Cue(Events.OPEN, "open"),
        new Cue(Events.CLOSE, "close"),
        new Cue(Events.DROP, "drop"),
        new Cue(Events.HIT, BLOW),
        new Cue(Events.GROWL, "growl"),
        new Cue(Events.SHOOT, "shoot"),
        new Cue(Events.SWING, "swing"),
        new Cue(Events.THUNDER, "thunder"),
        new Cue(Events.FIRE, "fire"),
        new Cue(Events.RAIN, "rain"),
        new Cue(Events.WIND, "wind")
    };

    /**
     * Creates the sounds, silent until a backend is attached.
     *
     * @param resources The resources of the game.
     * @return The sounds.
     */
    static GameSounds create(Resources resources)
    {
        final int[] events = new int[CUES.length];
        final ResourceKey[] effects = new ResourceKey[CUES.length];
        for (int i = 0; i < CUES.length; i++)
        {
            events[i] = CUES[i].event();
            effects[i] = effect(CUES[i].name());
        }
        return new GameSounds(resources, new ResourceKey("sounds/music.ogg"), effect("menu"), events, effects);
    }

    /**
     * Returns the key of an effect.
     *
     * @param name The name of its file.
     * @return The key.
     */
    private static ResourceKey effect(String name)
    {
        return new ResourceKey("sounds/" + name + ".wav");
    }

    /**
     * Not to be created.
     */
    private Sounds()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The sound of an event.
     *
     * @param event The event, one of {@link Events}.
     * @param name The name of the file of its sound.
     */
    private record Cue(int event, String name)
    {
        // Row of the table.
    }
}
