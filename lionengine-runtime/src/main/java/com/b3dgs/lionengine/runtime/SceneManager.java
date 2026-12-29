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
package com.b3dgs.lionengine.runtime;

import com.b3dgs.lionengine.Checks;

/**
 * Keeps the stack of scenes: a base scene and the overlays pushed above it, changed at a frame boundary (ADR-0021,
 * ADR-0031, ADR-0059, REQ-SCENE-001, REQ-SCENE-002, REQ-SCENE-003).
 *
 * <p>
 * The game creates the scene instances and requests changes, or lets a {@link SceneFlow} request them by named
 * triggers; there is no registry and no lookup by id:
 * </p>
 *
 * <ul>
 * <li>{@link #switchTo(Scene)} replaces the whole stack: every scene is left from the top to the bottom, then the new
 * scene is entered alone;</li>
 * <li>{@link #push(Scene)} enters a scene on top, such as a pause menu; the covered scenes keep their state;</li>
 * <li>{@link #pop()} exits the top scene; the scene below becomes the top again without any call. A pop
 * needs at least two scenes in the stack.</li>
 * </ul>
 *
 * <p>
 * Only the top scene ({@link #getActive()}) is updated; every scene of the stack is rendered, from the bottom to the
 * top. The manager receives the loop's calls: give it to the {@link GameLoop} as both callbacks, or call
 * {@link #update(double)} and {@link #render(double, double)} from the game's own callbacks, after advancing the input
 * states. {@link #render(double, double)} must be called once per frame, even when the game draws nothing, because the
 * frame ends there.
 * </p>
 *
 * <p>
 * A requested change applies at the next frame boundary: after the render of the frame in which it was requested,
 * before the first update or render of the next frame. Never inside a step, so the steps that follow the request in the
 * same frame still update the current top scene. A scene entered at the boundary is updated and rendered in that same
 * frame. One change can be pending, whatever its kind: the first request of a frame wins and later ones return
 * {@code false}, so a request repeated at every step, or in every step of a catch-up frame, gives the same result.
 * </p>
 *
 * <p>
 * An exception thrown by a scene propagates unchanged, so the game loop fails (ADR-0017). {@link Scene#exit()} is
 * called exactly once for each call of {@link Scene#enter()} (ADR-0458): a scene whose {@link Scene#enter()} threw is
 * exited at once, to release what it acquired, and is not added to the stack; an exception thrown by that exit is added
 * to the first one as a suppressed exception. A scene that left the stack may be given to the manager again. When
 * several scenes leave together, by a switch or {@link #clear()}, every one is left even if one fails: the first
 * exception propagates once all are left, with the later ones suppressed, and a switch then enters no scene. At the end
 * of the game, once the loop has stopped or failed, {@link #clear()} leaves every scene.
 * </p>
 *
 * <p>
 * Thread: runtime thread only; not thread-safe. Allocates nothing in steady state (ADR-0019): the stack grows only
 * when it is deeper than ever before.
 * </p>
 *
 * @since 11.0.0
 */
public final class SceneManager implements UpdateCallback, RenderCallback
{
    /** Initial capacity of the stack. */
    private static final int CAPACITY = 4;
    /** Error message of a scene already in the stack. */
    private static final String ERROR_IN_STACK = "Scene already in the stack: ";

    /** Scenes of the stack, from the bottom; {@code null} above {@link #size}. */
    private Scene[] stack = new Scene[CAPACITY];
    /** Ids of the scenes a {@link SceneFlow} entered, at the index of their scene; {@code null} for the others. */
    private String[] ids = new String[CAPACITY];
    /** Number of scenes in the stack. */
    private int size;
    /** Kind of the change applied at the next frame boundary, {@code null} if none. */
    private TransitionKind change;
    /** Scene of the pending switch or push of the game, {@code null} otherwise. */
    private Scene pending;
    /** Request of the pending change of a flow, {@code null} for a change of the game. */
    private SceneRequest flowRequest;
    /** {@code true} between the first call of a frame and its render: the boundary of the frame is passed. */
    private boolean frameStarted;
    /** {@code true} while a scene method called by this manager runs. */
    private boolean calling;

    /**
     * Creates a manager without scene: until the first switch or push applies, updates and renders do nothing.
     */
    public SceneManager()
    {
        super();
    }

    /**
     * Requests the replacement of the whole stack by a scene at the next frame boundary: every scene is left, from the
     * top to the bottom, then the new scene is entered alone.
     *
     * <p>
     * May be called at any time on the runtime thread: from a scene method (the usual case), from a callback, or
     * before the loop starts to set the first scene. A scene method called while a change applies, such as
     * {@link Scene#enter()}, may request the next change, which then applies at the following frame boundary.
     * </p>
     *
     * @param next The scene to enter, not in the stack; it may have left it before.
     * @return {@code true} if the switch is accepted, {@code false} if a change is already pending: {@code next} is
     *         then ignored and receives no call.
     * @throws IllegalArgumentException If {@code next} is {@code null} or is in the stack.
     */
    public boolean switchTo(Scene next)
    {
        checkNew(next);
        return request(TransitionKind.SWITCH, next);
    }

