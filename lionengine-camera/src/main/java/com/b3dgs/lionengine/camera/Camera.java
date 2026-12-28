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
 * A headless camera: the visible area of the world, its position, its zoom and the conversion between meters and
 * pixels of the logical frame, the follow of an object with its smoothing, dead zone and offset, the framing of several
 * points, the animated zoom, the rotation, the bounds and the shake (REQ-CAM-001, REQ-CAM-002, REQ-CAM-003,
 * REQ-CAM-004, REQ-CAM-005, REQ-CAM-006, REQ-CAM-007, REQ-CAM-008, REQ-CAM-009, REQ-CAM-010, REQ-CAM-011, REQ-CAM-012,
 * ADR-0010, ADR-0014, ADR-0029, ADR-0034, ADR-0091, ADR-0092, ADR-0093, ADR-0094, ADR-0095, ADR-0484, ADR-0502,
 * ADR-0557).
 *
 * <p>
 * <b>Scale.</b> The camera is created with the size of the logical frame in pixels (ADR-0002) and the width of the
 * view in meters at zoom {@code 1}; its {@linkplain #getPixelsPerMeter() pixels per meter} are
 * {@code frameWidth / viewWidth * zoom} (ADR-0014). For pixel art, 1 tile = 1 m and the pixels per meter equal the tile
 * size: a frame of 320 pixels and a view of 20 m give 16 pixels per meter.
 * </p>
 *
 * <p>
 * <b>Position.</b> The position, in meters, Y up (ADR-0013), is the <em>center</em> of the view, also the pivot of the
 * zoom. It starts at {@code (0, 0)} and changes by {@linkplain #setPosition(double, double) absolute} or
 * {@linkplain #translate(double, double) relative} translation (REQ-CAM-003).
 * </p>
 *
 * <p>
 * <b>Interpolation.</b> The camera keeps the position and the zoom of the step start: the game calls {@link #capture()}
 * at the start of each update step, before it moves the camera, and each frame reads the view with the {@code alpha} of
 * the loop (ADR-0017): the zoom shown is {@code previous + (current - previous) * alpha}, so an animated zoom is smooth
 * at any frame rate, and so is the center while the zoom is constant; while the zoom changes, the center shown is
 * weighted by the zoom so that every world point moves in a straight line on the screen between two steps, and a zoom
 * anchor keeps its pixel in every frame (ADR-0093). A teleport that must not sweep calls {@link #capture()} again after
 * the move. An immediate zoom ({@link CameraZoom#set(double)}, a zoom request of duration {@code 0}, a new zoom
 * range), the frame size and the view width are not interpolated: a change shows whole from the next frame (ADR-0034).
 * </p>
 *
 * <p>
 * <b>Output.</b> Code that draws or picks reads the camera through a {@link CameraView} of its own, sampled once per
 * frame ({@link CameraView#sample(Camera, double)}): the scale, the offsets, the area shown in meters, the whole-pixel
 * rectangle of a tile map and the conversions between the world and the screen, shake included, with the conversions of
 * picking, shake ignored (REQ-CAM-007, REQ-CAM-009, ADR-0484).
 * </p>
 *
 * <p>
 * <b>Zoom.</b> The zoom, its range and its animation live in the {@link CameraZoom} of the camera ({@link #getZoom()}).
 * It multiplies the scale, changes at once or is animated by {@link #update(double)}, and pivots on the center of the
 * view or on a world anchor.
 * </p>
 *
 * <p>
 * <b>Rotation.</b> The angle of the camera and its animation live in the {@link CameraRotation} of the camera
 * ({@link #getRotation()}). It turns the view about its center: the position, the zoom and the pixels per meter are
 * those of a camera that is not turned, the frames show it through a viewport given the angle, and the dead zone, the
 * framing and the bounds take it into account.
 * </p>
 *
 * <p>
 * <b>Follow.</b> The follow of an object lives in the {@link CameraFollow} of the camera ({@link #getFollow()}): the
 * game sets a {@link FollowLookup} once, follows an object by its key, the ECS object ID, and calls
 * {@link #update(double)} at the end of each update step, after the world's systems and flush: the camera samples the
 * target there and moves its center towards the target plus the follow offset, smoothed, kept still while that point
 * stays in the dead zone (REQ-CAM-004, REQ-CAM-005, REQ-CAM-010). {@link #snap()} jumps onto that point without sweep.
 * A target the lookup reports absent, for example a removed object, stops the follow and the camera keeps its last
 * position, never an exception.
 * </p>
 *
 * <p>
 * <b>Framing.</b> The {@link CameraFraming} of the camera ({@link #getFraming()}) keeps several points in view: it
 * centers the view on their box and zooms out when they go apart, back in when they come close, smoothed by
 * {@link #update(double)}. The follow and the framing never run together: the last one started stops the other
 * (REQ-CAM-011).
 * </p>
 *
 * <p>
 * <b>Bounds.</b> Optional bounds in meters, in the {@link CameraBounds} of the camera ({@link #getBounds()}), none by
 * default, keep the view inside them: {@link #update(double)} clamps the center after the follow or the framing, their
 * smoothing and the zoom, before the shake, so a shake may show a little outside the bounds. The clamp applies at each
 * update, following or not, and in {@link #snap()}; {@link #setPosition(double, double)} and
 * {@link #translate(double, double)} are exact until the next update clamps them.
 * </p>
 *
 * <p>
 * <b>Shake.</b> The {@link CameraShake} of the camera ({@link #getShake()}) shakes what the frames show, advanced by
 * {@link #update(double)} after the follow and the zoom. Its offset is render-side only, outside the bounds clamp: the
 * {@linkplain #getX() position} never changes.
 * </p>
 *
 * <p>
 * <b>Lifecycle.</b> The state changes in the update phase only; rendering only reads it (REQ-CAM-008, REQ-LOOP-003,
 * REQ-LOOP-006). Several cameras may coexist; none is a singleton. Not thread-safe: runtime thread only. Every setter
 * checks its arguments and leaves the camera unchanged on a refusal; no method allocates except the message of a
 * refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class Camera
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Name of the argument in the message of a check. */
    private static final String FRAME_SIZE_NAME = "Frame size";
    /** Name of the argument in the message of a check. */
    private static final String VIEW_WIDTH_NAME = "View width";
    /** Name of the argument in the message of a check. */
    private static final String CAMERA_POSITION_NAME = "Camera position";

    /** Width of the logical frame, in pixels. */
    private int frameWidth;
    /** Height of the logical frame, in pixels. */
    private int frameHeight;
    /** Width of the view at zoom {@code 1}, in meters. */
    private double viewWidth;
    /** Horizontal coordinate of the center, in meters. */
    private double x;
    /** Vertical coordinate of the center, in meters, Y up. */
    private double y;
    /** Horizontal coordinate of the center at the step start, in meters. */
    private double previousX;
    /** Vertical coordinate of the center at the step start, in meters, Y up. */
    private double previousY;
    /** The zoom. */
    private final CameraZoom zoom = new CameraZoom(this);
    /** The rotation. */
    private final CameraRotation rotation = new CameraRotation();
    /** The shake. */
    private final CameraShake shake = new CameraShake();
    /** The follow. */
    private final CameraFollow follow = new CameraFollow(this);
    /** The framing. */
    private final CameraFraming framing = new CameraFraming(this);
    /** The bounds. */
    private final CameraBounds bounds = new CameraBounds();

    /**
     * Creates a camera centered on {@code (0, 0)}, at zoom {@link CameraZoom#DEFAULT_VALUE} in the default range.
     *
     * @param frameWidth The width of the logical frame, in pixels, at least {@code 1}.
     * @param frameHeight The height of the logical frame, in pixels, at least {@code 1}.
     * @param viewWidth The width of the view at zoom {@code 1}, in meters, positive and finite.
     * @throws IllegalArgumentException If a frame size is below {@code 1} or the view width is not positive and finite.
     */
    public Camera(int frameWidth, int frameHeight, double viewWidth)
    {
        super();
        Checks.positive(frameWidth, frameHeight, FRAME_SIZE_NAME);
        Checks.positive(viewWidth, VIEW_WIDTH_NAME);
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.viewWidth = viewWidth;
    }

    /**
     * Returns the scale of a frame, from the zoom interpolated with {@code alpha}.
     *
     * @param alpha The presentation factor, in [0, 1].
     * @return The pixels of the logical frame per meter.
     */
    double getFrameScale(double alpha)
    {
        return frameWidth / viewWidth * CameraMath.interpolate(zoom.getPrevious(), zoom.getValue(), alpha);
    }

    /**
     * Returns the horizontal coordinate of the center of a frame without the shake, weighted by the zoom while it
     * changes (ADR-0093).
     *
     * @param alpha The presentation factor, in [0, 1].
     * @return The horizontal coordinate of the frame center, in meters.
     */
    double getFrameCenterX(double alpha)
    {
        return CameraMath.frameCenter(previousX, x, zoom.getPrevious(), zoom.getValue(), alpha);
    }

    /**
     * Returns the vertical coordinate of the center of a frame without the shake, weighted by the zoom while it changes
     * (ADR-0093).
     *
     * @param alpha The presentation factor, in [0, 1].
     * @return The vertical coordinate of the frame center, in meters, Y up.
     */
    double getFrameCenterY(double alpha)
    {
        return CameraMath.frameCenter(previousY, y, zoom.getPrevious(), zoom.getValue(), alpha);
    }

    /**
     * Moves the center for a zoom that pivots on an anchor, so that the anchor keeps its place on the screen:
     * {@code center = anchor + (center - anchor) * ratio}.
     *
     * @param pivotX The horizontal coordinate of the anchor, in meters.
     * @param pivotY The vertical coordinate of the anchor, in meters, Y up.
     * @param ratio The current zoom divided by the new one.
     * @param movePrevious {@code true} to move the center of the step start too, for a zoom shown whole at once.
     * @throws IllegalArgumentException If a new center is not finite; the camera is left unchanged.
     */
    void pivot(double pivotX, double pivotY, double ratio, boolean movePrevious)
    {
        final double newPreviousX = movePrevious ? pivotX + (previousX - pivotX) * ratio : previousX;
        final double newPreviousY = movePrevious ? pivotY + (previousY - pivotY) * ratio : previousY;
        Checks.finite(newPreviousX, newPreviousY, CAMERA_POSITION_NAME);
        setPosition(pivotX + (x - pivotX) * ratio, pivotY + (y - pivotY) * ratio);
        previousX = newPreviousX;
        previousY = newPreviousY;
    }

    /**
     * Clamps the center to the bounds, with the view size at the current zoom and angle. Does nothing without bounds.
     */
    private void clampToBounds()
    {
        if (bounds.isSet())
        {
            final double halfWidth = viewWidth / zoom.getValue() * HALF;
            final double halfHeight = halfWidth * frameHeight / frameWidth;
            x = bounds.clampX(x, rotation.getBoxWidth(halfWidth, halfHeight));
            y = bounds.clampY(y, rotation.getBoxHeight(halfWidth, halfHeight));
        }
    }

    /**
     * Moves the center and the zoom by one step towards those the framing desires; the zoom stays to a running
     * animation.
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @throws IllegalArgumentException If the resulting position is not finite; the camera is left unchanged.
     */
    private void frame(double stepSeconds)
    {
        final double constant = framing.getCenterTimeConstant();
        setPosition(CameraMath.approach(x, framing.getDesiredX(), constant, stepSeconds),
                    CameraMath.approach(y, framing.getDesiredY(), constant, stepSeconds));
        if (!zoom.isRunning())
        {
            zoom.drive(CameraMath.approach(zoom.getValue(),
                                           framing.getDesiredZoom(),
                                           framing.getZoomTimeConstant(),
                                           stepSeconds));
        }
    }

    /**
     * Makes the center the one of the step start too: a cut without sweep.
     */
    private void cut()
    {
        previousX = x;
        previousY = y;
    }

    /**
     * Sets the size of the logical frame, for a resize of the logical resolution. Shown from the next frame, not
     * interpolated.
     *
     * @param width The width of the logical frame, in pixels, at least {@code 1}.
     * @param height The height of the logical frame, in pixels, at least {@code 1}.
     * @throws IllegalArgumentException If a value is below {@code 1}; the camera is left unchanged.
     */
    public void setFrameSize(int width, int height)
    {
        Checks.positive(width, height, FRAME_SIZE_NAME);
        frameWidth = width;
        frameHeight = height;
    }

    /**
     * Returns the width of the logical frame, also the width of the pixel rectangle.
     *
     * @return The width, in pixels.
     */
    public int getFrameWidth()
    {
        return frameWidth;
    }

    /**
     * Returns the height of the logical frame, also the height of the pixel rectangle.
     *
     * @return The height, in pixels.
     */
    public int getFrameHeight()
    {
        return frameHeight;
    }

    /**
     * Sets the width of the view at zoom {@code 1}. Shown from the next frame, not interpolated.
     *
     * @param width The width, in meters, positive and finite.
     * @throws IllegalArgumentException If the width is not positive and finite; the camera is left unchanged.
     */
    public void setViewWidth(double width)
    {
        Checks.positive(width, VIEW_WIDTH_NAME);
        viewWidth = width;
    }

    /**
     * Returns the width of the view at zoom {@code 1}.
     *
     * @return The width, in meters.
     */
    public double getViewWidth()
    {
        return viewWidth;
    }

    /**
     * Moves the center of the view to a position: the absolute translation. The frames show it from the step start
     * position, unless {@link #capture()} follows.
     *
     * @param x The horizontal coordinate of the center, in meters, finite.
     * @param y The vertical coordinate of the center, in meters, Y up, finite.
     * @throws IllegalArgumentException If a coordinate is not finite; the camera is left unchanged.
     */
    public void setPosition(double x, double y)
    {
        Checks.finite(x, y, CAMERA_POSITION_NAME);
        this.x = x;
        this.y = y;
    }

    /**
     * Moves the center of the view by a distance: the relative translation.
     *
     * @param dx The horizontal distance, in meters.
     * @param dy The vertical distance, in meters, Y up.
     * @throws IllegalArgumentException If the resulting position is not finite (a distance not finite, or an overflow);
     *             the camera is left unchanged.
     */
    public void translate(double dx, double dy)
    {
        setPosition(x + dx, y + dy);
    }

    /**
     * Returns the horizontal coordinate of the center.
     *
     * @return The coordinate, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical coordinate of the center.
     *
     * @return The coordinate, in meters, Y up.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Captures the current position, zoom, rotation and shake offset as the ones of the step start, from which the
     * frames interpolate. Called at the start of each update step, before the camera moves; called after a move, it
     * makes the move a cut without sweep (a teleport).
     */
    public void capture()
    {
        previousX = x;
        previousY = y;
        zoom.capture();
        rotation.capture();
        shake.capture();
    }

    /**
     * Returns the follow of the camera: the followed object, the smoothing, the snap distance, the dead zone and the
     * follow offset. The same instance for the life of the camera.
     *
     * @return The follow.
     */
    public CameraFollow getFollow()
    {
        return follow;
    }

    /**
     * Returns the framing of the camera: the points it keeps in view, their margin, the zoom range, the offset and the
     * smoothing. The same instance for the life of the camera, stopped and without point at first.
     *
     * @return The framing.
     */
    public CameraFraming getFraming()
    {
        return framing;
    }

    /**
     * Returns the zoom of the camera: its value, its range and its animation. The same instance for the life of the
     * camera.
     *
     * @return The zoom.
     */
    public CameraZoom getZoom()
    {
        return zoom;
    }

    /**
     * Returns the rotation of the camera: its angle and its animation. The same instance for the life of the camera,
     * not turned at first.
     *
     * @return The rotation.
     */
    public CameraRotation getRotation()
    {
        return rotation;
    }

    /**
     * Returns the bounds of the camera, which its view stays inside. The same instance for the life of the camera, no
     * edge set at first.
     *
     * @return The bounds.
     */
    public CameraBounds getBounds()
    {
        return bounds;
    }

    /**
     * Returns the shake of the camera. The same instance for the life of the camera, at rest at first.
     *
     * @return The shake.
     */
    public CameraShake getShake()
    {
        return shake;
    }

    /**
     * Advances the rotation animation, then the follow or the framing, then the zoom animation, then the bounds clamp,
     * then the shake, by one update step: called by the game at the end of each step, after the world's systems and
     * flush, so that the target is sampled where the step left it. Without rotation or zoom animation, follow, framing,
     * bounds and shake, it does nothing.
     *
     * <p>
     * The {@linkplain #getFollow() follow} samples the target; if the lookup reports it absent, the follow stops and
     * the camera keeps its position. The followed point is the target plus the follow offset. A point farther than the
     * snap distance is snapped to, without sweep (the position of the step start becomes the point, clamped to the
     * bounds); otherwise the desired center is the center, or the center moved just enough to bring the point back to
     * the edge of the dead zone (the point itself without dead zone), sized on the view of the step start; the center
     * becomes the desired center when the time constant is {@code 0}, or moves by {@code (desired - center) * (1 -
     * exp(-stepSeconds / timeConstant))}, so the same still target is reached at the same times whatever the number of
     * steps per second.
     * </p>
     *
     * <p>
     * A running {@linkplain #getFraming() framing} that has points moves the center and the zoom towards those that
     * show them, each with its time constant; it leaves the zoom to a running animation.
     * </p>
     *
     * <p>
     * A running zoom animation then adds the step to its elapsed time: the zoom becomes
     * {@code start + (target - start) * curve(elapsed / duration)}, and the target exactly on the step where the
     * elapsed time reaches the duration (within one nanosecond), which ends the animation. With an anchor and no
     * follow nor framing, the center moves so that the anchor keeps its place on the screen at each step.
     * </p>
     *
     * <p>
     * With bounds, the center is then clamped so that the view, at the zoom the step reached, stays inside them, or
     * centered on an axis where the view is at least as large as them (ADR-0034, ADR-0095).
     * </p>
     *
     * <p>
     * A running shake last counts the step and computes its offset from the steps elapsed since it started,
     * {@code steps * stepSeconds}, at a constant step (ADR-0017); it ends, with an offset of {@code 0}, on the step
     * where that time reaches its duration (within one nanosecond). Allocates nothing.
     * </p>
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @throws IllegalArgumentException If the step is not positive and finite, or the resulting position is not
     *             finite; the camera is left unchanged by the failing part.
     * @throws IllegalStateException If the lookup writes a position that is not finite; the camera is left unchanged.
     */
    public void update(double stepSeconds)
    {
        Checks.positive(stepSeconds, "Step");
        rotation.update(stepSeconds);
        final double viewMetersWidth = viewWidth / zoom.getValue();
        if (follow.step(x, y, viewMetersWidth, viewMetersWidth * frameHeight / frameWidth, stepSeconds))
        {
            setPosition(follow.getNextX(), follow.getNextY());
        }
        else if (framing.aim())
        {
            frame(stepSeconds);
        }
        zoom.update(stepSeconds);
        clampToBounds();
        if (follow.isCut())
        {
            cut();
        }
        shake.update(stepSeconds);
    }

    /**
     * Jumps to the followed point (the target plus the follow offset) now, without sweep, ignoring the dead zone: the
     * center becomes that point, clamped to the bounds, also the position of the step start, for a teleport of the
     * target; the zoom is not captured, so an animated zoom stays smooth. Samples the target at the call, so it is
     * called once the target is in place, after the world's flush. Stops the follow if the lookup reports the target
     * absent.
     *
     * <p>
     * While the framing runs and has points, the center and the zoom become those it desires, both without sweep; a
     * running zoom animation keeps the zoom. Does nothing if the camera neither follows nor frames. Allocates nothing.
     * </p>
     *
     * @throws IllegalArgumentException If the point is not finite (an offset overflowing); the camera is left
     *             unchanged.
     * @throws IllegalStateException If the lookup writes a position that is not finite; the camera is left unchanged.
     */
    public void snap()
    {
        if (follow.locate())
        {
            setPosition(follow.getPointX(), follow.getPointY());
            clampToBounds();
            cut();
        }
        else if (framing.aim())
        {
            setPosition(framing.getDesiredX(), framing.getDesiredY());
            if (!zoom.isRunning())
            {
                zoom.set(framing.getDesiredZoom());
            }
            clampToBounds();
            cut();
        }
    }

    /**
     * Returns the scale of the current step: the frame width divided by the view width, multiplied by the zoom
     * (ADR-0014). The frames use the zoom interpolated with {@code alpha} ({@link CameraView#getScale()}).
     *
     * @return The pixels of the logical frame per meter, zoom included.
     */
    public double getPixelsPerMeter()
    {
        return frameWidth / viewWidth * zoom.getValue();
    }
}
