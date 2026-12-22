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

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.swing.SwingLauncher;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.hollow.app.Game;

/**
 * The editor launcher of Grim Hollow (ADR-0342, ADR-0367, REQ-EDIT-012): the window and the command line of the editor
 * with the extension of the engine and this one, which gives the resource root of the game, the folder of its {@link
 * Game}, its actions ({@link Game#getActions()}), its scale ({@link #PIXELS_PER_METER}) and the tile count of its
 * auto-tiling rules ({@value #RULES}). The folder holds sprite sheets ({@code sheets/goblin.json}) but no object file,
 * so no object file is paired with a sheet here.
 *
 * <p>
 * The rules are named by the Tiled tileset {@value #TILESET}, whose loader checks them against the
 * {@value #TILE_COUNT} of the tileset: the tile count given is that member, read from the packaged files of the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class GrimHollowEditor implements EditorExtension
{
    /** The auto-tiling rules of the tileset. */
    static final String RULES = "levels/hollow.autotile";
    /** The Tiled tileset that names the rules. */
    static final String TILESET = "levels/hollow.tsj";
    /** The member of the tile count of a Tiled tileset. */
    static final String TILE_COUNT = "tilecount";
    /** Width of the view of the camera of the game at zoom 1, in meters: the camera of its play scene. */
    static final double VIEW_WIDTH = 20.0;
    /**
     * Scale of the game, in logical pixels per meter of its camera at zoom 1 (ADR-0014, ADR-0376): the logical width of
     * its {@link Game} divided by {@link #VIEW_WIDTH}, 32 pixels a meter, a tile being one meter.
     */
    static final double PIXELS_PER_METER = Game.WIDTH / VIEW_WIDTH;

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
        SwingLauncher.run(args, new EngineExtension(), new GrimHollowEditor());
    }

    /**
     * Creates the extension of the game.
     */
    public GrimHollowEditor()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        GameRegistration.register(registry, Game.class, Game.getActions(), PIXELS_PER_METER);
        final Resources resources = PackagedResources.create(Game.class);
        final JsonReader reader = new JsonReader();
        final byte[] bytes = resources.readBytes(new ResourceKey(TILESET), reader.getMaxDocumentSize());
        final int tileCount = reader.read(bytes, TILESET).asObject().get(TILE_COUNT).asInt();
        registry.addTileCount(new ResourceKey(RULES), tileCount);
    }
}
