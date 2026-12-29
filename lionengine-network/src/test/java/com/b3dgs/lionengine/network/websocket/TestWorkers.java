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
package com.b3dgs.lionengine.network.websocket;

import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.WorkerTask;

/**
 * Pool that starts a thread per task.
 */
final class TestWorkers implements WorkerPool
{
    @Override
    public void submit(WorkerTask task)
    {
        final Thread thread = new Thread(task::execute);
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public int getWorkerCount()
    {
        return 1;
    }
}
