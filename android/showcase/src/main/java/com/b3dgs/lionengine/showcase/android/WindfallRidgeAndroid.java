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
import com.b3dgs.lionengine.showcase.ridge.app.Game;

/**
 * Windfall Ridge on an Android device (ADR-0145): a finger put on the field and pulled back aims a shot and fires it
 * when lifted, a tap on the bar chooses the crop, two fingers brought together show the whole map, two virtual buttons
 * drive at the bottom left and one pauses at the top right; a gamepad plays too; the source of the game is the one of
 * the desktop launcher {@code WindfallRidge}.
 *
 * @since 11.0.0
 */
public final class WindfallRidgeAndroid extends ShowcaseActivity
{
    /**
     * Creates the activity.
     */
    public WindfallRidgeAndroid()
    {
        super(RIDGE, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    protected Showcase createGame(GameContext context, Resources resources)
    {
        final Game game = Game.create(context, resources);
        game.enableNetwork();
        return game;
    }
}
