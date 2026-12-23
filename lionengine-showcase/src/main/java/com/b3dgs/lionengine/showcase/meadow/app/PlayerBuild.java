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

import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The meadow of the player of Fox Hop as the device tests of Android see it (player-editor.md, "Fox Hop"): the editor
 * of a player, the objects of the level the game plays, and the entries of the menu, run on the runtime thread.
 *
 * @since 11.0.0
 */
public final class PlayerBuild
{
    /**
     * Returns the editor of a player of the play scene, for the device tests. Runtime thread only.
     *
     * @param game The game.
     * @return The editor, {@code null} outside of the play scene started by "Edit my meadow".
     */
    public static LiveEditor getEditor(Game game)
    {
        LiveEditor editor = null;
        if (game.getSceneEditing() instanceof PlayerEditing editing)
        {
            editor = editing.getEditor();
        }
        return editor;
    }

    /**
     * Counts the objects of a definition file in the level the game plays, for the device tests. Runtime thread only.
     *
     * @param game The game.
     * @param file The definition file, such as {@code levels/light-crate.json}.
     * @return The objects of the file.
     */
    public static int count(Game game, ResourceKey file)
    {
        int count = 0;
        for (final LevelObject object : game.getAssets().getLevel().getObjects())
        {
            if (file.equals(object.file()))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Starts the play scene with the meadow of the player, as "Play my meadow" does. Runtime thread only.
     *
     * @param game The game, with its writable storage.
     */
    public static void play(Game game)
    {
        game.getMyMeadow().start(MyMeadow.Mode.PLAY);
    }

    /**
     * Resets the meadow of the player, as "Reset my meadow" does. Runtime thread only.
     *
     * @param game The game, with its writable storage.
     */
    public static void reset(Game game)
    {
        game.getMyMeadow().reset();
    }

    /**
     * Private constructor.
     */
    private PlayerBuild()
    {
        throw new UnsupportedOperationException();
    }
}
