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
package com.b3dgs.lionengine.editor.view;

import java.io.ByteArrayInputStream;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.live.ParticleReloader;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The scene of the preview of a particle file ({@value ParticleLoader#FORMAT}) in the desktop editor, headless
 * (desktop-editor.md "The particle editor", decisions 14 and 17, ADR-0366): one {@link ParticleEmitter} built from the
 * document as a game builds it, emitting at the center of the logical frame, and kept in step with the document by the
 * {@link ParticleReloader} of {@code edit-live}.
 *
 * <p>
 * The emitter reads the definition of the document with {@link ParticleLoader}, holds {@value #CAPACITY} particles,
 * draws from a {@link RandomSource} of seed {@value #SEED} and draws its particles with the texture of one white pixel
 * of the {@link TextureStore} of the render backend (the particle format names no image). It starts emitting at the
 * position {@code (0, 0)}, drawn at the center of the logical frame, {@value #PIXELS_PER_METER} pixels per meter times
 * the zoom, Y up. A step updates the emitter by the seconds of the step; a frame adds the commands of its particles,
 * after the background when one is chosen. The same file, position and steps give the commands a game gives with
 * {@code ParticleLoader} and {@code ParticleEmitter} (REQ-EDIT-006): the background, the zoom and the position are the
 * editor's own state, never written in the file.
 * </p>
 *
 * <p>
 * After each group, undo or redo applied to the document, {@link #reload(EditDocument)} gives the emitter the new
 * definition through the reloader, so that the next step emits with it and the living particles keep their state
 * (ADR-0349 decision 8); a definition the reloader refuses (another first or last frame, a file the reader refuses)
 * leaves the emitter as it was and is kept as the refusal ({@link #getRefusal()}) until a reload is accepted; the
 * document keeps the change (ADR-0349 decision 7).
 * </p>
 *
 * <p>
 * Thread: the runtime thread of its view, the Swing event thread in the desktop editor. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticlePreview implements ViewScene
{
    /** Pixels of the logical frame per meter at the zoom {@value #MIN_ZOOM}. */
    public static final double PIXELS_PER_METER = 16.0;
    /** Most particles alive at once in the emitter of the preview. */
    public static final int CAPACITY = 1024;
    /** Seed of the random source of the emitter. */
    public static final long SEED = 1L;
    /** Number of particles of a burst. */
    public static final int BURST_PARTICLES = 32;
    /** Smallest zoom, the initial one. */
    public static final int MIN_ZOOM = 1;
    /** Largest zoom. */
    public static final int MAX_ZOOM = 8;
    /** Background of a preview without background: the frame is cleared by the backend. */
    public static final int NO_BACKGROUND = -1;
    /** Largest color of a background, {@code 0xRRGGBB}. */
    private static final int MAX_COLOR = 0xFFFFFF;
    /** Opaque bits of a tint. */
    private static final int OPAQUE = 0xFF000000;
    /** Opaque white pixel of the background texture. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Half, of a frame. */
    private static final double HALF = 0.5;
    /** Error of a use after the close. */
    private static final String ERROR_CLOSED = "Preview closed";

    /** Key of the particle file. */
    private final ResourceKey key;
    /** Textures of the render backend. */
    private final TextureStore textures;
    /** Emitter of the preview. */
    private final ParticleEmitter emitter;
    /** Reloader that knows the emitter. */
    private final ParticleReloader reloader;
    /** Texture of the background, one white pixel. */
    private final int pixel;
    /** Logical frame width in pixels. */
    private final int logicalWidth;
    /** Logical frame height in pixels. */
    private final int logicalHeight;
    /** Zoom, whole. */
    private int zoom = MIN_ZOOM;
    /** Background, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND}. */
    private int background = NO_BACKGROUND;
    /** Refusal of the last reload, {@code null} if accepted. */
    private RuntimeException refusal;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the preview of a particle document, its emitter emitting at the center of the frame.
     *
     * @param document The document of the particle file (never {@code null}), at its current revision.
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, the document is not of
     *             the particle format, or its definition asks for a frame beyond the first (the white pixel has one).
     * @throws DefinitionException If the particle reader refuses the document.
     */
    public ParticlePreview(EditDocument document, TextureStore textures, int logicalWidth, int logicalHeight)
    {
        if (document == null || textures == null)
        {
            throw new IllegalArgumentException("Document and textures must not be null");
        }
        if (logicalWidth < 1 || logicalHeight < 1)
        {
            throw new IllegalArgumentException("Logical frame not positive: " + logicalWidth + 'x' + logicalHeight);
        }
        if (!ParticleLoader.FORMAT.equals(document.getFormat()))
        {
            throw new IllegalArgumentException("Not a particle file: " + document.getFormat());
        }
        key = document.getKey();
        this.textures = textures;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        final StreamProvider provider = new StreamProvider();
        final byte[] bytes = document.toBytes();
        provider.register(key, () -> new ByteArrayInputStream(bytes));
        final Resources resources = new Resources(provider);
        final ParticleDefinition definition = new ParticleLoader(resources).load(key);
        emitter = new ParticleEmitter(definition, CAPACITY, new RandomSource(SEED), textures);
        reloader = new ParticleReloader(resources);
        reloader.add(key, emitter);
        emitter.start();
        pixel = textures.create(1, 1, new int[]
        {
            WHITE
        });
    }

    /**
     * Gives the emitter the definition of the document as it is now, through the {@link ParticleReloader}.
     *
     * @param document The document of the particle file, just changed, undone, redone or opened again (never
     *            {@code null}).
     * @return {@code true} if the emitter took the definition, {@code false} if it was refused: the emitter unchanged,
     *         the refusal kept.
     * @throws IllegalArgumentException If the document is {@code null} or of another file.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean reload(EditDocument document)
    {
        checkOpen();
        if (document == null || !key.equals(document.getKey()))
        {
            throw new IllegalArgumentException("Not the document of " + key);
        }
        try
        {
            reloader.reload(document);
            refusal = null;
        }
        catch (final IllegalArgumentException | DefinitionException | ResourceException exception)
        {
            refusal = exception;
        }
        return refusal == null;
    }

    /**
     * Returns the refusal of the last reload.
     *
     * @return Its message, {@code null} if the last reload was accepted or none was asked.
     */
    public String getRefusal()
    {
        return refusal == null ? null : refusal.getMessage();
    }

    /**
     * Returns the emitter of the preview.
     *
     * @return The emitter, closed with the preview.
     */
    public ParticleEmitter getEmitter()
    {
        return emitter;
    }

    /**
     * Clears the particles alive and starts the emitter again.
     *
     * @throws IllegalStateException If the preview is closed.
     */
    public void restart()
    {
        checkOpen();
        emitter.clear();
        emitter.start();
    }

    /**
     * Adds {@value #BURST_PARTICLES} particles at once at the position of the emitter.
     *
     * @throws IllegalStateException If the preview is closed.
     */
    public void burst()
    {
        checkOpen();
        emitter.burst(BURST_PARTICLES);
    }

    /**
     * Moves the emitter: the next particles appear there.
     *
     * @param metersX The horizontal position, in meters from the center of the frame.
     * @param metersY The vertical position, in meters from the center of the frame, Y up.
     * @throws IllegalArgumentException If a position is not finite.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setPosition(double metersX, double metersY)
    {
        checkOpen();
        emitter.setPosition(metersX, metersY);
    }

    /**
     * Returns the horizontal position in meters of a point of the logical frame, at the current zoom.
     *
     * @param frameX The horizontal position in pixels of the logical frame, from its left.
     * @return The position in meters from the center of the frame.
     */
    public double toMetersX(double frameX)
    {
        return (frameX - logicalWidth * HALF) / getScale();
    }

    /**
     * Returns the vertical position in meters of a point of the logical frame, at the current zoom.
     *
     * @param frameY The vertical position in pixels of the logical frame, from its top.
     * @return The position in meters from the center of the frame, Y up.
     */
    public double toMetersY(double frameY)
    {
        return (logicalHeight * HALF - frameY) / getScale();
    }

    /**
     * Sets the zoom of the preview.
     *
     * @param value The zoom, a whole factor in {@code [}{@value #MIN_ZOOM}{@code , }{@value #MAX_ZOOM}{@code ]}.
     * @throws IllegalArgumentException If the zoom is out of its range.
     */
    public void setZoom(int value)
    {
        if (value < MIN_ZOOM || value > MAX_ZOOM)
        {
            throw new IllegalArgumentException("Zoom out of [1, " + MAX_ZOOM + "]: " + value);
        }
        zoom = value;
    }

    /**
     * Returns the zoom of the preview.
     *
     * @return The whole zoom, {@value #MIN_ZOOM} at the creation.
     */
    public int getZoom()
    {
        return zoom;
    }

    /**
     * Returns the pixels of the logical frame per meter.
     *
     * @return {@value #PIXELS_PER_METER} times the zoom.
     */
    public double getScale()
    {
        return PIXELS_PER_METER * zoom;
    }

    /**
     * Sets the background drawn under the particles.
     *
     * @param rgb The color, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND} for none.
     * @throws IllegalArgumentException If the color is out of {@code [0, 0xFFFFFF]} and not {@link #NO_BACKGROUND}.
     */
    public void setBackground(int rgb)
    {
        if (rgb != NO_BACKGROUND && (rgb < 0 || rgb > MAX_COLOR))
        {
            throw new IllegalArgumentException("Background not a color 0xRRGGBB: " + rgb);
        }
        background = rgb;
    }

    /**
     * Returns the background drawn under the particles.
     *
     * @return The color, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND} (the initial value).
     */
    public int getBackground()
    {
        return background;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void update(double stepSeconds)
    {
        checkOpen();
        emitter.update(stepSeconds);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        checkOpen();
        if (background != NO_BACKGROUND)
        {
            buffer.add(pixel, 0, 0, 1, 1).scale((float) logicalWidth, (float) logicalHeight).tint(OPAQUE | background);
        }
        emitter.render(buffer, getScale(), logicalWidth * HALF, logicalHeight * HALF, alpha);
    }

    /**
     * Closes the preview: the emitter forgotten by the reloader and closed, the texture of the background released.
     * Nothing if already closed.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            reloader.remove(key, emitter);
            emitter.close();
            textures.release(pixel);
        }
    }

    /**
     * Checks that the preview is open.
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
}
