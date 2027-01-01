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
package com.b3dgs.lionengine.showcase.android;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.colonnade.Game;

/**
 * Moonlit Colonnade on an Android device (ADR-0304, ADR-0637): a finger held on the screen steers and changes the speed
 * of the walk as it goes away from where it was put, a gamepad or a keyboard does too, and the back key ends the demo;
 * the source of the demo is the one of the desktop launcher {@code MoonlitColonnade}.
 *
 * @since 11.0.0
 */
public final class MoonlitColonnadeAndroid extends ShowcaseActivity
{
    /**
     * Creates the activity.
     */
    public MoonlitColonnadeAndroid()
    {
        super(COLONNADE, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    protected Showcase createGame(GameContext context, Resources resources)
    {
        return Game.create(context, resources);
    }
}
