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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoFactory;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The demos of the systems around a game.
 *
 * @since 11.0.0
 */
public enum Systems implements DemoFactory
{
    /** The widgets of a menu. */
    WIDGETS(WidgetsDemo::new),
    /** The keys and the gamepads. */
    INPUT(InputDemo::new),
    /** Sounds with a place. */
    SOUND(SoundDemo::new),
    /** Moves over a time. */
    TWEENS(TweensDemo::new),
    /** A flight played again. */
    REPLAY(ReplayDemo::new),
    /** Two computers. */
    NETWORK(NetworkDemo::new);

    /** What creates the demo. */
    private final DemoFactory factory;

    /**
     * Creates an entry.
     *
     * @param factory What creates the demo.
     */
    Systems(DemoFactory factory)
    {
        this.factory = factory;
    }

    @Override
    public Demo create(DemoKit kit)
    {
        return factory.create(kit);
    }
}
