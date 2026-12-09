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
package com.b3dgs.lionengine.examples.floor;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A floor and a ceiling in perspective: each is one image drawn line by line, each row at its own scale and speed,
 * looping forever without a seam or a jump, with the three values that tune the depth of the view changed while the
 * scene runs (REQ-FLOOR-001, REQ-FLOOR-002, REQ-DOC-001, ADR-0256, ADR-0289).
 *
 * <p>
 * The scene is the constructor and two calls per frame. The constructor makes a {@link PerspectiveLayer} over the
 * floor image, another over the image of the clouds with {@link PerspectiveLayer.Orientation#CEILING} and
 * {@link PerspectiveLayer#setDrift(double)}, and a {@link ParallaxLayer} of mountains. A step is
 * {@link #update(InputState, double)}: it moves the scroll, {@link PerspectiveLayer#advance(double)} moves the drift
 * of the clouds, and the keys change the values. A frame is {@link #render(CommandBuffer, double)}: each layer is
 * rendered once, in the order the render layers of the constants give, then the values are drawn.
 * </p>
 *
 * <p>
 * The frame is {@value #WIDTH} by {@value #HEIGHT} pixels, the size of the showcase games. The ceiling takes the rows
 * 0 to 95, the mountains the rows 96 to 263 and the floor the rows 264 to 359; their images are 96, 168 and 96 rows
 * high. The scroll goes to the right at {@link #AUTO_SPEED} pixels per second while neither arrow is held, and at
 * {@link #SCROLL_SPEED} in the direction of the arrow that is. The floor and the ceiling take the same three values
 * ({@link FloorValues}: the scale of the far edge, the scale of the near edge and the speed of the near edge, at
 * {@code 0.5}, {@code 2} and {@code 1} to start; the keys are those of {@link FloorKeys}), so that the planes stay
 * the two sides of one room: the deeper the view, the more the far rows are reduced. The clouds also drift to the
 * right by themselves at {@link #DRIFT} pixels per second at the near edge, and the mountains follow the scroll at
 * {@link #MOUNTAINS_FACTOR} of its distance.
 * </p>
 *
 * <p>
 * The phase of a plane is computed from the absolute scroll at each frame, never accumulated (ADR-0256 decision 16):
 * its near edge has moved by the scroll times the speed of the near edge, counted in images of the width of the
 * image times the near scale. Changing the near scale or that speed at a scroll other than {@code 0} would so move
 * the whole plane at once, the farther the scroll the more. The scene keeps the plane where it is, as a game that
 * tunes a view while it runs does: when one of the two changes, it shifts the scroll it gives the planes by what
 * keeps their phase ({@link #update(InputState, double)}), two lines. The clouds also drift by themselves, from
 * their own absolute time: that part still slides a little when the near scale changes.
 * </p>
 *
 * <p>
 * Nothing is allocated after the creation: the layers write their tables once per frame, the positions are whole
 * pixels, and the text of each value is rewritten only when the value changes. Headless: the caller owns the image
 * cache and the font, and gives the command buffer. The images are loaded at creation and released by
 * {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class PerspectiveFloorExample
{
    /** Width of the logical frame, in pixels: the size of the showcase games. */
    public static final int WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 360;
    /** Top row of the ceiling, in pixels. */
    public static final int CEILING_TOP = 0;
    /** Top row of the mountains, in pixels: under the ceiling. */
    public static final int MOUNTAINS_TOP = 96;
    /** Top row of the floor, in pixels: its far edge, under the mountains. */
    public static final int FLOOR_TOP = 264;
    /** Render layer of the ceiling. */
    public static final int CEILING_LAYER = 0;
    /** Render layer of the mountains. */
    public static final int MOUNTAINS_LAYER = 1;
    /** Render layer of the floor. */
    public static final int FLOOR_LAYER = 2;
    /** Render layer of the text. */
    public static final int TEXT_LAYER = 3;
    /** Speed of the scroll while an arrow is held, in pixels per second. */
    public static final double SCROLL_SPEED = 128.0;
    /** Speed of the scroll to the right while no arrow is held, in pixels per second. */
    public static final double AUTO_SPEED = 64.0;
    /** Speed of the drift of the clouds, in pixels per second at the near edge. */
    public static final double DRIFT = 16.0;
    /** Part of the scroll the mountains follow. */
    public static final double MOUNTAINS_FACTOR = 0.5;
    /** Line of the text of the far scale. */
    public static final int TOP_LINE = 0;
    /** Line of the text of the near scale. */
    public static final int BOTTOM_LINE = 1;
    /** Line of the text of the speed of the near edge. */
    public static final int NEAR_LINE = 2;
    /** Line of the keys. */
    public static final int HELP_LINE = 3;
    /** Left edge and top of the text, in pixels: under the ceiling, over the sky of the mountains. */
    public static final int TEXT_MARGIN = 8;
    /** Scale of the font, a whole factor. */
    public static final int TEXT_SCALE = 2;
    /** Text of the keys. */
    public static final String HELP = "ARROWS SCROLL   Q W TOP   A S BOTTOM   Z X NEAR";

    /** The three values that tune the view. */
    private final FloorValues values = new FloorValues();
    /** The floor image. */
    private final Image floorImage;
    /** The image of the clouds. */
    private final Image cloudsImage;
    /** The image of the mountains. */
    private final Image mountainsImage;
    /** The floor. */
    private final PerspectiveLayer floor;
    /** The ceiling of clouds. */
    private final PerspectiveLayer ceiling;
    /** The mountains between the ceiling and the floor. */
    private final ParallaxLayer mountains;
    /** The font of the values, owned by the caller. */
    private final BitmapFont font;
    /** Height of a line of text, in pixels. */
    private final int lineStep;
    /** Scroll at the end of the last step, in pixels. */
    private double scroll;
    /** Scroll at the start of the last step, in pixels. */
    private double previousScroll;
    /** Shift of the scroll given to the planes, in pixels: what kept their phase when a value changed. */
    private double planeShift;
    /** Number of steps played. */
    private int steps;

    /**
     * Creates the scene.
     *
     * @param cache The image cache of the game, serving the images of {@link FloorArt} (never {@code null}).
     * @param font The font of the values (never {@code null}); its render layer is set to {@link #TEXT_LAYER}.
     */
    public PerspectiveFloorExample(ImageCache cache, BitmapFont font)
    {
        super();

        floorImage = cache.load(FloorArt.FLOOR);
        cloudsImage = cache.load(FloorArt.CLOUDS);
        mountainsImage = cache.load(FloorArt.MOUNTAINS);
        floor = new PerspectiveLayer(floorImage);
        floor.setOffset(0.0, FLOOR_TOP);
        floor.setLayer(FLOOR_LAYER);
        ceiling = new PerspectiveLayer(cloudsImage);
        ceiling.setOrientation(PerspectiveLayer.Orientation.CEILING);
        ceiling.setOffset(0.0, CEILING_TOP);
        ceiling.setDrift(DRIFT);
        ceiling.setLayer(CEILING_LAYER);
        mountains = new ParallaxLayer(mountainsImage);
        mountains.setFactor(MOUNTAINS_FACTOR, 0.0);
        mountains.setOffset(0.0, MOUNTAINS_TOP);
        mountains.setRepeat(true, false);
        mountains.setLayer(MOUNTAINS_LAYER);
        this.font = font;
        font.setLayer(TEXT_LAYER);
        lineStep = font.getLineHeight() * TEXT_SCALE;
        apply();
    }

    /**
     * Gives the layers the three values.
     */
    private void apply()
    {
        floor.setScale(values.getTop(), values.getBottom());
        floor.setFactor(values.getNear(), 0.0);
        ceiling.setScale(values.getTop(), values.getBottom());
        ceiling.setFactor(values.getNear(), 0.0);
    }

    /**
     * Returns the floor.
     *
     * @return The layer, for the values of its rows.
     */
    public PerspectiveLayer getFloor()
    {
        return floor;
    }

    /**
     * Returns the ceiling of clouds.
     *
     * @return The layer, for the values of its rows and its drift.
     */
    public PerspectiveLayer getCeiling()
    {
        return ceiling;
    }

    /**
     * Returns the values that tune the view.
     *
     * @return The values.
     */
    public FloorValues getValues()
    {
        return values;
    }

    /**
     * Returns the scroll at the end of the last step.
     *
     * @return The scroll, in pixels, X to the right.
     */
    public double getScroll()
    {
        return scroll;
    }

    /**
     * Returns the shift of the scroll given to the planes.
     *
     * @return The shift, in pixels: {@code 0} until the near scale or the speed of the near edge changes.
     */
    public double getPlaneShift()
    {
        return planeShift;
    }

    /**
     * Returns the number of steps played.
     *
     * @return The number of steps.
     */
    public int getSteps()
    {
        return steps;
    }

    /**
     * Advances the scene by one step: the scroll, the drift of the clouds and the values.
     *
     * @param input The input state bound by {@link FloorKeys#createBindings()}, advanced by the caller for this step
     *            (never {@code null}).
     * @param stepSeconds The constant step, in seconds (finite and positive).
     * @throws IllegalArgumentException If the step is not finite and positive; nothing is changed then.
     */
    public void update(InputState input, double stepSeconds)
    {
        if (!Double.isFinite(stepSeconds) || stepSeconds <= 0.0)
        {
            throw new IllegalArgumentException("Step not finite and positive: " + stepSeconds);
        }
        previousScroll = scroll;
        final double direction = FloorKeys.axis(input, FloorKeys.LEFT, FloorKeys.RIGHT);
        final double speed = Double.compare(direction, 0.0) == 0 ? AUTO_SPEED : direction * SCROLL_SPEED;
        scroll += speed * stepSeconds;
        ceiling.advance(stepSeconds);
        final double bottom = values.getBottom();
        final double near = values.getNear();
        if (values.update(input, stepSeconds))
        {
            if (Double.compare(bottom, values.getBottom()) != 0 || Double.compare(near, values.getNear()) != 0)
            {
                // The phase is scroll * near / (width * bottom) images: the same phase with the new values.
                planeShift = (scroll + planeShift) * (near * values.getBottom()) / (values.getNear() * bottom) - scroll;
            }
            apply();
        }
        steps++;
    }

    /**
     * Draws a frame: the ceiling, the mountains, the floor, then the values and the keys.
     *
     * @param commands The command buffer of the frame, of the size of the scene (never {@code null}).
     * @param alpha The interpolation factor, from {@code 0} (the start of the last step) to {@code 1} (its end).
     */
    public void render(CommandBuffer commands, double alpha)
    {
        final double position = previousScroll + (scroll - previousScroll) * alpha;
        ceiling.render(commands, position + planeShift, 0.0, WIDTH, HEIGHT);
        mountains.render(commands, position, 0.0, WIDTH, HEIGHT);
        floor.render(commands, position + planeShift, 0.0, WIDTH, HEIGHT);
        write(commands, values.getTopText(), TOP_LINE);
        write(commands, values.getBottomText(), BOTTOM_LINE);
        write(commands, values.getNearText(), NEAR_LINE);
        write(commands, HELP, HELP_LINE);
    }

    /**
     * Draws a line of text.
     *
     * @param commands The command buffer of the frame.
     * @param text The text.
     * @param line The line, from {@code 0} at the top.
     */
    private void write(CommandBuffer commands, CharSequence text, int line)
    {
        final int y = MOUNTAINS_TOP + TEXT_MARGIN + line * lineStep;
        font.draw(commands,
                  text,
                  TEXT_MARGIN,
                  y,
                  TextAlign.LEFT,
                  TEXT_SCALE,
                  CommandBuffer.NO_TINT);
    }

    /**
     * Releases the three images. The font stays the caller's.
     */
    public void close()
    {
        floorImage.release();
        cloudsImage.release();
        mountainsImage.release();
    }
}