    /**
     * Requests a scene on top of the stack at the next frame boundary, such as a pause menu: it is entered, then
     * updated and rendered last; the covered scenes are no longer updated, keep their state and are still rendered.
     * On an empty stack, the scene is entered as the only one.
     *
     * @param overlay The scene to enter, not in the stack; it may have left it before.
     * @return {@code true} if the push is accepted, {@code false} if a change is already pending: {@code overlay} is
     *         then ignored and receives no call.
     * @throws IllegalArgumentException If {@code overlay} is {@code null} or is in the stack.
     */
    public boolean push(Scene overlay)
    {
        checkNew(overlay);
        return request(TransitionKind.PUSH, overlay);
    }

    /**
     * Requests the removal of the top scene at the next frame boundary: it is exited, and the scene below becomes the
     * top again, without any call.
     *
     * @return {@code true} if the pop is accepted, {@code false} if a change is already pending.
     * @throws IllegalStateException If no change is pending and the stack holds fewer than two scenes: the base scene
     *             is replaced by {@link #switchTo(Scene)}, and every scene leaves with {@link #clear()}.
     */
    public boolean pop()
    {
        if (change == null)
        {
            checkOverlay();
        }
        return request(TransitionKind.POP, (Scene) null);
    }

    /**
     * Checks if a change waits for the next frame boundary.
     *
     * @return {@code true} if a switch, a push or a pop is pending.
     */
    public boolean isChangePending()
    {
        return change != null;
    }

    /**
     * Returns the active scene: the top of the stack.
     *
     * @return The scene updated, {@code null} if the stack is empty.
     */
    public Scene getActive()
    {
        final Scene top;
        if (size > 0)
        {
            top = stack[size - 1];
        }
        else
        {
            top = null;
        }
        return top;
    }

    /**
     * Returns the number of scenes in the stack.
     *
     * @return The number of scenes, {@code 0} if none.
     */
    public int getSceneCount()
    {
        return size;
    }

