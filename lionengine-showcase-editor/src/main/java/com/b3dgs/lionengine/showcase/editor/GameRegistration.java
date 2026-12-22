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
package com.b3dgs.lionengine.showcase.editor;

import java.util.List;

import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.showcase.PackagedResources;

/**
 * What the editor extensions of the showcase games share: the resource root, the actions and the scale of a game.
 */
final class GameRegistration
{
    /**
     * Registers the resource root of a game, the folder of its package, where its packaged resources are, the actions
     * it declares and its scale (object-editors.md decision 10, ADR-0370).
     *
     * @param registry The registry of the editor.
     * @param game A class of the game, of its package or of its application sub-package
     *            ({@link PackagedResources#folder(Class)}).
     * @param actions The actions of the game.
     * @param pixelsPerMeter The logical pixels per meter of the camera of the game at zoom 1.
     */
    static void register(EditorRegistry registry, Class<?> game, List<Action> actions, double pixelsPerMeter)
    {
        registry.setPixelsPerMeter(pixelsPerMeter);
        registry.addRoot(PackagedResources.folder(game));
        final int count = actions.size();
        for (int i = 0; i < count; i++)
        {
            registry.addAction(actions.get(i));
        }
    }

    /**
     * Private constructor.
     */
    private GameRegistration()
    {
        throw new UnsupportedOperationException();
    }
}
