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

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Allocation measure of {@link AnimationStates}: the updates over an {@link Animator} and an {@link AnimatedSprite},
 * with the plays on entry and the next states requested when an animation finishes, allocate nothing (REQ-ANIM-004,
 * REQ-PERF-001, ADR-0030, ADR-0237).
 */
final class AnimationStatesAllocationTest
{
    /** Measured steps of a round. */
    private static final int STEPS = 10_000;
    /** Steps between two attacks. */
    private static final int ATTACK = 9;
    /** The step, in seconds, exact in binary. */
    private static final double STEP = 0.0625;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Idle: two cells, looping. */
    private static final Animation IDLE_ANIMATION = new Animation(new int[]
    {
        0, 1
    }, STEP, AnimationLoop.LOOP);
    /** Attack: two cells, played once, then back to idle. */
    private static final Animation ATTACK_ANIMATION = new Animation(new int[]
    {
        2, 3
    }, STEP, AnimationLoop.ONCE);
    /** Key of the hero image: 64 by 32 pixels, 8 cells of 16 pixels. */
    private static final ResourceKey HERO = new ResourceKey("sprites/hero.png");
    /** Id of the hero sheet. */
    private static final ResourceKey HERO_SHEET = new ResourceKey("sheets/hero");

    /**
     * Creates the test.
     */
    AnimationStatesAllocationTest()
    {
        super();
    }

    /**
     * Rounds of attacks, back to idle when their animation finishes, over an animator and an animated sprite, allocate
     * nothing in steady state, measured by {@link AllocationMeasure}.
     */
    @Test
    void testUpdateAllocatesNothing()
    {
        final AnimationStatesBuilder<Move> builder = new AnimationStatesBuilder<>(Move.class);
        builder.animation(Move.IDLE, IDLE_ANIMATION).animation(Move.ATTACK, ATTACK_ANIMATION, Move.IDLE);
        final AnimationStates<Move> states = builder.build();
        final StateMachine<Move, Object> machine = new StateMachineBuilder<Move, Object>(Move.class).allowAll()
                                                                                                    .build();
        final Object context = new Object();
        final StateTrack<Move> first = new StateTrack<>();
        final StateTrack<Move> second = new StateTrack<>();
        final Animator animator = new Animator();
        final AnimatedSprite sprite = createSprite();
        final int[] entries = new int[1];

        machine.start(first, context, Move.IDLE);
        machine.start(second, context, Move.IDLE);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                if (i % ATTACK == 0 && first.getState() == Move.IDLE)
                {
                    machine.request(first, Move.ATTACK);
                    machine.request(second, Move.ATTACK);
                }
                machine.update(first, context, STEP);
                machine.update(second, context, STEP);
                if (first.isEntered())
                {
                    entries[0]++;
                }
                states.update(machine, first, animator);
                states.update(machine, second, sprite);
                animator.update(STEP);
                sprite.update(STEP);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(entries[0] > 0);
    }

    /**
     * Creates an animated sprite over the hero sheet.
     *
     * @return The animated sprite.
     */
    private static AnimatedSprite createSprite()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(HERO, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        return new AnimatedSprite(new Sprite(group.add(HERO_SHEET, HERO, new SheetGrid(16, 16))));
    }

    /**
     * States of the test.
     */
    private enum Move
    {
        /** Stands, looping. */
        IDLE,
        /** Attacks once, then back to idle. */
        ATTACK
    }
}
