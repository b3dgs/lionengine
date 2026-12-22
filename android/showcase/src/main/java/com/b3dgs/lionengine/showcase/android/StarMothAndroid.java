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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.nebula.app.Game;

/**
 * Star Moth on an Android device (ADR-0145, ADR-0148): while a finger touches the screen, the moth follows its moves
 * and fires, as the mouse on the desktop; a gamepad plays too; the source of the game is the one of the desktop
 * launcher {@code StarMoth}.
 *
 * @since 11.0.0
 */
public final class StarMothAndroid extends ShowcaseActivity
{
    /**
     * Creates the activity.
     */
    public StarMothAndroid()
    {
        super(NEBULA, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    protected Showcase create(Platform platform, RenderBackend renderer, Resources resources, Log log)
    {
        return Game.create(platform, renderer, resources, System::nanoTime, log);
    }
}
