package com.b3dgs.lionengine.network;

/**
 * Byte messages of the sessions for the tests of the package: a channel listener that receives the game messages as
 * bytes instead of their message listeners, and the sending of bytes on the reliable channel and the unreliable
 * streams, with the checks of the sending methods of the sessions (REQ-NET-004, ADR-0106, ADR-0109).
 */
final class ByteChannels
{
    /**
     * Sets the channel listener of a server.
     *
     * @param server The server.
     * @param listener The listener, or {@code null} to read the game messages by their types again.
     */
    static void listen(NetworkServer server, ChannelListener listener)
    {
        listen(server.getLink().getChannels(), listener);
    }

    /**
     * Sets the channel listener of a client.
     *
     * @param client The client.
     * @param listener The listener, or {@code null} to read the game messages by their types again.
     */
    static void listen(NetworkClient client, ChannelListener listener)
    {
        listen(client.getLink().getChannels(), listener);
    }

    /**
     * Sets the channel listener of a session, which keeps its own messages.
     *
     * @param channels The channels of the session.
     * @param listener The listener of the game messages, or {@code null} to give them to the session again.
     */
    private static void listen(Channels channels, ChannelListener listener)
    {
        ChannelListener session = channels.getListener();
        if (session instanceof final Route route)
        {
            session = route.session();
        }
        if (listener == null)
        {
            channels.setListener(session);
        }
        else
        {
            channels.setListener(new Route(session, listener));
        }
    }

    /**
     * Queues a reliable message for a player.
     *
     * @param server The server.
     * @param playerId The player id.
     * @param message The message, copied, at most 65,538 bytes.
     * @throws IllegalArgumentException If no connected player has this id, or the message is {@code null} or too
     *             large.
     * @throws IllegalStateException If the server is closed.
     */
    static void sendReliable(NetworkServer server, int playerId, NetWriter message)
    {
        server.connection(playerId).sendReliable(message);
    }

    /**
     * Queues an unreliable message for a player.
     *
     * @param server The server.
     * @param playerId The player id.
     * @param stream The stream, in {@code [0, 254]}.
     * @param message The message, copied, at most 255 fragments of the connection.
     * @throws IllegalArgumentException If no connected player has this id, the stream is out of range, or the message
     *             is {@code null} or too large.
     * @throws IllegalStateException If the server is closed.
     */
    static void sendUnreliable(NetworkServer server, int playerId, int stream, NetWriter message)
    {
        server.connection(playerId).sendUnreliable(stream, message);
    }

    /**
     * Queues a reliable message for the server.
     *
     * @param client The client.
     * @param message The message, copied, at most 65,538 bytes.
     * @throws IllegalArgumentException If the message is {@code null} or too large.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    static void sendReliable(NetworkClient client, NetWriter message)
    {
        client.connected().sendReliable(message);
    }

    /**
     * Queues an unreliable message for the server.
     *
     * @param client The client.
     * @param stream The stream, in {@code [0, 254]}.
     * @param message The message, copied, at most 255 fragments of the connection.
     * @throws IllegalArgumentException If the stream is out of range, or the message is {@code null} or too large.
     * @throws IllegalStateException If the client is closed or not connected.
     */
    static void sendUnreliable(NetworkClient client, int stream, NetWriter message)
    {
        client.connected().sendUnreliable(stream, message);
    }

    /**
     * Private constructor.
     */
    private ByteChannels()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Gives the session messages to the session and the game messages to a listener.
     *
     * @param session The listener of the session.
     * @param game The listener of the game messages.
     */
    private record Route(ChannelListener session, ChannelListener game) implements ChannelListener
    {
        @Override
        public void onReliable(int senderId, NetReader message)
        {
            if (SessionMessages.isSession(message))
            {
                session.onReliable(senderId, message);
            }
            else
            {
                game.onReliable(senderId, message);
            }
        }

        @Override
        public void onUnreliable(int senderId, int stream, NetReader message)
        {
            if (stream == Protocol.SESSION_STREAM)
            {
                session.onUnreliable(senderId, stream, message);
            }
            else
            {
                game.onUnreliable(senderId, stream, message);
            }
        }
    }
}
