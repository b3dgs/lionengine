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

import com.b3dgs.lionengine.edit.live.BackgroundReloader;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.WaterReloader;
import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.graphics.WaterLoader;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The reloaders of the two engine files of the picture of Fox Hop, which the in-game editor of a development build
 * registers: the background file and the water file, each followed by the one object the game built from it
 * (background-file.md).
 *
 * @since 11.0.0
 */
final class FileReloaders
{
    /**
     * Registers the reloaders of the background and of the water of the game.
     *
     * @param editor The editor.
     * @param resources The resources of the game, which serve the files the documents refer to.
     * @param background The background of the game, built from {@link Backdrop#FILE}, which stays the game's.
     * @param water The water of the game, built from {@link Raster#WATER_FILE}, which stays the game's.
     */
    static void register(LiveEditor editor, Resources resources, Background background, Water water)
    {
        final BackgroundReloader backgrounds = new BackgroundReloader(resources);
        backgrounds.add(Backdrop.FILE, background);
        editor.register(BackgroundLoader.FORMAT, backgrounds);
        final WaterReloader waters = new WaterReloader(resources);
        waters.add(Raster.WATER_FILE, water);
        editor.register(WaterLoader.FORMAT, waters);
    }

    /**
     * Not instantiated.
     */
    private FileReloaders()
    {
        throw new UnsupportedOperationException();
    }
}
