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
import com.b3dgs.lionengine.showcase.demos.app.Game;

/**
 * The technical demos on an Android device (ADR-0642): a menu of demos, each showing one capability of the engine, played
 * by touch, with a gamepad or a keyboard. The back key goes from a demo to the menu, then ends the application; the
 * source of the demos is the one of the desktop launcher {@code TechDemos}.
 *
 * @since 11.0.0
 */
public final class TechDemosAndroid extends ShowcaseActivity
{
    /**
     * Creates the activity.
     */
    public TechDemosAndroid()
    {
        super(DEMOS, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    protected Showcase createGame(GameContext context, Resources resources)
    {
        return Game.create(context, resources);
    }
}
