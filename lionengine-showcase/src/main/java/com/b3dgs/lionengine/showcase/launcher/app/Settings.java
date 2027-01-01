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
package com.b3dgs.lionengine.showcase.launcher.app;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;
import com.b3dgs.lionengine.showcase.launcher.Shelf;

/**
 * What the launcher keeps from one run to the next beside the language and the display: the game last chosen, which the
 * shelf opens on.
 */
final class Settings implements SettingsContent
{
    /** Member of the settings file: the game, by its constant. */
    private static final String MEMBER_GAME = "game";

    /** The shelf. */
    private final Shelf shelf;

    /**
     * Creates the settings.
     *
     * @param shelf The shelf.
     */
    Settings(Shelf shelf)
    {
        this.shelf = shelf;
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_GAME).value(shelf.getGame().name());
    }

    @Override
    public void read(SettingsReader reader)
    {
        shelf.open(reader.getEnum(MEMBER_GAME, CatalogGame.class, shelf.getGame()));
    }
}
