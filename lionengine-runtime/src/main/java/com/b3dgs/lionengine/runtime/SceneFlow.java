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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.LoopControl;

/**
 * Moves a game from scene to scene by named triggers: a small state machine over scenes, built by a
 * {@link SceneFlowBuilder}, which requests its changes from the {@link SceneManager} of the game (ADR-0036, ADR-0458,
 * REQ-SCENE-004 to REQ-SCENE-008).
 *
 * <p>
 * The game gives its scene manager to the {@link GameLoop} as without a flow, then calls
 * {@link #start(Object, SceneManager, LoopControl)} with its context, that manager and the loop: the start scene is
 * created and entered at the first frame boundary. Code running on the runtime thread, usually a scene's update, calls
 * {@link #trigger(String)}: the transitions of the top scene are tried in declaration order, then those of any scene;
 * the first with that trigger and a true condition is selected. Nothing changes before the next frame boundary, never
 * inside a step; until then other triggers return {@code false}, so the result does not depend on how many steps ran.
 * </p>
 *
 * <p>
 * At the boundary, a switch creates a new instance of the target with its factory, then the scene manager leaves every
 * scene of the stack from the top and enters it; a push creates the target and enters it above the stack, whose covered
 * scenes stop updating and keep rendering; a pop exits the top overlay, and the scene below resumes updating (an
 * {@link IllegalStateException} if there is no overlay); an exit leaves every scene and requests the stop of the loop.
 * The listener is then called, before the first update or render of the frame. Every entry creates a new instance;
 * scenes share data only through the context, which the flow never reads. An exception of a factory, a condition or a
 * scene propagates, so the loop fails (ADR-0017).
 * </p>
 *
 * <p>
 * The scenes stay those of the manager: at the end of the game, once the loop has stopped or failed,
 * {@link SceneManager#clear()} leaves the remaining ones. One flow drives a manager. A scene the game gives to the
 * manager itself, such as an overlay of a tool, has no id: while it is on top, only the transitions of any scene apply.
 * Thread: runtime thread only; not thread-safe. A trigger that selects nothing allocates nothing; a transition
 * allocates its request and the scene its factory creates.
 * </p>
 *
 * @param <C> The type of the game context.
 * @since 11.0.0
 */
public final class SceneFlow<C>
{
    /** The scene factories by id. */
    private final Map<String, SceneFactory<C>> factories;
    /** The start id. */
    private final String start;
    /** The transitions, in declaration order. */
    private final List<FlowTransition<C>> transitions;
    /** The trigger names of the transitions. */
    private final Set<String> triggers = new HashSet<>();
    /** The listener, {@code null} if none. */
    private final TransitionListener listener;
    /** The game context, given at start. */
    private C context;
    /** The scene manager of the game, given at start; {@code null} before. */
    private SceneManager manager;
    /** The loop control, given at start; {@code null} before. */
    private LoopControl loop;

    /**
     * Creates a flow from checked declarations, for {@link SceneFlowBuilder}.
     *
     * @param factories The scene factories by id.
     * @param start The start id, declared.
     * @param transitions The transitions, checked, in declaration order.
     * @param listener The listener, {@code null} if none.
     */
    SceneFlow(Map<String, SceneFactory<C>> factories,
              String start,
              List<FlowTransition<C>> transitions,
              TransitionListener listener)
    {
        super();

        this.factories = Collections.unmodifiableMap(new LinkedHashMap<>(factories));
        this.start = start;
        this.transitions = Collections.unmodifiableList(new ArrayList<>(transitions));
        this.listener = listener;
        for (final FlowTransition<C> transition : transitions)
        {
            triggers.add(transition.trigger());
        }
    }

    /**
     * Starts the flow: the start scene is created and entered at the next frame boundary, in place of the scenes of the
     * manager if any. Called once, usually before the loop runs.
     *
     * @param gameContext The game context, given to the factories and the conditions; may be {@code null} for a game
     *            without shared data.
     * @param scenes The scene manager of the game, given to the loop by the game (never {@code null}).
     * @param loopControl The loop, stopped by an exit transition (never {@code null}).
     * @throws IllegalArgumentException If the manager or the loop is {@code null}.
     * @throws IllegalStateException If the flow is already started, or a change is already pending in the manager; the
     *             flow is then not started.
     */
    public void start(C gameContext, SceneManager scenes, LoopControl loopControl)
    {
        SceneFlowBuilder.checkNotNull(scenes, "Scenes");
        SceneFlowBuilder.checkNotNull(loopControl, "Loop");
        if (manager != null)
        {
            throw new IllegalStateException("Scene flow already started");
        }
        if (!scenes.request(TransitionKind.SWITCH, new StartRequest()))
        {
            throw new IllegalStateException("A change is already pending in the scene manager");
        }
        context = gameContext;
        manager = scenes;
        loop = loopControl;
    }

