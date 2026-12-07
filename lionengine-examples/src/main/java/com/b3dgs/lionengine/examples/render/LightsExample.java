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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Lights a dark room: an ambient color, a torch that follows the pointer, a wall and a ball with normal maps, an effect
 * after the world layer that a key turns on and off, and a heads-up display drawn after the lighting (REQ-DOC-001,
 * REQ-SPRITE-016, REQ-SPRITE-017, REQ-FILTER-009, ADR-0209, ADR-0223).
 *
 * <p>
 * Layers: the world (the floor, the wall and the ball) is layer {@value #WORLD_LAYER}. The effect and the lighting are
 * stages of the command buffer added at that layer, so they run in the order they were added, after every entry of the
 * world and before every entry above: {@link CommandBuffer#effect(int, com.b3dgs.lionengine.render.OutputFilter)} when
 * the key is on ({@link #renderWithEffect(CommandBuffer, float, float)}), then
 * {@link CommandBuffer#lighting(int, int)}. The glow of the torch, added over the lit room, is
 * layer {@value #GLOW_LAYER}, and the heads-up display layer {@value #HUD_LAYER}: both stay unlit, and the display
 * stays sharp under the effect.
 * </p>
 *
 * <p>
 * The torch is {@link CommandBuffer#light(float, float, float, int, float)} at the pointer, with its height set by
 * {@link CommandBuffer#lightHeight(float)}: the higher the torch, the flatter the light on a surface. The wall and the
 * ball are {@link Sprite}s whose normal map is set with {@link Sprite#setNormalMap(Image)}: a normal map is an ordinary
 * image of the size of the colors, here made in code and added to the {@link ImageCache}, which a game loads from a
 * file as any other. The floor has none and is lit flat. The effect is the scanlines filter of
 * {@link ScanlinesExample}, which runs on CPU renderers; a renderer that does not run it skips the stage.
 * </p>
 *
 * <p>
 * The example owns its images and its textures and releases them in {@link #close()}. Runtime thread only; rendering
 * allocates nothing once the buffer fits the frame (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class LightsExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;
    /** Layer of the world: the floor, the wall and the ball. */
    public static final int WORLD_LAYER = 0;
    /** Layer of the glow of the torch, above the lighting. */
    public static final int GLOW_LAYER = 1;
    /** Layer of the heads-up display, above the lighting. */
    public static final int HUD_LAYER = 2;
    /** Ambient color of the lighting: a dark blue, {@code 0xRRGGBB}. */
    public static final int AMBIENT = 0x181830;
    /** Color of the torch light, {@code 0xRRGGBB}. */
    public static final int TORCH_COLOR = 0xFFB060;
    /** Radius of the torch light in pixels. */
    public static final float TORCH_RADIUS = 72.0F;
    /** Intensity of the torch light. */
    public static final float TORCH_INTENSITY = 1.2F;
    /** Height of the torch above the room in pixels. */
    public static final float TORCH_HEIGHT = 24.0F;
    /** Number of wall images side by side along the top of the room. */
    public static final int WALLS = WIDTH / LightsArt.WALL_SIDE;
    /** Largest number of entries of a frame: the floor, the walls, the ball, the glow and the display. */
    public static final int ENTRIES = WALLS + 4;
    /** Horizontal position of the center of the ball in pixels. */
    public static final float BALL_X = 100.0F;
    /** Vertical position of the center of the ball in pixels. */
    public static final float BALL_Y = 80.0F;
    /** Vertical position of the center of the walls in pixels. */
    public static final float WALL_Y = 24.0F;
    /** Left edge of the heads-up display in pixels. */
    public static final float HUD_X = 4.0F;
    /** Top edge of the heads-up display in pixels. */
    public static final float HUD_Y = 108.0F;
    /** Width of the heads-up display in pixels. */
    public static final float HUD_WIDTH = 48.0F;
    /** Height of the heads-up display in pixels. */
    public static final float HUD_HEIGHT = 8.0F;
    /** Color of the floor, a tint of a white texel, {@code 0xAARRGGBB}. */
    public static final int FLOOR_TINT = 0xFF6A5A48;
    /** Color of the heads-up display, {@code 0xAARRGGBB}. */
    public static final int HUD_TINT = 0xFF40E060;

    /** Half of the side of the glow image in pixels. */
    private static final int HALF_GLOW = GlowExample.GLOW_SIDE / 2;
    /** Half of the side of a wall image in pixels. */
    private static final double HALF_WALL = LightsArt.WALL_SIDE / 2.0;
    /** Scale of the glow of the torch. */
    private static final float GLOW_SCALE = 2.0F;
    /** Key the images derive from. */
    private static final ResourceKey ROOM = new ResourceKey("examples/lights");
    /** Discriminator of the colors of the wall. */
    private static final String WALL_COLORS = "wall";
    /** Discriminator of the normal map of the wall. */
    private static final String WALL_NORMALS = "wall-normal";
    /** Discriminator of the colors of the ball. */
    private static final String BALL_COLORS = "ball";
    /** Discriminator of the normal map of the ball. */
    private static final String BALL_NORMALS = "ball-normal";

    /** The texture store of the backend. */
    private final TextureStore textures;
    /** The white texel of the floor and the display. */
    private final int white;
    /** The glow of the torch. */
    private final int glow;
    /** The images the sprites draw, released with the example. */
    private final Image[] images;
    /** The wall, drawn side by side. */
    private final Sprite wall;
    /** The ball. */
    private final Sprite ball;

    /**
     * Creates the room: its images in the cache, its textures in the store of the backend, and the effect filter
     * registered on the backend when it does not know it yet.
     *
     * @param backend The render backend that presents the frames.
     * @param cache The image cache of the backend, which owns the thread of the example.
     */
    public LightsExample(RenderBackend backend, ImageCache cache)
    {
        super();

        if (!backend.isSupported(ScanlinesExample.SCANLINES))
        {
            backend.register(new ScanlinesExample());
        }
        textures = backend.getTextureStore();
        white = textures.create(1, 1, new int[]
        {
            0xFFFFFFFF
        });
        glow = textures.create(GlowExample.GLOW_SIDE, GlowExample.GLOW_SIDE, GlowExample.createGlow());
        final Image wallColors = cache.add(ROOM, WALL_COLORS, LightsArt.wallColors());
        final Image wallNormals = cache.add(ROOM, WALL_NORMALS, LightsArt.wallNormals());
        final Image ballColors = cache.add(ROOM, BALL_COLORS, LightsArt.ballColors());
        final Image ballNormals = cache.add(ROOM, BALL_NORMALS, LightsArt.ballNormals());
        images = new Image[]
        {
            wallColors, wallNormals, ballColors, ballNormals
        };
        wall = new Sprite(wallColors);
        wall.setNormalMap(wallNormals);
        wall.setLayer(WORLD_LAYER);
        ball = new Sprite(ballColors);
        ball.setNormalMap(ballNormals);
        ball.setPosition(BALL_X, BALL_Y);
        ball.setLayer(WORLD_LAYER);
    }

    /**
     * Adds the entries and the stages of one frame to a cleared buffer, the effect off: the world, the lighting with
     * the torch at the pointer, then the glow and the display over it.
     *
     * @param commands The command buffer of the frame, of {@link #WIDTH} by {@link #HEIGHT}, at least
     *            {@link #ENTRIES} entries.
     * @param pointerX The horizontal position of the torch, in logical-frame pixels.
     * @param pointerY The vertical position of the torch, in logical-frame pixels, Y down.
     */
    public void render(CommandBuffer commands, float pointerX, float pointerY)
    {
        renderWorld(commands);
        renderLights(commands, pointerX, pointerY);
    }

    /**
     * Adds the entries and the stages of one frame to a cleared buffer, the effect on: the world, the effect after
     * the world layer, the lighting with the torch at the pointer, then the glow and the display over it. The effect
     * is added before the lighting, so it runs first.
     *
     * @param commands The command buffer of the frame, of {@link #WIDTH} by {@link #HEIGHT}, at least
     *            {@link #ENTRIES} entries.
     * @param pointerX The horizontal position of the torch, in logical-frame pixels.
     * @param pointerY The vertical position of the torch, in logical-frame pixels, Y down.
     */
    public void renderWithEffect(CommandBuffer commands, float pointerX, float pointerY)
    {
        renderWorld(commands);
        commands.effect(WORLD_LAYER, ScanlinesExample.SCANLINES);
        renderLights(commands, pointerX, pointerY);
    }

    /**
     * Adds the entries of the world: the floor, the walls and the ball, the last two with their normal map.
     *
     * @param commands The command buffer of the frame.
     */
    private void renderWorld(CommandBuffer commands)
    {
        commands.add(white, 0, 0, 1, 1).scale(WIDTH, HEIGHT).tint(FLOOR_TINT).layer(WORLD_LAYER);
        for (int i = 0; i < WALLS; i++)
        {
            wall.render(commands, (double) i * LightsArt.WALL_SIDE + HALF_WALL, WALL_Y);
        }
        ball.render(commands);
    }

    /**
     * Adds the lighting after the world layer with the torch, then the glow and the display above it.
     *
     * @param commands The command buffer of the frame.
     * @param pointerX The horizontal position of the torch.
     * @param pointerY The vertical position of the torch.
     */
    private void renderLights(CommandBuffer commands, float pointerX, float pointerY)
    {
        commands.lighting(WORLD_LAYER, AMBIENT);
        commands.light(pointerX, pointerY, TORCH_RADIUS, TORCH_COLOR, TORCH_INTENSITY).lightHeight(TORCH_HEIGHT);
        commands.add(glow, 0, 0, GlowExample.GLOW_SIDE, GlowExample.GLOW_SIDE)
                .position(pointerX, pointerY)
                .pivot(HALF_GLOW, HALF_GLOW)
                .scale(GLOW_SCALE, GLOW_SCALE)
                .tint(GlowExample.GLOW_TINT)
                .layer(GLOW_LAYER)
                .blend(BlendMode.ADDITIVE);
        commands.add(white, 0, 0, 1, 1)
                .position(HUD_X, HUD_Y)
                .scale(HUD_WIDTH, HUD_HEIGHT)
                .tint(HUD_TINT)
                .layer(HUD_LAYER);
    }

    /**
     * Releases the images and the textures of the room, which no frame can draw afterwards.
     */
    public void close()
    {
        for (final Image image : images)
        {
            image.release();
        }
        textures.release(white);
        textures.release(glow);
    }

    /**
     * Draws one frame of the room with a backend, the effect off, then releases it.
     *
     * @param backend The render backend that presents the frame.
     * @param cache The image cache of the backend.
     * @param pointerX The horizontal position of the torch, in logical-frame pixels.
     * @param pointerY The vertical position of the torch, in logical-frame pixels, Y down.
     */
    public static void run(RenderBackend backend, ImageCache cache, float pointerX, float pointerY)
    {
        final LightsExample room = new LightsExample(backend, cache);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, ENTRIES);
        room.render(commands, pointerX, pointerY);
        backend.present(commands);
        room.close();
    }
}
