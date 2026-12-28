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
package com.b3dgs.lionengine.camera;

import com.b3dgs.lionengine.Checks;

/**
 * The reader of a {@link Camera} for one frame: it samples the camera once, at the {@code alpha} of the frame, then
 * gives the scale, the offsets, the area shown and the conversions between meters and pixels of the logical frame
 * (REQ-CAM-001, REQ-CAM-007, REQ-CAM-009, REQ-CAM-012, ADR-0029, ADR-0156, ADR-0484, ADR-0557).
 *
 * <p>
 * <b>Use.</b> The code that draws creates one and keeps it; {@link #sample(Camera, double)}, called once at the start
 * of each frame, replaces its values with those of the camera interpolated with {@code alpha} (ADR-0017). Every read
 * that follows is then of the same instant, whatever happens to the camera, until the next sample. Code that receives
 * one reads it during the call and does not keep it, since its values change. A read before the first sample is refused
 * with an {@link IllegalStateException}. Code that picks in the update phase samples a reader of its own, with
 * {@code alpha} {@code 1} for the current state of the camera.
 * </p>
 *
 * <pre>
 * private final CameraView view = new CameraView();
 *
 * void render(CommandBuffer commands, double alpha)
 * {
 *     view.sample(camera, alpha);
 *     map.render(commands, view.getPixelX(), view.getPixelY(), camera.getFrameWidth(), camera.getFrameHeight());
 *     sprite.render(commands, view.toScreenX(x), view.toScreenY(y));
 * }
 * </pre>
 *
 * <p>
 * <b>World and screen.</b> World to screen is {@code screenX = worldX * scale + offsetX} and {@code screenY = offsetY -
 * worldY * scale}: the minus sign is the Y flip between the world, Y up (ADR-0013), and the screen, origin at the top
 * left of the logical frame and Y down (ADR-0014). Screen to world is the inverse, exact up to the rounding of
 * {@code double} arithmetic. Values are converted to {@code float} only when written into render commands (ADR-0014).
 * </p>
 *
 * <p>
 * <b>Shake and picking.</b> What a frame shows includes the shake: the offsets, the area, the pixel rectangle,
 * {@link #toScreenX(double)}, {@link #toScreenY(double)}, {@link #toWorldX(double)} and {@link #toWorldY(double)}. A
 * pointer aims with {@link #toPickingX(double, double)} and {@link #toPickingY(double, double)}, which ignore the shake
 * so that the aim does not jitter with it (REQ-CAM-007, ADR-0029).
 * </p>
 *
 * <p>
 * <b>Rotation.</b> A camera that is turned ({@link CameraRotation}) shows the same places turned about the center of
 * the frame. What is drawn keeps the positions of a camera that is not turned, those of the conversions of one
 * coordinate, {@link #toScreenX(double)} and {@link #toScreenY(double)}, the offsets and the pixel rectangle, and the
 * viewport it is drawn in is given the angle: {@code commands.setViewport(viewport, view.getRotation())}. The
 * conversions that take both coordinates include the rotation: {@link #toWorldX(double, double)} and
 * {@link #toPickingX(double, double)} give the point under a pixel of the frame, {@link #toScreenX(double, double)} the
 * pixel a point is seen at. The corners of a turned frame show places outside the frame that is not turned:
 * {@link #getMarginX()} and {@link #getMarginY()} give how far, for a tile map and a background, and the area shown is
 * the upright box that holds the turned frame. When the camera is not turned, both kinds of conversions are the same
 * and the margins are {@code 0}.
 * </p>
 *
 * <p>
 * Nothing allocates except the message of a refusal. Not thread-safe: runtime thread only, as its camera.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraView
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Name of the argument in the message of a check. */
    private static final String VIEW_SIZE_NAME = "View size";
    /** Name of the argument in the message of a check. */
    private static final String VIEW_OFFSET_NAME = "View offset";

    /** {@code true} once a camera is sampled. */
    private boolean sampled;
    /** Pixels of the logical frame per meter, positive and finite once sampled. */
    private double scale;
    /** Horizontal coordinate of the center shown, shake included, in meters. */
    private double centerX;
    /** Vertical coordinate of the center shown, shake included, in meters, Y up. */
    private double centerY;
    /** Horizontal screen position of the world origin, shake included, in pixels. */
    private double offsetX;
    /** Vertical screen position of the world origin, shake included, in pixels, Y down. */
    private double offsetY;
    /** Horizontal screen position of the world origin, shake ignored, in pixels. */
    private double pickingOffsetX;
    /** Vertical screen position of the world origin, shake ignored, in pixels, Y down. */
    private double pickingOffsetY;
    /** Left edge of the area shown, in meters. */
    private double left;
    /** Bottom edge of the area shown, in meters, Y up. */
    private double bottom;
    /** Width of the area shown, in meters. */
    private double width;
    /** Height of the area shown, in meters. */
    private double height;
    /** Turn of the frame, for the rotation of the camera. */
    private final ViewTurn turn = new ViewTurn();
    /** Left edge of the pixel rectangle, in whole pixels. */
    private int pixelX;
    /** Bottom edge of the pixel rectangle, in whole pixels, Y up. */
    private int pixelY;

    /**
     * Creates a reader without values: {@link #sample(Camera, double)} gives them.
     */
    public CameraView()
    {
        super();
    }

    /**
     * Takes the values of a frame from a camera: its position, its zoom, its rotation and its shake offset
     * interpolated with {@code alpha}. Replaces the values of the previous sample; the camera is read during the call,
     * neither changed nor kept.
     *
     * @param camera The camera, not {@code null}.
     * @param alpha The presentation factor of the loop, in [0, 1]: {@code 0} the step start, {@code 1} the current
     *            state.
     * @throws IllegalArgumentException If the camera is {@code null}, {@code alpha} is outside [0, 1], or the view
     *             overflows {@code double}; the values of the previous sample are kept.
     */
    public void sample(Camera camera, double alpha)
    {
        Checks.notNull(camera, "Camera");
        Checks.unit(alpha, "Alpha");

        final int frameWidth = camera.getFrameWidth();
        final int frameHeight = camera.getFrameHeight();
        final double rotation = camera.getRotation().getFrame(alpha);
        final double boxWidth = ViewTurn.getBoxSide(frameWidth, frameHeight, rotation);
        final double boxHeight = ViewTurn.getBoxSide(frameHeight, frameWidth, rotation);
        final double newScale = Checks.positive(camera.getFrameScale(alpha), "View scale");
        final double newWidth = Checks.positive(boxWidth / newScale, VIEW_SIZE_NAME);
        final double newHeight = Checks.positive(boxHeight / newScale, VIEW_SIZE_NAME);
        final double stillX = camera.getFrameCenterX(alpha);
        final double stillY = camera.getFrameCenterY(alpha);
        final double shownX = stillX + camera.getShake().getOffsetX(alpha);
        final double shownY = stillY + camera.getShake().getOffsetY(alpha);
        Checks.finite(shownX * newScale, shownY * newScale, VIEW_OFFSET_NAME);
        Checks.finite(stillX * newScale, stillY * newScale, VIEW_OFFSET_NAME);
        Checks.finite(shownX - newWidth * HALF, shownY - newHeight * HALF, "View edge");

        turn.set(rotation, frameWidth, frameHeight);
        scale = newScale;
        width = newWidth;
        height = newHeight;
        centerX = shownX;
        centerY = shownY;
        left = shownX - newWidth * HALF;
        bottom = shownY - newHeight * HALF;
        place(frameWidth, frameHeight, stillX, stillY);
        sampled = true;
    }

    /**
     * Computes the offsets and the pixel rectangle from the scale and the center shown.
     *
     * @param frameWidth The width of the frame, in pixels.
     * @param frameHeight The height of the frame, in pixels.
     * @param stillX The horizontal coordinate of the center, shake ignored, in meters.
     * @param stillY The vertical coordinate of the center, shake ignored, in meters.
     */
    private void place(int frameWidth, int frameHeight, double stillX, double stillY)
    {
        final double middleX = frameWidth * HALF;
        final double middleY = frameHeight * HALF;
        offsetX = middleX - centerX * scale;
        offsetY = middleY + centerY * scale;
        pickingOffsetX = middleX - stillX * scale;
        pickingOffsetY = middleY + stillY * scale;
        pixelX = (int) Math.floor(centerX * scale - middleX);
        pixelY = (int) Math.floor(centerY * scale - middleY);
    }

    /**
     * Checks that a camera was sampled.
     *
     * @throws IllegalStateException If no camera was sampled yet.
     */
    private void checkSampled()
    {
        if (!sampled)
        {
            throw new IllegalStateException("Camera view not sampled");
        }
    }

    /**
     * Returns the horizontal coordinate of the center of the frame, shake included.
     *
     * @return The coordinate, in meters, finite.
     */
    double getCenterX()
    {
        return centerX;
    }

    /**
     * Returns the vertical coordinate of the center of the frame, shake included.
     *
     * @return The coordinate, in meters, Y up, finite.
     */
    double getCenterY()
    {
        return centerY;
    }

    /**
     * Returns the scale of the frame: the frame width divided by the view width, multiplied by the zoom interpolated
     * with {@code alpha} (ADR-0014).
     *
     * @return The pixels of the logical frame per meter, zoom included, positive and finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getScale()
    {
        checkSampled();
        return scale;
    }

    /**
     * Returns the rotation of the frame, interpolated with {@code alpha}: the angle given to the viewport the world is
     * drawn in, {@code commands.setViewport(viewport, view.getRotation())} (REQ-CAM-012, ADR-0557).
     *
     * @return The rotation of the camera, in degrees, counter-clockwise, in [0, 360), {@code 0} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getRotation()
    {
        checkSampled();
        return turn.getRotation();
    }

    /**
     * Returns how far a turned frame shows beyond the left and the right edge of the frame that is not turned: the
     * horizontal margin of the tile maps and of the backgrounds, whose rendering takes one.
     *
     * @return The margin, in whole pixels rounded up, zero or positive, {@code 0} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public int getMarginX()
    {
        checkSampled();
        return turn.getMarginX();
    }

    /**
     * Returns how far a turned frame shows beyond the top and the bottom edge of the frame that is not turned: the
     * vertical margin of the tile maps and of the backgrounds, whose rendering takes one.
     *
     * @return The margin, in whole pixels rounded up, zero or positive, {@code 0} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public int getMarginY()
    {
        checkSampled();
        return turn.getMarginY();
    }

    /**
     * Returns the horizontal offset of the frame, shake included: the horizontal screen position of the world origin,
     * {@code frameWidth / 2 - centerX * scale}.
     *
     * @return The horizontal offset, in pixels of the logical frame, finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getOffsetX()
    {
        checkSampled();
        return offsetX;
    }

    /**
     * Returns the vertical offset of the frame, shake included: the vertical screen position of the world origin from
     * the top, {@code frameHeight / 2 + centerY * scale}.
     *
     * @return The vertical offset, in pixels of the logical frame, Y down, finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getOffsetY()
    {
        checkSampled();
        return offsetY;
    }

    /**
     * Returns the horizontal offset of the frame for picking, shake ignored: a screen position converted with it does
     * not jitter while the camera shakes. Without a shake, the same as {@link #getOffsetX()}.
     *
     * @return The horizontal offset, in pixels of the logical frame, finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getPickingOffsetX()
    {
        checkSampled();
        return pickingOffsetX;
    }

    /**
     * Returns the vertical offset of the frame for picking, shake ignored. Without a shake, the same as
     * {@link #getOffsetY()}.
     *
     * @return The vertical offset, in pixels of the logical frame, Y down, finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getPickingOffsetY()
    {
        checkSampled();
        return pickingOffsetY;
    }

    /**
     * Returns the left edge of the area the frame shows, shake included; for a turned camera, the upright box that
     * holds what it shows.
     *
     * @return The left edge, in meters, finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getLeft()
    {
        checkSampled();
        return left;
    }

    /**
     * Returns the bottom edge of the area the frame shows, shake included; for a turned camera, the upright box that
     * holds what it shows.
     *
     * @return The bottom edge, in meters, Y up, finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getBottom()
    {
        checkSampled();
        return bottom;
    }

    /**
     * Returns the width of the area the frame shows: the frame width divided by the scale of the frame, or, for a
     * turned camera, the width of the upright box that holds what it shows. It differs from
     * {@link Camera#getViewWidth()}, the width shown at zoom 1.
     *
     * @return The width, in meters, positive and finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getWidth()
    {
        checkSampled();
        return width;
    }

    /**
     * Returns the height of the area the frame shows: the frame height divided by the scale of the frame, or, for a
     * turned camera, the height of the upright box that holds what it shows.
     *
     * @return The height, in meters, positive and finite.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double getHeight()
    {
        checkSampled();
        return height;
    }

    /**
     * Returns the left edge of the pixel rectangle of the frame: the left edge of the view in pixels at the scale of
     * the frame from the world origin, shake included, rounded down, {@code floor(centerX * scale - frameWidth / 2)},
     * saturated to the {@code int} range. With the bottom edge {@link #getPixelY()} and the frame size of the camera,
     * it is the whole-pixel rectangle that {@code TileMap.render} takes in map pixels (ADR-0087) when the map is at the
     * world origin and its tiles are drawn at the scale of the camera; a scene subtracts the origin of a map placed
     * elsewhere. It is the one of the frame that is not turned; a turned camera adds {@link #getMarginX()} and
     * {@link #getMarginY()} around it.
     *
     * @return The left edge, in whole pixels.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public int getPixelX()
    {
        checkSampled();
        return pixelX;
    }

    /**
     * Returns the bottom edge of the pixel rectangle of the frame: the bottom edge of the view in pixels at the scale
     * of the frame from the world origin, Y up, shake included, rounded down, {@code floor(centerY * scale -
     * frameHeight / 2)}, saturated to the {@code int} range. See {@link #getPixelX()}.
     *
     * @return The bottom edge, in whole pixels, Y up.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public int getPixelY()
    {
        checkSampled();
        return pixelY;
    }

    /**
     * Converts a horizontal world coordinate to the screen, shake included: where it is drawn, before the rotation
     * of a turned camera.
     *
     * @param worldX The horizontal world coordinate, in meters.
     * @return The horizontal screen coordinate, in pixels of the logical frame: {@code worldX * scale + offsetX}.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toScreenX(double worldX)
    {
        checkSampled();
        return worldX * scale + offsetX;
    }

    /**
     * Converts a vertical world coordinate, Y up, to the screen, Y down, shake included: where it is drawn, before the
     * rotation of a turned camera.
     *
     * @param worldY The vertical world coordinate, in meters, Y up.
     * @return The vertical screen coordinate, in pixels of the logical frame from the top, Y down:
     *         {@code offsetY - worldY * scale}.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toScreenY(double worldY)
    {
        checkSampled();
        return offsetY - worldY * scale;
    }

    /**
     * Converts a horizontal screen coordinate to the world, shake included: the point the frame shows there. For a
     * camera that may be turned, {@link #toWorldX(double, double)}.
     *
     * @param screenX The horizontal screen coordinate, in pixels of the logical frame.
     * @return The horizontal world coordinate, in meters: {@code (screenX - offsetX) / scale}.
     * @throws IllegalStateException If no camera was sampled yet.
     * @see #toPickingX(double)
     */
    public double toWorldX(double screenX)
    {
        checkSampled();
        return (screenX - offsetX) / scale;
    }

    /**
     * Converts a vertical screen coordinate, Y down, to the world, Y up, shake included: the point the frame shows
     * there. For a camera that may be turned, {@link #toWorldY(double, double)}.
     *
     * @param screenY The vertical screen coordinate, in pixels of the logical frame from the top, Y down.
     * @return The vertical world coordinate, in meters, Y up: {@code (offsetY - screenY) / scale}.
     * @throws IllegalStateException If no camera was sampled yet.
     * @see #toPickingY(double)
     */
    public double toWorldY(double screenY)
    {
        checkSampled();
        return (offsetY - screenY) / scale;
    }

    /**
     * Converts the horizontal screen coordinate of a pointer to the world, shake ignored, so that the aim does not
     * jitter while the camera shakes. Without a shake, the same as {@link #toWorldX(double)}. For a camera that may be
     * turned, {@link #toPickingX(double, double)}.
     *
     * @param screenX The horizontal screen coordinate, in pixels of the logical frame.
     * @return The horizontal world coordinate, in meters.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toPickingX(double screenX)
    {
        checkSampled();
        return (screenX - pickingOffsetX) / scale;
    }

    /**
     * Converts the vertical screen coordinate of a pointer, Y down, to the world, Y up, shake ignored, so that the aim
     * does not jitter while the camera shakes. Without a shake, the same as {@link #toWorldY(double)}. For a camera
     * that may be turned, {@link #toPickingY(double, double)}.
     *
     * @param screenY The vertical screen coordinate, in pixels of the logical frame from the top, Y down.
     * @return The vertical world coordinate, in meters, Y up.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toPickingY(double screenY)
    {
        checkSampled();
        return (pickingOffsetY - screenY) / scale;
    }

    /**
     * Converts a world point to the horizontal position it is seen at in the frame, shake and rotation included: for a
     * marker drawn over the frame, not in the viewport of a turned view.
     *
     * @param worldX The horizontal world coordinate, in meters.
     * @param worldY The vertical world coordinate, in meters, Y up.
     * @return The horizontal position in the frame, in pixels; {@link #toScreenX(double)} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toScreenX(double worldX, double worldY)
    {
        return turn.turnX(toScreenX(worldX), toScreenY(worldY));
    }

    /**
     * Converts a world point to the vertical position it is seen at in the frame, shake and rotation included: for a
     * marker drawn over the frame, not in the viewport of a turned view.
     *
     * @param worldX The horizontal world coordinate, in meters.
     * @param worldY The vertical world coordinate, in meters, Y up.
     * @return The vertical position in the frame, in pixels, Y down; {@link #toScreenY(double)} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toScreenY(double worldX, double worldY)
    {
        return turn.turnY(toScreenX(worldX), toScreenY(worldY));
    }

    /**
     * Returns the horizontal world coordinate of the point the frame shows at a pixel, shake and rotation included.
     *
     * @param screenX The horizontal position in the frame, in pixels.
     * @param screenY The vertical position in the frame, in pixels from the top, Y down.
     * @return The horizontal world coordinate, in meters; {@link #toWorldX(double)} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toWorldX(double screenX, double screenY)
    {
        checkSampled();
        return toWorldX(turn.unturnX(screenX, screenY));
    }

    /**
     * Returns the vertical world coordinate of the point the frame shows at a pixel, shake and rotation included.
     *
     * @param screenX The horizontal position in the frame, in pixels.
     * @param screenY The vertical position in the frame, in pixels from the top, Y down.
     * @return The vertical world coordinate, in meters, Y up; {@link #toWorldY(double)} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toWorldY(double screenX, double screenY)
    {
        checkSampled();
        return toWorldY(turn.unturnY(screenX, screenY));
    }

    /**
     * Returns the horizontal world coordinate of the point under a pointer, rotation included and shake ignored so that
     * the aim does not jitter while the camera shakes.
     *
     * @param screenX The horizontal position in the frame, in pixels.
     * @param screenY The vertical position in the frame, in pixels from the top, Y down.
     * @return The horizontal world coordinate, in meters; {@link #toPickingX(double)} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toPickingX(double screenX, double screenY)
    {
        checkSampled();
        return toPickingX(turn.unturnX(screenX, screenY));
    }

    /**
     * Returns the vertical world coordinate of the point under a pointer, rotation included and shake ignored so that
     * the aim does not jitter while the camera shakes.
     *
     * @param screenX The horizontal position in the frame, in pixels.
     * @param screenY The vertical position in the frame, in pixels from the top, Y down.
     * @return The vertical world coordinate, in meters, Y up; {@link #toPickingY(double)} when not turned.
     * @throws IllegalStateException If no camera was sampled yet.
     */
    public double toPickingY(double screenX, double screenY)
    {
        checkSampled();
        return toPickingY(turn.unturnY(screenX, screenY));
    }
}