    /**
     * Returns a scene of the stack.
     *
     * @param index The index from the bottom of the stack, {@code 0} for the base scene.
     * @return The scene.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getSceneCount())}.
     */
    public Scene getScene(int index)
    {
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException("Scene index: " + index + " of " + size);
        }
        return stack[index];
    }

    /**
     * Leaves every scene of the stack now, from the top to the bottom, and cancels a pending change; the pending
     * scene, never entered, receives no call. Meant for the end of the game, once the loop has stopped or failed,
     * outside any update and render. Idempotent; the manager stays usable.
     *
     * @throws IllegalStateException If called from a scene method called by this manager.
     */
    public void clear()
    {
        checkNotCalling();
        change = null;
        pending = null;
        flowRequest = null;
        calling = true;
        try
        {
            leaveAll();
        }
        finally
        {
            calling = false;
        }
    }

    /**
     * Checks a scene given to a switch or a push.
     *
     * @param scene The scene.
     * @throws IllegalArgumentException If the scene is {@code null} or is in the stack.
     */
    private void checkNew(Scene scene)
    {
        Checks.notNull(scene, "Scene");
        for (int i = 0; i < size; i++)
        {
            if (stack[i] == scene)
            {
                throw new IllegalArgumentException(ERROR_IN_STACK + scene);
            }
        }
    }

    /**
     * Records a change if none is pending.
     *
     * @param kind The kind of change.
     * @param scene The scene of a switch or a push, {@code null} for a pop.
     * @return {@code true} if the change is accepted.
     */
    private boolean request(TransitionKind kind, Scene scene)
    {
        final boolean accepted = change == null;
        if (accepted)
        {
            change = kind;
            pending = scene;
        }
        return accepted;
    }

    /**
     * Records a change of a flow if none is pending; its scene is created when it applies.
     *
     * @param kind The kind of change.
     * @param request The request of the flow.
     * @return {@code true} if the change is accepted.
     */
    boolean request(TransitionKind kind, SceneRequest request)
    {
        final boolean accepted = change == null;
        if (accepted)
        {
            change = kind;
            flowRequest = request;
        }
        return accepted;
    }

    /**
     * Returns the id of a scene of the stack.
     *
     * @param index The index from the bottom of the stack, in {@code [0, getSceneCount())}.
     * @return The id, {@code null} for a scene no flow entered.
     */
    String getSceneId(int index)
    {
        return ids[index];
    }

    /**
     * Leaves every scene of the stack, from the top to the bottom, even if one fails; the stack is then empty.
     *
     * @throws RuntimeException The first exception of a scene, the later ones suppressed in it.
     */
    private void leaveAll()
    {
        RuntimeException failure = null;
        while (size > 0)
        {
            final Scene scene = removeTop();
            try
            {
                scene.exit();
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                if (failure == null)
                {
                    failure = exception;
                }
                else
                {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null)
        {
            throw failure;
        }
    }

    /**
     * Enters a scene and puts it on top of the stack. If its enter throws, it is exited and not added before the
     * exception propagates.
     *
     * @param scene The scene to enter.
     * @param id The id of the scene, {@code null} for a scene no flow entered.
     */
    // An error too must exit the scene and go on unchanged: catching the exceptions only would leak it (S1181)
    @SuppressWarnings("java:S1181")
    private void enter(Scene scene, String id)
    {
        try
        {
            scene.enter();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException | Error failure)
        {
            exitFailed(scene, failure);
            throw failure;
        }
        if (size == stack.length)
        {
            final Scene[] grown = new Scene[size * 2];
            System.arraycopy(stack, 0, grown, 0, size);
            stack = grown;
            final String[] grownIds = new String[size * 2];
            System.arraycopy(ids, 0, grownIds, 0, size);
            ids = grownIds;
        }
        stack[size] = scene;
        ids[size] = id;
        size++;
    }

    /**
     * Exits a scene whose enter threw, so that it releases what it acquired.
     *
     * @param scene The scene.
     * @param failure The failure of its enter, which receives the one of its exit as suppressed.
     */
    // An error of the exit must not hide the one of the enter: it is added to it (S1181)
    @SuppressWarnings("java:S1181")
    private static void exitFailed(Scene scene, Throwable failure)
    {
        try
        {
            scene.exit();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException | Error exitFailure)
        {
            if (exitFailure != failure)
            {
                failure.addSuppressed(exitFailure);
            }
        }
    }

    /**
     * Applies a pending change at the first call of a frame.
     */
    private void startFrame()
    {
        if (!frameStarted)
        {
            frameStarted = true;
            if (change != null)
            {
                applyChange();
            }
        }
    }

    /**
     * Applies the pending change, then tells the flow that requested it, if any.
     */
    private void applyChange()
    {
        final TransitionKind kind = change;
        final Scene next = pending;
        final SceneRequest request = flowRequest;
        change = null;
        pending = null;
        flowRequest = null;
        calling = true;
        try
        {
            if (request == null)
            {
                apply(kind, next, null);
            }
            else
            {
                final Scene created = request.create();
                if (created != null)
                {
                    checkNew(created);
                }
                apply(kind, created, request.getSceneId());
            }
        }
        finally
        {
            calling = false;
        }
        if (request != null)
        {
            request.onApplied();
        }
    }

    /**
     * Changes the stack.
     *
     * @param kind The kind of change.
     * @param next The scene of a switch or a push, {@code null} otherwise.
     * @param id The id of that scene, {@code null} if it has none.
     * @throws IllegalStateException If the change is a pop of a flow and the stack holds fewer than two scenes.
     */
    private void apply(TransitionKind kind, Scene next, String id)
    {
        switch (kind)
        {
            case SWITCH ->
            {
                leaveAll();
                enter(next, id);
            }
            case PUSH -> enter(next, id);
            case POP ->
            {
                checkOverlay();
                removeTop().exit();
            }
            default -> leaveAll();
        }
    }

    /**
     * Checks that the stack holds an overlay.
     *
     * @throws IllegalStateException If the stack holds fewer than two scenes.
     */
    private void checkOverlay()
    {
        if (size < 2)
        {
            throw new IllegalStateException("No overlay to pop, scenes in the stack: " + size);
        }
    }

    /**
     * Removes the top scene of the stack, without any call to it.
     *
     * @return The scene.
     */
    private Scene removeTop()
    {
        size--;
        final Scene top = stack[size];
        stack[size] = null;
        ids[size] = null;
        return top;
    }

    /**
     * Checks that no scene method called by this manager is running.
     *
     * @throws IllegalStateException If a scene method called by this manager is running.
     */
    private void checkNotCalling()
    {
        if (calling)
        {
            throw new IllegalStateException("Nested call from a scene of this manager");
        }
    }

    /**
     * Updates the top scene, after applying a pending change if this call starts a frame.
     *
     * @param stepSeconds The constant step duration in seconds.
     * @throws IllegalStateException If called from a scene method called by this manager.
     */
    @Override
    public void update(double stepSeconds)
    {
        checkNotCalling();
        startFrame();
        if (size > 0)
        {
            calling = true;
            try
            {
                stack[size - 1].update(stepSeconds);
            }
            finally
            {
                calling = false;
            }
        }
    }

    /**
     * Renders every scene of the stack from the bottom to the top and ends the frame, after applying a pending change
     * if this call starts the frame.
     *
     * @param alpha The presentation factor in {@code [0, 1)}.
     * @param unscaledDeltaSeconds The real time elapsed since the previous render, in seconds.
     * @throws IllegalStateException If called from a scene method called by this manager.
     */
    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        checkNotCalling();
        startFrame();
        frameStarted = false;
        calling = true;
        try
        {
            for (int i = 0; i < size; i++)
            {
                stack[i].render(alpha, unscaledDeltaSeconds);
            }
        }
        finally
        {
            calling = false;
        }
    }
}
