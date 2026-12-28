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
package com.b3dgs.lionengine.scenery;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * A background built from its definition file: the parallax layers and the planes in perspective of a
 * {@link BackgroundDefinition}, with their images, drawn in the order of the file, and given a new definition of the
 * same layers while the game runs, for a background tuned in the in-game editor (REQ-SPRITE-012, REQ-FLOOR-001,
 * REQ-EDIT-002, ADR-0355).
 *
 * <p>
 * The background loads the image of each layer through the image cache of the game (shared with the other users of
 * the same key), builds one {@link ParallaxLayer} per layer of the {@code parallax} list and one
 * {@link PerspectiveLayer} per plane of the {@code perspective} list, gives them the values of the definition with
 * their setters, and owns them and their images. A layer anchored to the horizon is placed from the {@code horizon}
 * of the definition, and a parallax layer aligned to the bottom by the bottom edge of its image. A parallax layer that
 * follows a plane takes as horizontal factor the speed of the far edge of that plane,
 * {@code factor.near * scale.far / scale.near}, computed at each definition. A plane without width takes the width of
 * the frame of each render, and its vanishing point, when the definition gives none, the center of its width: they
 * are given to the layer at each render, so a new definition that leaves them out gives the defaults back.
 * </p>
 *
 * <p>
 * <b>A new definition.</b> {@link #setDefinition(BackgroundDefinition)} takes a definition of the same layers, the
 * same names and images at the same indexes, and applies its values to the living layers: factors, scales, offsets
 * (from the horizon, the anchors and the alignments), the plane each layer follows, drift speeds, repetitions,
 * orientations, vanishing points, widths and render layers. A plane keeps its place: its scales and its factors are
 * set at the horizontal scroll of the last render ({@link PerspectiveLayer#setScale(double, double, double)},
 * {@link PerspectiveLayer#setFactor(double, double, double)}, ADR-0297), {@code 0} before the first one; a parallax
 * layer has no such method and goes at once to the place of its new factor at that scroll. The drift accumulated is
 * kept; a new drift speed applies from the next {@link #update(double)}. Another number of layers, another name or
 * another image is refused and changes nothing: an image is loaded only when the background is built.
 * </p>
 *
 * <p>
 * Lifecycle and threads: built on the thread that owns the image cache, updated, rendered and given a new
 * definition on the runtime thread, never during a render; closed by the code that built it, before the cache, which
 * releases its images. Every method but {@link #close()} and {@link #isClosed()} throws
 * {@link IllegalStateException} once closed. Rendering adds commands only and allocates nothing once the buffer fits
 * the frame; a new definition allocates nothing either.
 * </p>
 *
 * @since 11.0.0
 */
public final class Background implements AutoCloseable
{
    /** Error: a use after the close. */
    private static final String ERROR_CLOSED = "Background is closed";
    /** Separator of the parts of a message. */
    private static final String SEPARATOR = ", ";
    /** Start of the expected values of a message. */
    private static final String EXPECTED = ", expected ";
    /** Separator of the name and the image of a layer in a message. */
    private static final String OF = " of ";
    /** Half of a width. */
    private static final double HALF = 0.5;
    /** Name of a definition, for an error. */
    private static final String NAME_DEFINITION = "Definition";
    /** Name of a margin, for an error. */
    private static final String NAME_MARGIN = "Render margin";

    /** The images: those of the parallax layers, then those of the planes. */
    private final List<Image> images;
    /** The parallax layers, in drawing order. */
    private final List<ParallaxLayer> parallax;
    /** The planes, in drawing order. */
    private final List<PerspectiveLayer> planes;
    /** The definition the layers follow. */
    private BackgroundDefinition definition;
    /** Horizontal scroll of the last render, in pixels, {@code 0} before the first one. */
    private double lastScrollX;
    /** Whether the background is closed. */
    private boolean closed;

    /**
     * Builds a background: loads the image of each layer, creates the layers and gives them the values of the
     * definition. If an image cannot be loaded, the images already loaded are released.
     *
     * @param definition The definition (never {@code null}).
     * @param cache The image cache of the game, on the thread that owns it (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If an image is missing or cannot be read.
     * @throws ImageDecodingException If an image cannot be decoded.
     * @throws IllegalStateException If called on another thread than the owner of the cache, or an image would exceed
     *             the limit of the cache.
     */
    public Background(BackgroundDefinition definition, ImageCache cache)
    {
        Checks.notNull(definition, NAME_DEFINITION);
        Checks.notNull(cache, "Cache");
        final int parallaxCount = definition.getParallaxCount();
        final int planeCount = definition.getPerspectiveCount();
        images = new ArrayList<>(parallaxCount + planeCount);
        parallax = new ArrayList<>(parallaxCount);
        planes = new ArrayList<>(planeCount);
        boolean loaded = false;
        try
        {
            load(definition, cache);
            loaded = true;
        }
        finally
        {
            if (!loaded)
            {
                release();
            }
        }
        this.definition = definition;
        apply(definition);
    }

    /**
     * Advances the drift of every layer.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}: the frame time keeps the clouds
     *            moving during a pause, the step time stops them.
     * @throws IllegalArgumentException If the time is negative or not finite; nothing is advanced.
     * @throws IllegalStateException If the background is closed.
     */
    public void update(double seconds)
    {
        checkOpen();
        Checks.notNegative(seconds, "Elapsed time");
        final int parallaxCount = parallax.size();
        for (int i = 0; i < parallaxCount; i++)
        {
            parallax.get(i).update(seconds);
        }
        final int planeCount = planes.size();
        for (int i = 0; i < planeCount; i++)
        {
            planes.get(i).update(seconds);
        }
    }

    /**
     * Draws the layers, the parallax layers then the planes, each in the order of the file, and remembers the
     * horizontal scroll for the next definition.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels, X to the right, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not
     *             positive; nothing is added.
     * @throws IllegalStateException If the background is closed.
     */
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        render(commands, scrollX, scrollY, width, height, 0, 0);
    }

    /**
     * Draws the layers over the frame and a margin around it, for a view that is turned, as
     * {@link ParallaxLayer#render(CommandBuffer, double, double, int, int, int, int)} (ADR-0557, REQ-CAM-012). The
     * planes, drawn line by line of the frame, are not turned with the view and take no margin.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels, X to the right, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @param marginX The pixels also covered on the left and on the right of the frame, zero or positive.
     * @param marginY The pixels also covered over and under the frame, zero or positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite, a size not positive or
     *             a margin negative; nothing is added.
     * @throws IllegalStateException If the background is closed.
     */
    public void render(CommandBuffer commands,
                       double scrollX,
                       double scrollY,
                       int width,
                       int height,
                       int marginX,
                       int marginY)
    {
        checkOpen();
        Checks.notNull(commands, "Commands");
        Checks.finite(scrollX, scrollY, "Scroll");
        Checks.positive(width, height, "Frame size");
        Checks.notNegative(marginX, NAME_MARGIN);
        Checks.notNegative(marginY, NAME_MARGIN);
        lastScrollX = scrollX;
        final int parallaxCount = parallax.size();
        for (int i = 0; i < parallaxCount; i++)
        {
            parallax.get(i).render(commands, scrollX, scrollY, width, height, marginX, marginY);
        }
        final int planeCount = planes.size();
        for (int i = 0; i < planeCount; i++)
        {
            final BackgroundPlane plane = definition.getPlane(i);
            final PerspectiveLayer layer = planes.get(i);
            final int planeWidth = plane.width > 0 ? plane.width : width;
            layer.setWidth(planeWidth);
            layer.setVanishingX(plane.hasVanishing ? plane.vanishing : planeWidth * HALF);
            layer.render(commands, scrollX, scrollY, width, height);
        }
    }

    /**
     * Checks that a definition may be given to this background, changing nothing: it has the same number of parallax
     * layers and of planes, and at each index the same name and the same image. A caller that gives one definition to
     * several backgrounds checks them all before it changes any.
     *
     * @param next The new definition (never {@code null}).
     * @throws IllegalArgumentException If the definition is {@code null}, or of other layers, names or images.
     * @throws IllegalStateException If the background is closed.
     */
    public void checkDefinition(BackgroundDefinition next)
    {
        checkOpen();
        Checks.notNull(next, NAME_DEFINITION);
        if (next.getParallaxCount() != parallax.size() || next.getPerspectiveCount() != planes.size())
        {
            throw new IllegalArgumentException("Other layers: "
                                               + next.getParallaxCount()
                                               + SEPARATOR
                                               + next.getPerspectiveCount()
                                               + EXPECTED
                                               + parallax.size()
                                               + SEPARATOR
                                               + planes.size());
        }
        for (int i = 0; i < parallax.size(); i++)
        {
            final BackgroundParallax current = definition.getParallax(i);
            final BackgroundParallax other = next.getParallax(i);
            checkSame(current.name, current.image.path(), other.name, other.image.path());
        }
        for (int i = 0; i < planes.size(); i++)
        {
            final BackgroundPlane current = definition.getPlane(i);
            final BackgroundPlane other = next.getPlane(i);
            checkSame(current.name, current.image.path(), other.name, other.image.path());
        }
    }

    /**
     * Gives the layers the values of a new definition of the same layers, checked first as by
     * {@link #checkDefinition(BackgroundDefinition)}: the planes keep their place at the horizontal scroll of the last
     * render, the parallax layers go to the place of their new factors, the drift accumulated is kept.
     *
     * @param next The new definition (never {@code null}).
     * @throws IllegalArgumentException If the definition is {@code null}, or of other layers, names or images; nothing
     *             is changed then.
     * @throws IllegalStateException If the background is closed.
     */
    public void setDefinition(BackgroundDefinition next)
    {
        checkDefinition(next);
        definition = next;
        apply(next);
    }

    /**
     * Returns the definition the layers follow.
     *
     * @return The definition given at the creation or by the last {@link #setDefinition(BackgroundDefinition)}.
     * @throws IllegalStateException If the background is closed.
     */
    public BackgroundDefinition getDefinition()
    {
        checkOpen();
        return definition;
    }

    /**
     * Returns a parallax layer by its name, for the game and its tests. The layer stays owned by the background:
     * a value of the definition set on it directly is replaced by the next definition. Its tint and its raster are not
     * values of the definition: the game sets them ({@link ParallaxLayer#setTint(int)},
     * {@link ParallaxLayer#setRaster(com.b3dgs.lionengine.graphics.IndexMap,
     * com.b3dgs.lionengine.graphics.LinePalette)}) and the next definition keeps them.
     *
     * @param name The name of the layer in the file.
     * @return The layer.
     * @throws IllegalArgumentException If no parallax layer has the name.
     * @throws IllegalStateException If the background is closed.
     */
    public ParallaxLayer getParallax(String name)
    {
        checkOpen();
        final int index = definition.indexOfParallax(name);
        if (index < 0)
        {
            throw new IllegalArgumentException("No parallax layer named " + name);
        }
        return parallax.get(index);
    }

    /**
     * Returns a perspective layer by its name, for the game and its tests, such as the values of its rows at the last
     * render. The layer stays owned by the background: a value of the definition set on it directly is replaced by the
     * next definition, and its width and vanishing point at the next render.
     *
     * @param name The name of the layer in the file.
     * @return The layer.
     * @throws IllegalArgumentException If no perspective layer has the name.
     * @throws IllegalStateException If the background is closed.
     */
    public PerspectiveLayer getPerspective(String name)
    {
        checkOpen();
        final int index = definition.indexOfPlane(name);
        if (index < 0)
        {
            throw new IllegalArgumentException("No perspective layer named " + name);
        }
        return planes.get(index);
    }

    /**
     * Sets the opacity of the commands of every layer, for the fade of a theme (ADR-0439).
     *
     * @param alpha The opacity, in {@code [0, 1]}.
     */
    void setAlpha(float alpha)
    {
        final int parallaxCount = parallax.size();
        for (int i = 0; i < parallaxCount; i++)
        {
            parallax.get(i).setAlpha(alpha);
        }
        final int planeCount = planes.size();
        for (int i = 0; i < planeCount; i++)
        {
            planes.get(i).setAlpha(alpha);
        }
    }

    /**
     * Tells whether the background is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Releases the images the background loaded. Idempotent: a second call has no effect. The layers are no longer
     * drawn.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            release();
        }
    }

    /**
     * Loads the images and creates the layers.
     *
     * @param source The definition.
     * @param cache The image cache.
     */
    private void load(BackgroundDefinition source, ImageCache cache)
    {
        final int parallaxCount = source.getParallaxCount();
        for (int i = 0; i < parallaxCount; i++)
        {
            final Image image = cache.load(source.getParallax(i).image);
            images.add(image);
            parallax.add(new ParallaxLayer(image));
        }
        final int planeCount = source.getPerspectiveCount();
        for (int i = 0; i < planeCount; i++)
        {
            final Image image = cache.load(source.getPlane(i).image);
            images.add(image);
            planes.add(new PerspectiveLayer(image));
        }
    }

    /**
     * Gives the layers the values of a definition, at the horizontal scroll of the last render.
     *
     * @param source The definition, of the layers of this background.
     */
    private void apply(BackgroundDefinition source)
    {
        final int horizon = source.getHorizon();
        final int parallaxCount = parallax.size();
        for (int i = 0; i < parallaxCount; i++)
        {
            final BackgroundParallax entry = source.getParallax(i);
            final ParallaxLayer layer = parallax.get(i);
            final double factorX;
            if (entry.follow == null)
            {
                factorX = entry.factorX;
            }
            else
            {
                factorX = source.getPlane(source.indexOfPlane(entry.follow)).getFarFactor();
            }
            layer.setFactor(factorX, entry.factorY);
            layer.setOffset(entry.x, entry.getTop(horizon, images.get(i).getHeight()));
            layer.setDrift(entry.driftX, entry.driftY);
            layer.setRepeat(entry.repeatX, entry.repeatY);
            layer.setLayer(entry.layer);
            layer.setBands(entry.bandLines, entry.bandFactors);
        }
        final int planeCount = planes.size();
        for (int i = 0; i < planeCount; i++)
        {
            final BackgroundPlane entry = source.getPlane(i);
            final PerspectiveLayer layer = planes.get(i);
            layer.setOrientation(entry.orientation);
            layer.setScale(entry.scaleFar, entry.scaleNear, lastScrollX);
            layer.setFactor(entry.factorNear, entry.factorY, lastScrollX);
            layer.setOffset(entry.x, entry.getTop(horizon));
            layer.setDrift(entry.drift);
            layer.setLayer(entry.layer);
        }
    }

    /**
     * Releases the images loaded.
     */
    private void release()
    {
        final int count = images.size();
        for (int i = 0; i < count; i++)
        {
            images.get(i).release();
        }
    }

    /**
     * Checks that the background is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }

    /**
     * Checks that a layer of a new definition has the name and the image of the layer at its index.
     *
     * @param name The name of the layer.
     * @param image The path of the image of the layer.
     * @param otherName The name of the layer of the new definition.
     * @param otherImage The path of the image of the layer of the new definition.
     * @throws IllegalArgumentException If the name or the image differs.
     */
    private static void checkSame(String name, String image, String otherName, String otherImage)
    {
        if (!name.equals(otherName) || !image.equals(otherImage))
        {
            throw new IllegalArgumentException("Other layer: "
                                               + otherName
                                               + OF
                                               + otherImage
                                               + EXPECTED
                                               + name
                                               + OF
                                               + image);
        }
    }
}
