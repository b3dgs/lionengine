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
package com.b3dgs.lionengine.editor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * The agent server of the editor (editor-agents.md, "The protocol of serve", ADR-0415): the Model Context Protocol over
 * the standard input and output, JSON-RPC 2.0 messages one per line of UTF-8 text (the stdio transport). It reads one
 * line, answers it, then reads the next, until the end of its input; nothing but messages is written on the standard
 * output.
 *
 * <p>
 * Served: {@code initialize} (protocol version {@value #PROTOCOL_VERSION}, the server {@value #NAME} with the version
 * of the editor, the capability {@code tools}), {@code ping}, {@code tools/list} and {@code tools/call} of the
 * {@link AgentTools}. A notification (a message without id) is not answered. Errors: {@value AgentMessage#PARSE_ERROR}
 * a line that is not JSON, {@value AgentMessage#INVALID_REQUEST} a message that is not a request,
 * {@value AgentMessage#METHOD_NOT_FOUND} an unknown method, {@value AgentMessage#INVALID_PARAMS} wrong parameters (an
 * unknown tool, a missing or mistyped argument), {@value AgentMessage#INTERNAL_ERROR} an exception nobody expected (a
 * defect of the code of the game or of the editor), its trace on the standard error: the session and its edits not
 * saved are kept (ADR-0469). A tool that refuses answers a result marked {@code isError}.
 * </p>
 */
final class AgentServer
{
    /** The version of the protocol served. */
    static final String PROTOCOL_VERSION = "2025-06-18";
    /** The name of the server. */
    static final String NAME = "lionengine-editor";
    /** The version of the editor run from its classes, without the version of a JAR. */
    static final String DEVELOPMENT = "development";
    /** Source of a message in the errors. */
    private static final String SOURCE = "stdin";
    /** Member of the method. */
    private static final String METHOD = "method";
    /** Member of the parameters. */
    private static final String PARAMS = "params";
    /** Member of the content of a tool result. */
    private static final String CONTENT = "content";
    /** Member of a type. */
    private static final String TYPE = "type";
    /** Member and method of the tools. */
    private static final String TOOLS_MEMBER = "tools";
    /** Member of a name. */
    private static final String NAME_MEMBER = "name";
    /** Member and type of a text. */
    private static final String TEXT = "text";

    /**
     * Returns the version of the editor.
     *
     * @return The implementation version of its JAR, {@value #DEVELOPMENT} without one.
     */
    static String getVersion()
    {
        final String version = AgentServer.class.getPackage().getImplementationVersion();
        return version == null ? DEVELOPMENT : version;
    }

    /** The reader of the messages. */
    private final JsonReader reader = new JsonReader();
    /** The tools. */
    private final AgentTools tools;
    /** The standard output: the messages. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;

    /**
     * Creates the server of a workspace.
     *
     * @param workspace The workspace of the project.
     * @param out The standard output, UTF-8.
     * @param err The standard error, for the trace of an unexpected exception of the code of the game.
     */
    AgentServer(Workspace workspace, PrintStream out, PrintStream err)
    {
        tools = new AgentTools(workspace);
        this.out = out;
        this.err = err;
    }

    /**
     * Serves the messages of an input until its end.
     *
     * @param input The standard input, UTF-8.
     * @throws IOException If the input cannot be read.
     */
    void serve(BufferedReader input) throws IOException
    {
        String line = input.readLine();
        while (line != null)
        {
            if (!line.isBlank())
            {
                final String answer = answer(line);
                if (answer != null)
                {
                    out.println(answer);
                    out.flush();
                }
            }
            line = input.readLine();
        }
    }

    /**
     * Answers a line.
     *
     * @param line The line.
     * @return The answer, {@code null} for a notification.
     */
    String answer(String line)
    {
        String answer;
        try
        {
            answer = request(reader.read(line, SOURCE));
        }
        catch (final DefinitionException exception)
        {
            answer = AgentMessage.error(null, AgentMessage.PARSE_ERROR, Problem.describe(exception));
        }
        return answer;
    }

    /**
     * Answers a message.
     *
     * @param message The message.
     * @return The answer, {@code null} for a notification.
     */
    private String request(JsonValue message)
    {
        String answer = null;
        if (message.getKind() != JsonValue.Kind.OBJECT)
        {
            answer = AgentMessage.error(null, AgentMessage.INVALID_REQUEST, "Not a request");
        }
        else
        {
            final JsonValue id = message.asObject().get(AgentMessage.ID);
            final JsonValue method = message.asObject().get(METHOD);
            final JsonValue version = message.asObject().get(AgentMessage.JSONRPC);
            if (!isRequest(version, method, id))
            {
                answer = AgentMessage.error(id, AgentMessage.INVALID_REQUEST, "Not a JSON-RPC 2.0 request");
            }
            else if (id != null)
            {
                answer = tryMethod(id, method.asString(), message.asObject().get(PARAMS));
            }
        }
        return answer;
    }

    /**
     * Tells whether a message is a request or a notification of JSON-RPC 2.0.
     *
     * @param version Its version, {@code null} if none.
     * @param method Its method, {@code null} if none.
     * @param id Its id, {@code null} if none.
     * @return {@code true} if it is.
     */
    private static boolean isRequest(JsonValue version, JsonValue method, JsonValue id)
    {
        final boolean header = version != null
                               && version.getKind() == JsonValue.Kind.STRING
                               && AgentMessage.VERSION.equals(version.asString());
        final boolean named = method != null && method.getKind() == JsonValue.Kind.STRING;
        return header && named && (id == null || isId(id));
    }

    /**
     * Tells whether a value is an id of JSON-RPC.
     *
     * @param id The value.
     * @return {@code true} for a string or an integer.
     */
    private static boolean isId(JsonValue id)
    {
        return id.getKind() == JsonValue.Kind.STRING || id.getKind() == JsonValue.Kind.LONG;
    }

    /**
     * Answers a method, whatever the code of the game throws: a playtest runs its rules, a check its readers.
     *
     * @param id The id.
     * @param method The method.
     * @param params Its parameters, {@code null} if none.
     * @return The answer, an internal error for an unexpected exception.
     */
    private String tryMethod(JsonValue id, String method, JsonValue params)
    {
        String answer;
        try
        {
            answer = method(id, method, params);
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            exception.printStackTrace(err);
            answer = AgentMessage.error(id,
                                        AgentMessage.INTERNAL_ERROR,
                                        "Unexpected " + exception + ", trace on the standard error");
        }
        return answer;
    }

    /**
     * Answers a method.
     *
     * @param id The id.
     * @param method The method.
     * @param params Its parameters, {@code null} if none.
     * @return The answer.
     */
    private String method(JsonValue id, String method, JsonValue params)
    {
        final String answer;
        switch (method)
        {
            case "initialize" -> answer = AgentMessage.result(id, AgentServer::initialize);
            case "ping" -> answer = AgentMessage.result(id, writer -> writer.beginObject().endObject());
            case TOOLS_MEMBER + "/list" -> answer = AgentMessage.result(id, AgentServer::list);
            case TOOLS_MEMBER + "/call" -> answer = call(id, params);
            default -> answer = AgentMessage.error(id, AgentMessage.METHOD_NOT_FOUND, "Unknown method: " + method);
        }
        return answer;
    }

    /**
     * Writes the result of {@code initialize}.
     *
     * @param writer The writer.
     */
    private static void initialize(JsonWriter writer)
    {
        writer.beginObject()
              .name("protocolVersion")
              .value(PROTOCOL_VERSION)
              .name("capabilities")
              .beginObject()
              .name(TOOLS_MEMBER)
              .beginObject()
              .name("listChanged")
              .value(false)
              .endObject()
              .endObject()
              .name("serverInfo")
              .beginObject()
              .name(NAME_MEMBER)
              .value(NAME)
              .name("version")
              .value(getVersion())
              .endObject()
              .endObject();
    }

    /**
     * Writes the result of {@code tools/list}.
     *
     * @param writer The writer.
     */
    private static void list(JsonWriter writer)
    {
        writer.beginObject().name(TOOLS_MEMBER).beginArray();
        for (final ToolDefinition tool : AgentTools.getDefinitions())
        {
            tool.write(writer);
        }
        writer.endArray().endObject();
    }

    /**
     * Answers {@code tools/call}.
     *
     * @param id The id.
     * @param params The parameters: the name of the tool and its arguments.
     * @return The answer.
     */
    private String call(JsonValue id, JsonValue params)
    {
        String answer;
        try
        {
            if (params == null || params.getKind() != JsonValue.Kind.OBJECT)
            {
                throw new InvalidParamsException("Parameters not an object");
            }
            final JsonValue name = params.asObject().get(NAME_MEMBER);
            if (name == null || name.getKind() != JsonValue.Kind.STRING)
            {
                throw new InvalidParamsException("Name of the tool not a string");
            }
            final ToolResult result = tools.call(name.asString(), params.asObject().get("arguments"));
            answer = AgentMessage.result(id, writer -> write(writer, result));
        }
        catch (final InvalidParamsException exception)
        {
            answer = AgentMessage.error(id, AgentMessage.INVALID_PARAMS, Problem.describe(exception));
        }
        return answer;
    }

    /**
     * Writes a tool result.
     *
     * @param writer The writer.
     * @param result The result.
     */
    private static void write(JsonWriter writer, ToolResult result)
    {
        writer.beginObject().name(CONTENT).beginArray();
        if (result.text() != null)
        {
            writer.beginObject().name(TYPE).value(TEXT).name(TEXT).value(result.text()).endObject();
        }
        for (final String image : result.images())
        {
            writer.beginObject().name(TYPE).value("image").name("data").value(image);
            writer.name("mimeType").value("image/png").endObject();
        }
        for (final String note : result.notes())
        {
            writer.beginObject().name(TYPE).value(TEXT).name(TEXT).value(note).endObject();
        }
        writer.endArray().name("isError").value(result.error()).endObject();
    }
}
