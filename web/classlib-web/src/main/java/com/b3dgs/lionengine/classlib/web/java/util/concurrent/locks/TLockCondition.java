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
package com.b3dgs.lionengine.classlib.web.java.util.concurrent.locks;

/**
 * Condition of a lock: mapped as a class of the JDK too, which has none of this name, so that the compiler of TeaVM sees
 * the interface it implements.
 */
final class TLockCondition implements TCondition
{
    /** State of the lock. */
    private final LockState state;
    /** Number of signals given. */
    private final long[] signals = new long[1];

    /**
     * Creates the condition.
     *
     * @param state The state of the lock.
     */
    TLockCondition(LockState state)
    {
        super();
        this.state = state;
    }

    @Override
    public void awaitUninterruptibly()
    {
        state.await(signals);
    }

    @Override
    public void signalAll()
    {
        state.signalAll(signals);
    }
}
