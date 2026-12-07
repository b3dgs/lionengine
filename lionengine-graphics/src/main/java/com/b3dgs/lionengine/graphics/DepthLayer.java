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
package com.b3dgs.lionengine.graphics;

import java.util.Arrays;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A layer of sprites placed in a world with depth and drawn in perspective: each object is a {@link Sprite} at a world
 * position {@code (x, y, z)}, and the layer gives it its place and its scale on screen through a {@link Projection},
 * draws the far objects first and leaves out those that cannot be seen (REQ-DEPTH-002, ADR-0250, ADR-0252).
 *
 * <pre>
 * final Projection projection = new Projection(320, 180, 20.0);
 * final DepthLayer scene = new DepthLayer(projection, 256);
 * scene.add(pillar, -3.0, 0.0, 20.0);
 * scene.add(pillar, 3.0, 0.0, 26.0);
 * // each frame:
 * projection.setCamera(0.0, 1.5, cameraZ);
 * scene.render(commands);
 * </pre>
 *
 * <p>
 * Units and axes are those of the projection: the world in meters, X to the right, Y up, Z away from the viewer; the
 * screen in pixels of the logical frame, Y down. An object is addressed by the handle {@link #add} returns, a plain
 * {@code int} that stays valid until {@link #remove(int)} or {@link #clear()}; a removed handle is refused until a
 * later {@link #add} gives it again. Per object: its position, its sprite, a scale ({@code 1} by default, a negative
 * one mirrors), an anchor, a tint, an alpha and a visibility flag.
 * </p>
 *
 * <p>
 * <b>Drawing.</b> {@link #render(CommandBuffer)} reads each sprite as it is at that moment (its frame, scale, rotation,
 * pivot, tint, alpha and normal map) and writes one render command per object drawn, at the render layer of this
 * layer ({@link #setLayer(int)}; the layer of the sprite is not used). With {@code s} the scale the projection gives
 * to the depth of the object:
 * </p>
 * <ul>
 * <li>the scale of the command is the scale of the sprite, times the scale of the object, times {@code s};</li>
 * <li>the command is placed so that the anchor of the scaled frame, before any rotation, is at the projected point; a
 * rotated sprite turns about its own pivot from there. The anchor is a fraction of the frame from its top-left corner,
 * {@code (0.5, 1.0)} by default: the bottom center, so that an object stands on its world point;</li>
 * <li>the tint and the alpha are those of the sprite, of the object and of the depth cue multiplied together.</li>
 * </ul>
 *
 * <p>
 * <b>Order.</b> From the farthest to the nearest, by decreasing {@code z}; objects at the same depth in order of
 * addition. The order does not depend on the camera: it is kept between frames and sorted again only after an object
 * was added or moved in depth, in a linear pass when it is nearly right and at most {@code n log n} steps otherwise.
 * </p>
 *
 * <p>
 * <b>Not drawn.</b> An object whose visibility flag is off; behind the near limit or beyond the far limit of the
 * projection; whose frame is empty or whose scale is zero; whose drawn size, the larger side of its scaled frame, is
 * under the minimum size ({@link #DEFAULT_MINIMUM_SIZE} pixel by default); whose drawn bounds lie entirely outside
 * the frame of the projection (for a rotated sprite, the circle about its pivot through its farthest corner, so that
 * no visible pixel is ever left out); or whose scale or place a render command cannot hold, a scale that a
 * {@code float} would store as zero or as infinite.
 * </p>
 *
 * <p>
 * Several objects may share one sprite; objects that show different frames at the same time take one sprite each. The
 * layer owns neither the sprites nor their images: the game keeps them loaded while the layer draws. No image is
 * resized or copied. The layer preallocates room for its capacity and doubles it at the {@link #add} that finds it
 * full: nothing else allocates, neither the rendering nor a setter. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthLayer
{
    /** Smallest drawn size of an object of a new layer, in pixels. */
    public static final double DEFAULT_MINIMUM_SIZE = 0.5;
    /** Horizontal anchor of a new object, as a fraction of its frame: the center. */
    public static final double DEFAULT_ANCHOR_X = 0.5;
    /** Vertical anchor of a new object, as a fraction of its frame from its top: the bottom. */
    public static final double DEFAULT_ANCHOR_Y = 1.0;

    /** Growth factor of a full layer. */
    private static final int GROWTH = 2;
    /** Half, to round to the nearest. */
    private static final double HALF = 0.5;
    /** Separator of the values of an error. */
    private static final String SEPARATOR = ", ";
    /** Name of a sprite, for an error. */
    private static final String NAME_SPRITE = "Sprite";

    /** The projection. */
    private final Projection projection;
    /** The draw order. */
    private final DepthOrder order;
    /** The depth cue. */
    private final DepthCue cue = new DepthCue();
    /** Sprites by handle, {@code null} for a handle without object. */
    private Sprite[] sprites;
    /** Horizontal positions by handle, in meters. */
    private double[] xs;
    /** Vertical positions by handle, in meters. */
    private double[] ys;
    /** Depths by handle, in meters. */
    private double[] zs;
    /** Horizontal scales by handle. */
    private double[] scalesX;
    /** Vertical scales by handle. */
    private double[] scalesY;
    /** Horizontal anchors by handle, as fractions of the frame. */
    private double[] anchorsX;
    /** Vertical anchors by handle, as fractions of the frame. */
    private double[] anchorsY;
    /** Tints by handle. */
    private int[] tints;
    /** Alphas by handle. */
    private double[] alphas;
    /** Visibility flags by handle. */
    private boolean[] visibles;
    /** Order of addition by handle. */
    private long[] serials;
    /** Handles free to be given again. */
    private int[] free;
    /** Number of free handles. */
    private int freeCount;
    /** First handle never given. */
    private int next;
    /** Number of objects. */
    private int count;
    /** Order of addition of the next object. */
    private long serial;
    /** Render layer of the commands. */
    private int layer;
    /** Smallest drawn size of an object, in pixels. */
    private double minimumSize = DEFAULT_MINIMUM_SIZE;
    /** Step the scale of the depth is rounded to, {@code 0} for none. */
    private double scaleStep;
    /** Number of commands written by the last rendering. */
    private int drawn;

    /**
     * Creates an empty layer.
     *
     * @param projection The projection that places the objects; several layers may share one (never {@code null}).
     * @param capacity The number of objects the layer holds before growing, at least {@code 1}.
     * @throws IllegalArgumentException If the projection is {@code null} or the capacity is below {@code 1}.
     */
    public DepthLayer(Projection projection, int capacity)
    {
        super();

        ImageCache.checkNotNull(projection, "Projection");
        if (capacity < 1)
        {
            throw new IllegalArgumentException("Capacity not positive: " + capacity);
        }
        this.projection = projection;
        order = new DepthOrder(capacity);
        sprites = new Sprite[capacity];
        xs = new double[capacity];
        ys = new double[capacity];
        zs = new double[capacity];
        scalesX = new double[capacity];
        scalesY = new double[capacity];
        anchorsX = new double[capacity];
        anchorsY = new double[capacity];
        tints = new int[capacity];
        alphas = new double[capacity];
        visibles = new boolean[capacity];
        serials = new long[capacity];
        free = new int[capacity];
    }

    /**
     * Returns the projection.
     *
     * @return The projection that places the objects.
     */
    public Projection getProjection()
    {
        return projection;
    }

    /**
     * Adds an object: a sprite at a world position, with a scale of {@code 1}, the anchor at the bottom center of its
     * frame ({@link #DEFAULT_ANCHOR_X}, {@link #DEFAULT_ANCHOR_Y}), no tint, an alpha of {@code 1}, visible. A full
     * layer doubles its capacity first, the only allocation of the layer.
     *
     * @param sprite The sprite drawn for the object, read at each rendering and not owned (never {@code null}).
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @param z The depth, in meters, a larger one being farther, finite.
     * @return The handle of the object, from {@code 0}: a removed handle is given again before a new one, the one
     *         removed last first.
     * @throws IllegalArgumentException If the sprite is {@code null} or a coordinate is not finite; nothing is added.
     */
    public int add(Sprite sprite, double x, double y, double z)
    {
        ImageCache.checkNotNull(sprite, NAME_SPRITE);
        checkPosition(x, y, z);
        final int handle;
        if (freeCount > 0)
        {
            freeCount--;
            handle = free[freeCount];
        }
        else
        {
            if (next == sprites.length)
            {
                grow();
            }
            handle = next;
            next++;
        }
        sprites[handle] = sprite;
        xs[handle] = x;
        ys[handle] = y;
        zs[handle] = z;
        scalesX[handle] = 1.0;
        scalesY[handle] = 1.0;
        anchorsX[handle] = DEFAULT_ANCHOR_X;
        anchorsY[handle] = DEFAULT_ANCHOR_Y;
        tints[handle] = CommandBuffer.NO_TINT;
        alphas[handle] = 1.0;
        visibles[handle] = true;
        serials[handle] = serial;
        serial++;
        count++;
        order.add(handle);
        return handle;
    }

    /**
     * Removes an object. Its handle is refused from now on, until {@link #add} gives it again.
     *
     * @param handle The handle of the object.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public void remove(int handle)
    {
        check(handle);
        sprites[handle] = null;
        free[freeCount] = handle;
        freeCount++;
        count--;
        order.remove();
    }

    /**
     * Removes every object. Every handle is refused from now on, and the next objects take the handles from
     * {@code 0} again. The capacity is kept.
     */
    public void clear()
    {
        Arrays.fill(sprites, 0, next, null);
        freeCount = 0;
        next = 0;
        count = 0;
        serial = 0L;
        order.clear();
    }

    /**
     * Returns the number of objects.
     *
     * @return The number of objects of the layer, drawn or not.
     */
    public int size()
    {
        return count;
    }

    /**
     * Returns the capacity.
     *
     * @return The number of objects the layer holds before growing: the capacity it was created with, doubled each
     *         time an {@link #add} found the layer full. A handle is always below it.
     */
    public int getCapacity()
    {
        return sprites.length;
    }

    /**
     * Sets the position of an object. A change of depth changes its place in the draw order at the next rendering; at
     * its new depth it is drawn after the objects added before it.
     *
     * @param handle The handle of the object.
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @param z The depth, in meters, finite.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer or a coordinate is not
     *             finite; nothing is changed.
     */
    public void setPosition(int handle, double x, double y, double z)
    {
        check(handle);
        checkPosition(x, y, z);
        xs[handle] = x;
        ys[handle] = y;
        if (Double.compare(zs[handle], z) != 0)
        {
            zs[handle] = z;
            order.moved();
        }
    }

    /**
     * Returns the horizontal position of an object.
     *
     * @param handle The handle of the object.
     * @return The position, in meters.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getX(int handle)
    {
        check(handle);
        return xs[handle];
    }

    /**
     * Returns the vertical position of an object.
     *
     * @param handle The handle of the object.
     * @return The position, in meters, Y up.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getY(int handle)
    {
        check(handle);
        return ys[handle];
    }

    /**
     * Returns the depth of an object.
     *
     * @param handle The handle of the object.
     * @return The depth, in meters.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getZ(int handle)
    {
        check(handle);
        return zs[handle];
    }

    /**
     * Sets the sprite of an object.
     *
     * @param handle The handle of the object.
     * @param sprite The sprite drawn for the object, read at each rendering and not owned (never {@code null}).
     * @throws IllegalArgumentException If the handle is not that of an object of the layer or the sprite is
     *             {@code null}; nothing is changed.
     */
    public void setSprite(int handle, Sprite sprite)
    {
        check(handle);
        ImageCache.checkNotNull(sprite, NAME_SPRITE);
        sprites[handle] = sprite;
    }

    /**
     * Returns the sprite of an object.
     *
     * @param handle The handle of the object.
     * @return The sprite.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public Sprite getSprite(int handle)
    {
        check(handle);
        return sprites[handle];
    }

    /**
     * Sets the scale of an object, multiplied with the scale of its sprite and the scale of its depth: {@code 2} for
     * an object twice as large as its sprite at the same depth.
     *
     * @param handle The handle of the object.
     * @param x The horizontal scale, finite; a negative one mirrors, {@code 0} hides the object.
     * @param y The vertical scale, finite; a negative one flips, {@code 0} hides the object.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer or a scale is not finite;
     *             nothing is changed.
     */
    public void setScale(int handle, double x, double y)
    {
        check(handle);
        checkFinite("Scale", x, y);
        scalesX[handle] = x;
        scalesY[handle] = y;
    }

    /**
     * Returns the horizontal scale of an object.
     *
     * @param handle The handle of the object.
     * @return The scale, {@code 1} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getScaleX(int handle)
    {
        check(handle);
        return scalesX[handle];
    }

    /**
     * Returns the vertical scale of an object.
     *
     * @param handle The handle of the object.
     * @return The scale, {@code 1} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getScaleY(int handle)
    {
        check(handle);
        return scalesY[handle];
    }

    /**
     * Sets the anchor of an object: the point of the frame of its sprite drawn at its projected position, as
     * fractions of the frame from its top-left corner. {@code (0.5, 1.0)} is the bottom center, for what stands on
     * the floor; {@code (0.5, 0.5)} the center, for what flies; {@code (0.5, 0.0)} the top center, for what hangs. A
     * mirrored object keeps the same point of its picture at that position.
     *
     * @param handle The handle of the object.
     * @param x The horizontal anchor, finite; outside [0, 1] for a point outside the frame.
     * @param y The vertical anchor, from the top, finite; outside [0, 1] for a point outside the frame.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer or a value is not finite;
     *             nothing is changed.
     */
    public void setAnchor(int handle, double x, double y)
    {
        check(handle);
        checkFinite("Anchor", x, y);
        anchorsX[handle] = x;
        anchorsY[handle] = y;
    }

    /**
     * Returns the horizontal anchor of an object.
     *
     * @param handle The handle of the object.
     * @return The anchor, as a fraction of the frame; {@link #DEFAULT_ANCHOR_X} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getAnchorX(int handle)
    {
        check(handle);
        return anchorsX[handle];
    }

    /**
     * Returns the vertical anchor of an object.
     *
     * @param handle The handle of the object.
     * @return The anchor, as a fraction of the frame from its top; {@link #DEFAULT_ANCHOR_Y} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getAnchorY(int handle)
    {
        check(handle);
        return anchorsY[handle];
    }

    /**
     * Sets the tint of an object, multiplied channel by channel with the tint of its sprite and of the depth cue.
     *
     * @param handle The handle of the object.
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public void setTint(int handle, int argb)
    {
        check(handle);
        tints[handle] = argb;
    }

    /**
     * Returns the tint of an object.
     *
     * @param handle The handle of the object.
     * @return The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public int getTint(int handle)
    {
        check(handle);
        return tints[handle];
    }

    /**
     * Sets the alpha of an object, multiplied with the alpha of its sprite and of the depth cue.
     *
     * @param handle The handle of the object.
     * @param alpha The alpha, in [0, 1]: {@code 1} opaque, {@code 0} invisible.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer or the alpha is outside
     *             [0, 1] or not a number; nothing is changed.
     */
    public void setAlpha(int handle, double alpha)
    {
        check(handle);
        checkAlpha(alpha);
        alphas[handle] = alpha;
    }

    /**
     * Returns the alpha of an object.
     *
     * @param handle The handle of the object.
     * @return The alpha, in [0, 1]; {@code 1} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public double getAlpha(int handle)
    {
        check(handle);
        return alphas[handle];
    }

    /**
     * Shows or hides an object. A hidden object keeps its handle, its values and its place in the order.
     *
     * @param handle The handle of the object.
     * @param visible {@code true} to draw the object, {@code false} to leave it out.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public void setVisible(int handle, boolean visible)
    {
        check(handle);
        visibles[handle] = visible;
    }

    /**
     * Tells whether an object is shown: its visibility flag, not whether the last rendering drew it.
     *
     * @param handle The handle of the object.
     * @return {@code true} by default.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    public boolean isVisible(int handle)
    {
        check(handle);
        return visibles[handle];
    }

    /**
     * Sets the render layer of the commands the layer writes.
     *
     * @param layer The render layer of the command buffer.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the render layer of the commands.
     *
     * @return The render layer, {@code 0} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the smallest drawn size: an object whose scaled frame is smaller than it on its larger side is not drawn.
     *
     * @param pixels The size, in pixels of the logical frame, finite and at least {@code 0} ({@code 0} to draw every
     *            size).
     * @throws IllegalArgumentException If the size is negative or not finite; nothing is changed.
     */
    public void setMinimumSize(double pixels)
    {
        checkNotNegative("Minimum size", pixels);
        minimumSize = pixels;
    }

    /**
     * Returns the smallest drawn size.
     *
     * @return The size, in pixels; {@link #DEFAULT_MINIMUM_SIZE} by default.
     */
    public double getMinimumSize()
    {
        return minimumSize;
    }

    /**
     * Sets the scale step, for pixel art that must not be drawn at every size: the scale of the depth is rounded to
     * the nearest multiple of the step, and never under one step, before it multiplies the scale of the sprite and of
     * the object. The position stays exact, so the anchors stay on their lines.
     *
     * @param step The step, for example {@code 0.0625} for sixteenths, finite and at least {@code 0}; {@code 0} for a
     *            continuous scale.
     * @throws IllegalArgumentException If the step is negative or not finite; nothing is changed.
     */
    public void setScaleStep(double step)
    {
        checkNotNegative("Scale step", step);
        scaleStep = step;
    }

    /**
     * Returns the scale step.
     *
     * @return The step, {@code 0} by default: a continuous scale.
     */
    public double getScaleStep()
    {
        return scaleStep;
    }

    /**
     * Sets the depth cue: the objects fade with their distance from the camera. Unchanged up to the start distance,
     * they take the tint and the alpha given from the end distance on, linearly in between. The tint multiplies the
     * colors, so it darkens toward a color; the alpha fades toward what is behind.
     *
     * @param start The distance up to which nothing changes, in meters, finite and at least {@code 0}.
     * @param end The distance from which the tint and the alpha are complete, in meters, finite and above the start.
     * @param tint The tint at the end distance, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     * @param alpha The alpha at the end distance, in [0, 1].
     * @throws IllegalArgumentException If the distances are not finite, negative or not ordered, or the alpha is
     *             outside [0, 1] or not a number; nothing is changed.
     */
    public void setDepthCue(double start, double end, int tint, double alpha)
    {
        if (!(start >= 0.0 && Double.isFinite(end) && start < end))
        {
            throw new IllegalArgumentException("Depth cue distances not positive, finite and ordered: "
                                               + start
                                               + SEPARATOR
                                               + end);
        }
        checkAlpha(alpha);
        cue.set(start, end, tint, alpha);
    }

    /**
     * Removes the depth cue.
     */
    public void clearDepthCue()
    {
        cue.clear();
    }

    /**
     * Draws the layer for the camera of its projection: one render command per object drawn, from the farthest to the
     * nearest, added to the commands in the current viewport of the buffer.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If the image or the normal map of a sprite to draw is released: the objects
     *             before it are written.
     */
    public void render(CommandBuffer commands)
    {
        ImageCache.checkNotNull(commands, "Commands");
        order.update(sprites, zs, serials);
        drawn = 0;
        final int size = order.size();
        for (int rank = 0; rank < size; rank++)
        {
            if (draw(commands, order.get(rank)))
            {
                drawn++;
            }
        }
    }

    /**
     * Returns the number of objects the last rendering drew.
     *
     * @return The number of render commands written by the last {@link #render(CommandBuffer)}, {@code 0} before the
     *         first.
     */
    public int getDrawn()
    {
        return drawn;
    }

    /**
     * Draws an object, unless it cannot be seen.
     *
     * @param commands The command buffer of the frame.
     * @param handle The handle of the object.
     * @return {@code true} if a command was written.
     */
    private boolean draw(CommandBuffer commands, int handle)
    {
        final double z = zs[handle];
        final double depthScale = projection.getScale(z);
        boolean written = false;
        if (visibles[handle] && depthScale > 0.0)
        {
            final Sprite sprite = sprites[handle];
            final double step = step(depthScale);
            final double scaleX = sprite.getScaleX() * scalesX[handle] * step;
            final double scaleY = sprite.getScaleY() * scalesY[handle] * step;
            final double anchorX = anchorsX[handle] * sprite.getWidth() - sprite.getPivotX();
            final double anchorY = anchorsY[handle] * sprite.getHeight() - sprite.getPivotY();
            final double x = projection.toScreenX(xs[handle], z) - scaleX * anchorX;
            final double y = projection.toScreenY(ys[handle], z) - scaleY * anchorY;
            if (isLarge(sprite, scaleX, scaleY)
                && isInFrame(sprite, x, y, scaleX, scaleY)
                && isWritable(x, y, scaleX, scaleY))
            {
                written = write(commands, handle, x, y, scaleX, scaleY);
            }
        }
        return written;
    }

    /**
     * Rounds the scale of a depth to the scale step.
     *
     * @param scale The scale of the depth, positive.
     * @return The nearest multiple of the step, at least one step; the scale itself without a step, or with a step so
     *         small that the scale holds more of them than a {@code double} can count.
     */
    private double step(double scale)
    {
        final double stepped;
        if (scaleStep > 0.0)
        {
            final double steps = Math.floor(scale / scaleStep + HALF);
            stepped = Double.isInfinite(steps) ? scale : Math.max(scaleStep, steps * scaleStep);
        }
        else
        {
            stepped = scale;
        }
        return stepped;
    }

    /**
     * Tells whether the drawn size of a sprite is large enough: not flat, and at least the minimum size on its larger
     * side.
     *
     * @param sprite The sprite.
     * @param scaleX The horizontal scale of the command.
     * @param scaleY The vertical scale of the command.
     * @return {@code true} if the sprite may be drawn.
     */
    private boolean isLarge(Sprite sprite, double scaleX, double scaleY)
    {
        final double width = sprite.getWidth() * Math.abs(scaleX);
        final double height = sprite.getHeight() * Math.abs(scaleY);
        return width > 0.0 && height > 0.0 && Math.max(width, height) >= minimumSize;
    }

    /**
     * Tells whether the drawn bounds of a sprite reach into the frame of the projection: the scaled frame of a sprite
     * that is not rotated, the circle about the pivot through the farthest corner of a rotated one.
     *
     * @param sprite The sprite.
     * @param x The horizontal position of its pivot, in pixels.
     * @param y The vertical position of its pivot, in pixels, Y down.
     * @param scaleX The horizontal scale of the command.
     * @param scaleY The vertical scale of the command.
     * @return {@code true} if a pixel of the sprite may be in the frame; {@code false} for bounds that are not numbers.
     */
    private boolean isInFrame(Sprite sprite, double x, double y, double scaleX, double scaleY)
    {
        final double left = -sprite.getPivotX() * scaleX;
        final double right = (sprite.getWidth() - sprite.getPivotX()) * scaleX;
        final double top = -sprite.getPivotY() * scaleY;
        final double bottom = (sprite.getHeight() - sprite.getPivotY()) * scaleY;
        final int width = projection.getFrameWidth();
        final int height = projection.getFrameHeight();
        final boolean inFrame;
        if (Math.abs(sprite.getRotation()) > 0.0)
        {
            final double reachX = Math.max(Math.abs(left), Math.abs(right));
            final double reachY = Math.max(Math.abs(top), Math.abs(bottom));
            final double radius = Math.sqrt(reachX * reachX + reachY * reachY);
            inFrame = isOver(x - radius, x + radius, width) && isOver(y - radius, y + radius, height);
        }
        else
        {
            inFrame = isOver(x + Math.min(left, right), x + Math.max(left, right), width)
                      && isOver(y + Math.min(top, bottom), y + Math.max(top, bottom), height);
        }
        return inFrame;
    }

    /**
     * Tells whether a render command can hold the place and the scale of an object: a command stores them as
     * {@code float}, where a scale too small becomes {@code 0} and a value too large becomes infinite.
     *
     * @param x The horizontal position of the pivot, in pixels.
     * @param y The vertical position of the pivot, in pixels, Y down.
     * @param scaleX The horizontal scale of the command.
     * @param scaleY The vertical scale of the command.
     * @return {@code true} if both scales are in the range of the normal {@code float} values and both positions
     *         within the largest one.
     */
    private static boolean isWritable(double x, double y, double scaleX, double scaleY)
    {
        return isScale(scaleX) && isScale(scaleY) && Math.abs(x) <= Float.MAX_VALUE && Math.abs(y) <= Float.MAX_VALUE;
    }

    /**
     * Tells whether a scale is in the range of the normal {@code float} values.
     *
     * @param scale The scale.
     * @return {@code true} if its size is neither under the smallest normal {@code float} nor over the largest.
     */
    private static boolean isScale(double scale)
    {
        final double size = Math.abs(scale);
        return size >= Float.MIN_NORMAL && size <= Float.MAX_VALUE;
    }

    /**
     * Tells whether a span reaches into the frame on one axis.
     *
     * @param min The start of the span, in pixels.
     * @param max The end of the span, in pixels.
     * @param size The size of the frame on the axis, in pixels.
     * @return {@code true} if the span ends after {@code 0} and starts before the size.
     */
    private static boolean isOver(double min, double max, int size)
    {
        return max > 0.0 && min < size;
    }

    /**
     * Writes the command of an object: the one its sprite writes for itself, then the scale, the layer, the tint and
     * the alpha of the object in depth.
     *
     * @param commands The command buffer of the frame.
     * @param handle The handle of the object.
     * @param x The horizontal position of the pivot, in pixels.
     * @param y The vertical position of the pivot, in pixels, Y down.
     * @param scaleX The horizontal scale of the command.
     * @param scaleY The vertical scale of the command.
     * @return {@code true} if a command was written, {@code false} for an empty frame.
     */
    private boolean write(CommandBuffer commands, int handle, double x, double y, double scaleX, double scaleY)
    {
        final Sprite sprite = sprites[handle];
        final int before = commands.size();
        sprite.render(commands, x, y);
        final boolean written = commands.size() > before;
        if (written)
        {
            final double amount = cue.getAmount(projection.getDistance(zs[handle]));
            int tint = tints[handle];
            double alpha = sprite.getAlpha() * alphas[handle];
            if (amount > 0.0)
            {
                tint = DepthCue.multiply(tint, cue.getTint(amount));
                alpha *= cue.getAlpha(amount);
            }
            commands.scale((float) scaleX, (float) scaleY).alpha((float) alpha).layer(layer);
            if (tint != CommandBuffer.NO_TINT)
            {
                commands.tint(DepthCue.multiply(sprite.getTint(), tint));
            }
        }
        return written;
    }

    /**
     * Doubles the capacity.
     */
    private void grow()
    {
        final int capacity = sprites.length * GROWTH;
        sprites = Arrays.copyOf(sprites, capacity);
        xs = Arrays.copyOf(xs, capacity);
        ys = Arrays.copyOf(ys, capacity);
        zs = Arrays.copyOf(zs, capacity);
        scalesX = Arrays.copyOf(scalesX, capacity);
        scalesY = Arrays.copyOf(scalesY, capacity);
        anchorsX = Arrays.copyOf(anchorsX, capacity);
        anchorsY = Arrays.copyOf(anchorsY, capacity);
        tints = Arrays.copyOf(tints, capacity);
        alphas = Arrays.copyOf(alphas, capacity);
        visibles = Arrays.copyOf(visibles, capacity);
        serials = Arrays.copyOf(serials, capacity);
        free = Arrays.copyOf(free, capacity);
        order.grow(capacity);
    }

    /**
     * Checks a handle.
     *
     * @param handle The handle.
     * @throws IllegalArgumentException If the handle is not that of an object of the layer.
     */
    private void check(int handle)
    {
        if (handle < 0 || handle >= next || sprites[handle] == null)
        {
            throw new IllegalArgumentException("Handle not of an object of the layer: " + handle);
        }
    }

    /**
     * Checks a position.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param z The depth.
     * @throws IllegalArgumentException If a coordinate is not finite.
     */
    private static void checkPosition(double x, double y, double z)
    {
        if (!(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)))
        {
            throw new IllegalArgumentException("Position not finite: " + x + SEPARATOR + y + SEPARATOR + z);
        }
    }

    /**
     * Checks that two values are finite.
     *
     * @param name The name of the values, for the error.
     * @param x The first value.
     * @param y The second value.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkFinite(String name, double x, double y)
    {
        if (!(Double.isFinite(x) && Double.isFinite(y)))
        {
            throw new IllegalArgumentException(name + " not finite: " + x + SEPARATOR + y);
        }
    }

    /**
     * Checks that a value is finite and not negative.
     *
     * @param name The name of the value, for the error.
     * @param value The value.
     * @throws IllegalArgumentException If the value is negative or not finite.
     */
    private static void checkNotNegative(String name, double value)
    {
        if (!(value >= 0.0 && Double.isFinite(value)))
        {
            throw new IllegalArgumentException(name + " negative or not finite: " + value);
        }
    }

    /**
     * Checks an alpha.
     *
     * @param alpha The alpha.
     * @throws IllegalArgumentException If the alpha is outside [0, 1] or not a number.
     */
    private static void checkAlpha(double alpha)
    {
        if (!(alpha >= 0.0 && alpha <= 1.0))
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
    }
}
