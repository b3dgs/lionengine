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
package com.b3dgs.lionengine.showcase.coast;

import com.b3dgs.lionengine.runtime.Scene;

/**
 * A run: the race scene (ADR-0454).
 */
final class PlayScene implements Scene
{
    /** The game. */
    private final Game game;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    PlayScene(Game game)
    {
        this.game = game;
    }

    @Override
    public void enter()
    {
        game.setCursorVisible(false);
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        if (controls.wasBack() || controls.wasConfirm())
        {
            game.showMenu();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        game.getControls().renderTouch(game);
    }

    @Override
    public void exit()
    {
        game.setCursorVisible(true);
    }

    @Override
    public void dispose()
    {
        // Nothing to release: the images belong to the game.
    }
}
