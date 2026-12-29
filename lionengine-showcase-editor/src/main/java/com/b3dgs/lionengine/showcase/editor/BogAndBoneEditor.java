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

import java.util.Map;

import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.swing.SwingLauncher;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.bog.app.Game;

/**
 * The editor launcher of Bog and Bone (ADR-0342, ADR-0367, REQ-EDIT-012): the window and the command line of the editor
 * with the extension of the engine and this one, which gives the resource root of the game, the folder of its {@link
 * Game}, its actions ({@link Game#getActions()}), its scale ({@link #PIXELS_PER_METER}) and the tile counts of its
 * auto-tiling rules, those the game reads them with
 * ({@link Game#getTileCounts(com.b3dgs.lionengine.resources.Resources, com.b3dgs.lionengine.render.TextureStore)}, from
 * its packaged files: its code gives the rules to the tilesets, no file names them), and the theme and the English
 * texts its page files are shown with ({@link Game#createPagesTheme}, ADR-0619). The folder holds sprite sheets but no
 * object file, so no object file is paired with a sheet here.
 *
 * @since 11.0.0
 */
public final class BogAndBoneEditor implements EditorExtension
{
    /**
     * Scale of the game, in logical pixels per meter of its camera at zoom 1 (ADR-0014, ADR-0376): 16, a tile being
     * one meter. The world is drawn in a viewport of 512 by 348 pixels of the 640 by 360 logical frame, so the scale
     * is the one of the game ({@code Lens.SCALE}), not the logical width divided by a view width.
     */
    static final double PIXELS_PER_METER = 16.0;

    /**
     * Opens the window of the editor on the data of the game, or runs a command of the command line with the
     * extension of the game then exits with its code.
     *
     * @param args The folders of a project, or a command ({@code schema}, {@code validate} or {@code help}) and its
     *            arguments; none opens the window.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        SwingLauncher.run(args, new BogAndBoneEditor());
    }

    /**
     * Creates the extension of the game.
     */
    public BogAndBoneEditor()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        GameRegistration.register(registry, Game.class, Game.getActions(), PIXELS_PER_METER);
        registry.getPages().setTheme(Game::createPagesTheme);
        registry.getPages().setStrings(GameStrings.gameKey(Language.ENGLISH));
        final Map<ResourceKey, Integer> counts = Game.getTileCounts(PackagedResources.create(Game.class),
                                                                    new TilesetTextures());
        for (final Map.Entry<ResourceKey, Integer> entry : counts.entrySet())
        {
            registry.addTileCount(entry.getKey(), entry.getValue().intValue());
        }
    }
}
