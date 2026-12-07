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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.composition.DepthObjects;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.DepthLayer;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A corridor of pillars with a door at its end, walked by a camera moving forward: the objects of a world, drawn in
 * depth by their {@link Transformable}, their {@link Depth} and a {@link DepthObjects} (REQ-DEPTH-002, REQ-DEPTH-003,
 * REQ-DEPTH-004, REQ-DOC-001, ADR-0250, ADR-0254).
 *
 * <p>
 * <b>The scene.</b> {@link #PILLARS} pillars stand on the floor ({@code y = 0}), alternately on the left and on the
 * right of the axis at the half-width of the corridor, the first at {@code z = } {@link #FIRST_Z} m and one every
 * {@link #SPACING} m; a door stands on the axis at {@link #DOOR_Z} m; mountains lie {@link #MOUNTAINS_DEPTH} m from
 * the camera, wherever it is. Each pillar and the door is an object of the world with a position and a depth in
 * meters, its {@link Depth} anchored on the middle of its bottom edge so that it stands on its point, attached to the
 * feed with the sprite that draws it. The frame is {@value #WIDTH} by {@value #HEIGHT} pixels and the view
 * {@link #VIEW_WIDTH} m wide: 16 pixels per meter at the reference depth, where the 16 by 48 pillar is 1 m by 3 m.
 * </p>
 *
 * <p>
 * <b>The walk.</b> The camera moves forward on the axis from {@code z = 0} to {@link #LAST_STOP} m, {@link #DOOR_Z}
 * minus 8 m, in two legs of {@link #LEG_SECONDS} s eased by a tween, then the picture fades to black in
 * {@link #FADE_SECONDS} s and the walk starts again. That is all the scene does: no pillar has a law of its own, and
 * nothing is clamped. One projection gives every object its place and its scale, {@code zoom * referenceDepth /
 * distance}: the pillars of a side stand on one screen line through the vanishing point, each one grows as the camera
 * comes nearer until it passes the near limit and disappears, and the nearer ones are drawn over the farther ones.
 * </p>
 *
 * <p>
 * <b>The keys.</b> While it runs, {@link DepthKeys#LEFT} and {@link DepthKeys#RIGHT} narrow and widen the corridor
 * (its half-width, from {@link #MIN_HALF_WIDTH} to {@link #MAX_HALF_WIDTH} m: the pillars of the world are moved),
 * {@link DepthKeys#SINK} and {@link DepthKeys#RISE} lower and raise the camera (from {@link #MIN_HEIGHT} to
 * {@link #MAX_HEIGHT} m), and {@link DepthKeys#BACK} and {@link DepthKeys#FORWARD} change the reference depth of the
 * projection (from {@link #MIN_REFERENCE_DEPTH} to {@link #MAX_REFERENCE_DEPTH} m: the field of view). The three
 * values are drawn at the top of the frame.
 * </p>
 *
 * <p>
 * Headless: the caller owns the image cache, the texture store, the font and the command buffer. The images are
 * loaded and the fade created at the creation, and released by {@link #close()}. The render layer of the font is set
 * to {@link #TEXT_LAYER}.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthCorridorExample implements DepthPlay
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Width of the view at the reference depth, in meters: 16 pixels per meter. */
    public static final double VIEW_WIDTH = 20.0;
    /** Number of pillars, half on each side. */
    public static final int PILLARS = 24;
    /** Depth of the first pillar, in meters. */
    public static final double FIRST_Z = 8.0;
    /** Depth between two pillars, in meters: a pillar every 8 m on each side. */
    public static final double SPACING = 4.0;
    /** Depth of the door, in meters. */
    public static final double DOOR_Z = FIRST_Z + PILLARS * SPACING;
    /** Distance of the mountains from the camera, in meters. */
    public static final double MOUNTAINS_DEPTH = 400.0;
    /** Depth of the camera at the end of the walk, in meters: 8 m before the door. */
    public static final double LAST_STOP = DOOR_Z - 8.0;
    /** Duration of each of the two legs of the walk, in seconds. */
    public static final double LEG_SECONDS = 6.0;
    /** Duration of the fade at each end of the walk, in seconds. */
    public static final double FADE_SECONDS = 1.0;
    /** Half-width of the corridor at the start, in meters. */
    public static final double HALF_WIDTH = 3.0;
    /** Smallest half-width of the corridor, in meters. */
    public static final double MIN_HALF_WIDTH = 1.0;
    /** Largest half-width of the corridor, in meters. */
    public static final double MAX_HALF_WIDTH = 8.0;
    /** Height of the camera at the start, in meters: half the height of a pillar. */
    public static final double CAMERA_HEIGHT = 1.5;
    /** Smallest height of the camera, in meters. */
    public static final double MIN_HEIGHT = 0.25;
    /** Largest height of the camera, in meters. */
    public static final double MAX_HEIGHT = 6.0;
    /** Reference depth at the start, in meters: the view width, the default of a projection. */
    public static final double REFERENCE_DEPTH = 20.0;
    /** Smallest reference depth, in meters. */
    public static final double MIN_REFERENCE_DEPTH = 5.0;
    /** Largest reference depth, in meters. */
    public static final double MAX_REFERENCE_DEPTH = 60.0;
    /** Render layer of the mountains. */
    public static final int BACKGROUND_LAYER = 0;
    /** Render layer of the pillars and of the door. */
    public static final int SCENE_LAYER = 1;
    /** Render layer of the fade. */
    public static final int FADE_LAYER = 2;
    /** Render layer of the values. */
    public static final int TEXT_LAYER = 3;

    /** Top of the mountains with the camera on the floor, in pixels: their foot is then on the horizon. */
    private static final double MOUNTAINS_TOP = 30.0;
    /** Change of the half-width and of the height while a key is held, in meters per second. */
    private static final double METERS_PER_SECOND = 2.0;
    /** Change of the reference depth while a key is held, in meters per second. */
    private static final double DEPTH_PER_SECOND = 10.0;
    /** Anchor of an object standing on its point: the middle of its bottom edge. */
    private static final double ANCHOR_BOTTOM = 1.0;
    /** Left edge and top of the values, in pixels. */
    private static final double TEXT_MARGIN = 4.0;
    /** Tenths, for the values drawn with one decimal. */
    private static final double TENTHS = 10.0;

    /** The world of the pillars and of the door. */
    private final World world = new World();
    /** The positions of the objects. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The depths of the objects. */
    private final TraitStorage<Depth> depths = world.register(Depth.TYPE);
    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
    /** The depth layer that draws the objects. */
    private final DepthLayer scene = new DepthLayer(projection, PILLARS + 1);
    /** The feed of the layer from the world. */
    private final DepthObjects objects = new DepthObjects(world, transformables, depths, scene);
    /** The pillars, in order of depth: even ranks on the left, odd ranks on the right. */
    private final long[] pillarIds = new long[PILLARS];
    /** The values as drawn. */
    private final StringBuilder text = new StringBuilder();
    /** The pillar image. */
    private final Image pillarImage;
    /** The door image. */
    private final Image doorImage;
    /** The mountains image. */
    private final Image mountainsImage;
    /** The mountains, a background at its distance. */
    private final ParallaxLayer background;
    /** The walk of the camera. */
    private final CorridorWalk walk;
    /** The font of the values. */
    private final BitmapFont font;
    /** Half-width of the corridor, in meters. */
    private double halfWidth = HALF_WIDTH;
    /** Height of the camera, in meters. */
    private double cameraHeight = CAMERA_HEIGHT;

    /**
     * Creates the corridor, the camera at its entrance.
     *
     * @param cache The image cache of the game, holding the pillar, the door and the mountains of {@link DepthArt}
     *            (never {@code null}).
     * @param textures The texture store of the render backend, for the fade (never {@code null}).
     * @param font The font of the values (never {@code null}); its render layer is set.
     */
    public DepthCorridorExample(ImageCache cache, TextureStore textures, BitmapFont font)
    {
        super();

        this.font = font;
        pillarImage = cache.load(DepthArt.PILLAR);
        doorImage = cache.load(DepthArt.DOOR);
        mountainsImage = cache.load(DepthArt.MOUNTAINS);
        final Sprite pillar = new Sprite(pillarImage);
        for (int i = 0; i < PILLARS; i++)
        {
            pillarIds[i] = create(side(i) * halfWidth, FIRST_Z + i * SPACING);
            objects.attach(pillarIds[i], pillar);
        }
        objects.attach(create(0.0, DOOR_Z), new Sprite(doorImage));
        world.flush();
        scene.setLayer(SCENE_LAYER);
        background = new ParallaxLayer(mountainsImage);
        background.setOffset(0.0, MOUNTAINS_TOP);
        background.setDepth(MOUNTAINS_DEPTH);
        background.setLayer(BACKGROUND_LAYER);
        walk = new CorridorWalk(textures, new double[]
        {
            0.0, LAST_STOP / 2.0, LAST_STOP
        }, LEG_SECONDS, FADE_SECONDS);
        font.setLayer(TEXT_LAYER);
        write();
    }

    /**
     * Requests an object of the world standing on the floor.
     *
     * @param x The horizontal position, in meters.
     * @param z The depth, in meters.
     * @return The ID of the object, alive after the flush.
     */
    private long create(double x, double z)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, 0.0);
        transformable.setPreviousPosition(x, 0.0);
        final Depth depth = depths.add(id);
        depth.setZ(z);
        depth.setPreviousZ(z);
        depth.setAnchor(Depth.DEFAULT_ANCHOR, ANCHOR_BOTTOM);
        return id;
    }

    /**
     * Returns the side of a pillar.
     *
     * @param index The rank of the pillar in depth.
     * @return {@code -1} for the left, {@code 1} for the right.
     */
    private static double side(int index)
    {
        return index % 2 == 0 ? -1.0 : 1.0;
    }

    /**
     * Returns a value inside its range.
     *
     * @param value The value.
     * @param min The smallest value.
     * @param max The largest value.
     * @return The value, or the limit it passed.
     * @throws IllegalArgumentException If the value is not a number.
     */
    private static double within(double value, double min, double max)
    {
        if (Double.isNaN(value))
        {
            throw new IllegalArgumentException("Not a number");
        }
        return Math.clamp(value, min, max);
    }

    /**
     * Writes the three values as they are drawn.
     */
    private void write()
    {
        text.setLength(0);
        text.append("REFERENCE DEPTH ");
        append(projection.getReferenceDepth());
        text.append(" M   HEIGHT ");
        append(cameraHeight);
        text.append(" M   HALF-WIDTH ");
        append(halfWidth);
        text.append(" M");
    }

    /**
     * Appends a value with one decimal.
     *
     * @param value The value, positive.
     */
    private void append(double value)
    {
        final long tenths = Math.round(value * TENTHS);
        text.append(tenths / (long) TENTHS).append('.').append(tenths % (long) TENTHS);
    }

    /**
     * Returns the projection of the scene.
     *
     * @return The projection.
     */
    public Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the depth layer of the pillars and of the door.
     *
     * @return The depth layer.
     */
    public DepthLayer getScene()
    {
        return scene;
    }

    /**
     * Returns the half-width of the corridor.
     *
     * @return The distance of the pillars from the axis, in meters.
     */
    public double getHalfWidth()
    {
        return halfWidth;
    }

    /**
     * Sets the half-width of the corridor: the pillars of the world move to it at once.
     *
     * @param halfWidth The distance of the pillars from the axis, in meters; kept from {@link #MIN_HALF_WIDTH} to
     *            {@link #MAX_HALF_WIDTH}.
     * @throws IllegalArgumentException If the value is not a number: nothing is changed.
     */
    public void setHalfWidth(double halfWidth)
    {
        this.halfWidth = within(halfWidth, MIN_HALF_WIDTH, MAX_HALF_WIDTH);
        for (int i = 0; i < PILLARS; i++)
        {
            final Transformable transformable = transformables.get(pillarIds[i]);
            transformable.setPosition(side(i) * this.halfWidth, 0.0);
            transformable.setPreviousPosition(side(i) * this.halfWidth, 0.0);
        }
        write();
    }

    /**
     * Returns the height of the camera.
     *
     * @return The height above the floor, in meters.
     */
    public double getCameraHeight()
    {
        return cameraHeight;
    }

    /**
     * Sets the height of the camera.
     *
     * @param height The height above the floor, in meters; kept from {@link #MIN_HEIGHT} to {@link #MAX_HEIGHT}.
     * @throws IllegalArgumentException If the value is not a number: nothing is changed.
     */
    public void setCameraHeight(double height)
    {
        cameraHeight = within(height, MIN_HEIGHT, MAX_HEIGHT);
        write();
    }

    /**
     * Sets the reference depth of the projection: the distance at which a sprite has its authored size.
     *
     * @param depth The reference depth, in meters; kept from {@link #MIN_REFERENCE_DEPTH} to
     *            {@link #MAX_REFERENCE_DEPTH}.
     * @throws IllegalArgumentException If the value is not a number: nothing is changed.
     */
    public void setReferenceDepth(double depth)
    {
        projection.setReferenceDepth(within(depth, MIN_REFERENCE_DEPTH, MAX_REFERENCE_DEPTH));
        write();
    }

    /**
     * Returns the depth of the camera for a frame.
     *
     * @param alpha The interpolation factor.
     * @return The depth between the start and the end of the last step, in meters.
     */
    public double getCameraZ(double alpha)
    {
        return walk.getZ(alpha);
    }

    /**
     * Returns the opacity of the fade.
     *
     * @return The opacity, {@code 0} when the scene is plainly seen and {@code 1} when the picture is black.
     */
    public double getFade()
    {
        return walk.getFade();
    }

    /**
     * Returns the values as they are drawn.
     *
     * @return The text of the three values.
     */
    public String getText()
    {
        return text.toString();
    }

    @Override
    public void update(InputState input, double stepSeconds)
    {
        final double width = DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT);
        if (Double.compare(width, 0.0) != 0)
        {
            setHalfWidth(halfWidth + width * METERS_PER_SECOND * stepSeconds);
        }
        final double height = DepthKeys.axis(input, DepthKeys.SINK, DepthKeys.RISE);
        if (Double.compare(height, 0.0) != 0)
        {
            setCameraHeight(cameraHeight + height * METERS_PER_SECOND * stepSeconds);
        }
        final double depth = DepthKeys.axis(input, DepthKeys.BACK, DepthKeys.FORWARD);
        if (Double.compare(depth, 0.0) != 0)
        {
            setReferenceDepth(projection.getReferenceDepth() + depth * DEPTH_PER_SECOND * stepSeconds);
        }
        walk.update(stepSeconds);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        projection.setCamera(0.0, cameraHeight, walk.getZ(alpha));
        background.render(commands, projection);
        objects.update(alpha);
        scene.render(commands);
        walk.render(commands, WIDTH, HEIGHT, FADE_LAYER);
        font.draw(commands, text, TEXT_MARGIN, TEXT_MARGIN, TextAlign.LEFT, 1, CommandBuffer.NO_TINT);
    }

    @Override
    public void close()
    {
        objects.clear();
        walk.close();
        pillarImage.release();
        doorImage.release();
        mountainsImage.release();
    }
}
