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
package com.b3dgs.lionengine.examples.shadow;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileShadows;

/**
 * Casts shadows in a cave seen from above: the rocks of a tile map, a crate that turns and a door ajar stop the light
 * of a torch and of a lamp (REQ-DOC-001, REQ-SPRITE-023, ADR-0603).
 *
 * <p>
 * The lighting after the world layer has two lights that cast shadows: the torch, at the pointer, with a small source
 * ({@link CommandBuffer#lightSize(float)}), so a nearly sharp shadow, and the lamp, with a large one, so a soft
 * shadow. A gem glows without casting any ({@link CommandBuffer#lightShadows(boolean)}). {@link TileShadows} gives the
 * lighting the borders of the solid tiles in view, then {@link CommandBuffer#occluder(Occluder, float, float, float)}
 * the crate, a solid {@link Occluder#rectangle(double, double, double, double)}, and the door, a thin
 * {@link Occluder#addLine(double, double, double, double)}.
 * </p>
 *
 * <p>
 * The example owns its textures and its map and releases them in {@link #close()}. Runtime thread only; a frame
 * allocates nothing once the buffer and the shapes fit (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class CaveExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;
    /** Side of a tile in pixels. */
    public static final int TILE = 8;
    /** Color where no light goes, {@code 0xRRGGBB}. */
    public static final int AMBIENT = 0x141428;
    /** Radius of the torch light in pixels. */
    public static final float TORCH_RADIUS = 110.0F;
    /** Half length of the source of the torch in pixels. */
    public static final float TORCH_SIZE = 1.0F;
    /** Horizontal place of the center of the crate. */
    public static final float CRATE_X = 60.0F;
    /** Vertical place of the center of the crate. */
    public static final float CRATE_Y = 74.0F;

    /** Color of the torch light. */
    private static final int TORCH_COLOR = 0xFFC070;
    /** Intensity of the torch and of the lamp. */
    private static final float INTENSITY = 1.4F;
    /** Radius of the lamp in pixels. */
    private static final float LAMP_RADIUS = 80.0F;
    /** Half length of the source of the lamp in pixels. */
    private static final float LAMP_SIZE = 6.0F;
    /** Color of the lamp. */
    private static final int LAMP_COLOR = 0x5080FF;
    /** Horizontal place of the lamp. */
    private static final float LAMP_X = 134.0F;
    /** Vertical place of the lamp. */
    private static final float LAMP_Y = 28.0F;
    /** Radius of the glow of the gem in pixels. */
    private static final float GEM_RADIUS = 14.0F;
    /** Color of the gem and of its glow. */
    private static final int GEM_COLOR = 0x40FF80;
    /** Horizontal place of the gem. */
    private static final float GEM_X = 20.5F;
    /** Vertical place of the gem. */
    private static final float GEM_Y = 20.5F;
    /** Side of the gem in pixels. */
    private static final float GEM_SIDE = 3.0F;
    /** Side of the crate in pixels. */
    private static final float CRATE_SIDE = 12.0F;
    /** Color of the crate. */
    private static final int CRATE_COLOR = 0xFFB08050;
    /** Color of the door. */
    private static final int DOOR_COLOR = 0xFFD0A060;
    /** Horizontal place of the hinge of the door. */
    private static final float DOOR_X = 96.0F;
    /** Vertical place of the hinge of the door. */
    private static final float DOOR_Y = 60.0F;
    /** Length of the door in pixels. */
    private static final float DOOR_LENGTH = 16.0F;
    /** Angle of the door in degrees. */
    private static final float DOOR_ANGLE = 40.0F;
    /** Thickness of the door in pixels. */
    private static final float DOOR_WIDTH = 2.0F;
    /** Turn of the crate in degrees per second. */
    private static final double CRATE_SPEED = 20.0;
    /** Opaque alpha of a color. */
    private static final int OPAQUE = 0xFF000000;
    /** Half of a size. */
    private static final float HALF = 0.5F;
    /** Largest number of entries besides the tiles: crate, door and gem. */
    private static final int ENTRIES = 3;
    /** The texture store of the backend. */
    private final TextureStore textures;
    /** The sheets of the map. */
    private final SheetGroup sheets;
    /** The map. */
    private final TileMap map;
    /** The shadows of the rocks. */
    private final TileShadows walls;
    /** The shape of the crate, from its center. */
    private final Occluder crate = Occluder.rectangle(-CRATE_SIDE / 2.0, -CRATE_SIDE / 2.0, CRATE_SIDE, CRATE_SIDE);
    /** The shape of the door, from its hinge. */
    private final Occluder door = new Occluder();
    /** The white texel of the crate, the door and the gem. */
    private final int white;
    /** Angle of the crate in degrees. */
    private double angle;

    /**
     * Creates the cave.
     *
     * @param backend The render backend that presents the frames.
     */
    public CaveExample(RenderBackend backend)
    {
        super();

        textures = backend.getTextureStore();
        white = textures.create(1, 1, new int[]
        {
            -1
        });
        sheets = new SheetGroup(new ImageCache(CaveArt.createResources(), textures));
        sheets.add(CaveArt.TILES, CaveArt.TILES, new SheetGrid(TILE, TILE));
        map = new TileMap(sheets, CaveArt.TILES, WIDTH / TILE, HEIGHT / TILE);
        CaveArt.fill(map);
        walls = new TileShadows(map);
        door.addLine(0.0, 0.0, DOOR_LENGTH, 0.0);
    }

    /**
     * Creates a buffer for the frames of the cave.
     *
     * @return The buffer, of {@link #WIDTH} by {@link #HEIGHT}.
     */
    public static CommandBuffer createCommands()
    {
        return new CommandBuffer(WIDTH, HEIGHT, WIDTH / TILE * (HEIGHT / TILE) + ENTRIES);
    }

    /**
     * Turns the crate.
     *
     * @param stepSeconds The step in seconds.
     */
    public void update(double stepSeconds)
    {
        angle += CRATE_SPEED * stepSeconds;
    }

    /**
     * Adds the entries and the lighting of one frame to a cleared buffer.
     *
     * @param commands The command buffer of the frame, of {@link #createCommands()}.
     * @param torchX The horizontal place of the torch, in logical-frame pixels.
     * @param torchY The vertical place of the torch, in logical-frame pixels, Y down.
     */
    public void render(CommandBuffer commands, float torchX, float torchY)
    {
        map.render(commands, 0, 0, WIDTH, HEIGHT);
        commands.add(white, 0, 0, 1, 1)
                .position(CRATE_X, CRATE_Y)
                .pivot(HALF, HALF)
                .scale(CRATE_SIDE, CRATE_SIDE)
                .rotation((float) angle)
                .tint(CRATE_COLOR);
        commands.add(white, 0, 0, 1, 1)
                .position(DOOR_X, DOOR_Y)
                .pivot(0.0F, HALF)
                .scale(DOOR_LENGTH, DOOR_WIDTH)
                .rotation(DOOR_ANGLE)
                .tint(DOOR_COLOR);
        commands.add(white, 0, 0, 1, 1)
                .position(GEM_X, GEM_Y)
                .pivot(HALF, HALF)
                .scale(GEM_SIDE, GEM_SIDE)
                .tint(OPAQUE | GEM_COLOR);

        commands.lighting(0, AMBIENT);
        commands.light(torchX, torchY, TORCH_RADIUS, TORCH_COLOR, INTENSITY).lightSize(TORCH_SIZE);
        commands.light(LAMP_X, LAMP_Y, LAMP_RADIUS, LAMP_COLOR, INTENSITY).lightSize(LAMP_SIZE);
        commands.light(GEM_X, GEM_Y, GEM_RADIUS, GEM_COLOR, 1.0F).lightShadows(false);
        // The whole cave is in view: no wall outside it can cast a shadow into it.
        walls.render(commands, 0, 0, WIDTH, HEIGHT, 0);
        commands.occluder(crate, CRATE_X, CRATE_Y, (float) angle);
        commands.occluder(door, DOOR_X, DOOR_Y, DOOR_ANGLE);
    }

    /**
     * Releases the map and the textures, which no frame can draw afterwards.
     */
    public void close()
    {
        map.close();
        sheets.release();
        textures.release(white);
    }
}