    /**
     * Fires a trigger: selects the first transition of the top scene, then of any scene, with this trigger and a true
     * condition, applied at the next frame boundary.
     *
     * @param trigger The trigger name, one of the transitions of the flow.
     * @return {@code true} if a transition is selected; {@code false} if none matches the top scene or its condition is
     *         false, if a change is already pending in the scene manager, or if the manager has no scene, as before the
     *         start scene is entered and once the flow has exited.
     * @throws IllegalArgumentException If the trigger is {@code null} or no transition of the flow has this name.
     * @throws IllegalStateException If the flow is not started.
     */
    public boolean trigger(String trigger)
    {
        if (!triggers.contains(trigger))
        {
            throw new IllegalArgumentException("No transition of the flow has the trigger: " + trigger);
        }
        if (manager == null)
        {
            throw new IllegalStateException("Scene flow not started");
        }
        boolean selected = false;
        if (!manager.isChangePending() && manager.getSceneCount() > 0)
        {
            final String from = manager.getSceneId(manager.getSceneCount() - 1);
            FlowTransition<C> found = null;
            if (from != null)
            {
                found = find(from, trigger);
            }
            if (found == null)
            {
                found = find(SceneFlowBuilder.ANY_SCENE, trigger);
            }
            if (found != null)
            {
                selected = manager.request(found.kind(), new TransitionRequest(found, from));
            }
        }
        return selected;
    }

    /**
     * Checks if a change of the scenes, the start of the flow included, waits for the next frame boundary.
     *
     * @return {@code true} if the flow is started and its scene manager has a pending change.
     */
    public boolean isTransitionPending()
    {
        return manager != null && manager.isChangePending();
    }

    /**
     * Returns the ids of the scenes of the stack the flow entered, top first.
     *
     * @return The ids, unmodifiable; empty before the start scene is entered and after an exit.
     */
    public List<String> getSceneIds()
    {
        final List<String> ids = new ArrayList<>();
        if (manager != null)
        {
            for (int i = manager.getSceneCount() - 1; i >= 0; i--)
            {
                final String id = manager.getSceneId(i);
                if (id != null)
                {
                    ids.add(id);
                }
            }
        }
        return Collections.unmodifiableList(ids);
    }

    /**
     * Finds the first transition from a source with a trigger and a true condition.
     *
     * @param from The source id, or {@link SceneFlowBuilder#ANY_SCENE}.
     * @param trigger The trigger name.
     * @return The transition, {@code null} if none.
     */
    private FlowTransition<C> find(String from, String trigger)
    {
        FlowTransition<C> found = null;
        final int count = transitions.size();
        for (int i = 0; found == null && i < count; i++)
        {
            final FlowTransition<C> transition = transitions.get(i);
            if (transition.from().equals(from)
                && transition.trigger().equals(trigger)
                && transition.condition().test(context))
            {
                found = transition;
            }
        }
        return found;
    }

    /**
     * Creates a new scene of an id with its factory.
     *
     * @param id The id of the scene, {@code null} for a transition without target.
     * @return The scene, {@code null} without id.
     * @throws IllegalStateException If the factory returns {@code null}.
     */
    private Scene create(String id)
    {
        Scene scene = null;
        if (id != null)
        {
            scene = factories.get(id).create(context);
            if (scene == null)
            {
                throw new IllegalStateException("Scene factory returned null: " + id);
            }
        }
        return scene;
    }

    /**
     * Stops the loop for an exit, then calls the listener of an applied transition.
     *
     * @param transition The transition.
     * @param from The id of the scene on top when it was selected, {@code null} if it had none.
     */
    private void applied(FlowTransition<C> transition, String from)
    {
        if (transition.kind() == TransitionKind.EXIT)
        {
            loop.stop();
        }
        if (listener != null)
        {
            listener.onTransition(from, transition.trigger(), transition.to());
        }
    }

    /**
     * Request of the start scene.
     */
    private final class StartRequest implements SceneRequest
    {
        /**
         * Creates the request.
         */
        StartRequest()
        {
            super();
        }

        @Override
        public Scene create()
        {
            return SceneFlow.this.create(start);
        }

        @Override
        public String getSceneId()
        {
            return start;
        }

        @Override
        public void onApplied()
        {
            // The start is not a transition: no listener is called.
        }
    }

    /**
     * Request of a selected transition.
     */
    private final class TransitionRequest implements SceneRequest
    {
        /** The transition. */
        private final FlowTransition<C> transition;
        /** The id of the scene on top when it was selected, {@code null} if it had none. */
        private final String from;

        /**
         * Creates the request.
         *
         * @param transition The transition.
         * @param from The id of the scene on top, {@code null} if it has none.
         */
        TransitionRequest(FlowTransition<C> transition, String from)
        {
            super();

            this.transition = transition;
            this.from = from;
        }

        @Override
        public Scene create()
        {
            return SceneFlow.this.create(transition.to());
        }

        @Override
        public String getSceneId()
        {
            return transition.to();
        }

        @Override
        public void onApplied()
        {
            applied(transition, from);
        }
    }
}
