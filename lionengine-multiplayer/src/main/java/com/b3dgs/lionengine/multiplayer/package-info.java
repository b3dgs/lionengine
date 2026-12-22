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

/**
 * Multiplayer: server-authoritative replication of an ECS world over the sessions of {@code network} (ADR-0038,
 * ADR-0113). A {@link com.b3dgs.lionengine.multiplayer.ReplicationSchema}, built identically on both sides with a
 * {@link com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder}, registers the replicated trait types
 * ({@link com.b3dgs.lionengine.multiplayer.ReplicatedTrait} with its
 * {@link com.b3dgs.lionengine.multiplayer.TraitCodec}), the replicated object types with their
 * {@link com.b3dgs.lionengine.multiplayer.ReplicatedTypeFactory} and the input action layout; its hash joins the
 * content hash checked when a client joins. A {@link com.b3dgs.lionengine.multiplayer.ServerWorld} marks objects
 * {@link com.b3dgs.lionengine.multiplayer.Replicated} and sends each player a snapshot of those relevant to it
 * ({@link com.b3dgs.lionengine.multiplayer.RelevanceFilter}), a delta against the last one it acknowledged or a
 * complete one (ADR-0115); a {@link com.b3dgs.lionengine.multiplayer.ClientWorld} mirrors them as proxies carrying
 * {@link com.b3dgs.lionengine.multiplayer.NetProxy}, applied with an explicit flush between two world updates, refuses
 * the structural changes game code makes to them, shows them interpolated (ADR-0123) and predicts those of its player
 * (ADR-0128). {@link com.b3dgs.lionengine.multiplayer.StandardCodecs} replicates the standard traits, and
 * {@link com.b3dgs.lionengine.multiplayer.DynamicsCodecs} those of the optional module {@code dynamics}. Each client
 * sends the input of its player every tick as {@link com.b3dgs.lionengine.multiplayer.InputFrame}s, and the server
 * world drives the {@code InputState} of each player from them (ADR-0118). A
 * {@link com.b3dgs.lionengine.multiplayer.Host} runs the server and the client of a player who hosts the game in one
 * process (ADR-0130). Everything runs on the runtime thread; no thread is started.
 */
package com.b3dgs.lionengine.multiplayer;
