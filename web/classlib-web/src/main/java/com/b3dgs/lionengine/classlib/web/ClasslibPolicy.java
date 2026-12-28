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
package com.b3dgs.lionengine.classlib.web;

import java.util.Set;

import org.teavm.extension.spi.substitution.SubstitutionPolicy;
import org.teavm.extension.spi.substitution.SubstitutionSink;

/**
 * Tells the compiler of TeaVM which classes of the JDK this library gives (ADR-0545): {@code java.<package>.<Name>} is
 * {@code com.b3dgs.lionengine.classlib.web.java.<package>.T<Name>}. Run by the compiler, never in a page.
 *
 * @since 11.0.0
 */
public final class ClasslibPolicy implements SubstitutionPolicy
{
    /** Classes given by this library. */
    private static final Set<String> CLASSES = Set.of("java.net.DatagramSocket",
                                                      "java.net.Inet4Address",
                                                      "java.net.InetAddress",
                                                      "java.net.InetSocketAddress",
                                                      "java.net.NetworkInterface",
                                                      "java.net.SocketAddress",
                                                      "java.net.SocketException",
                                                      "java.net.UnknownHostException",
                                                      "java.nio.channels.DatagramChannel",
                                                      "java.nio.channels.SelectableChannel",
                                                      "java.nio.channels.UnsupportedAddressTypeException",
                                                      "java.security.Key",
                                                      "java.security.MessageDigest",
                                                      "java.util.ArrayDeque",
                                                      "java.util.StringJoiner",
                                                      "java.util.concurrent.Future",
                                                      "java.util.concurrent.FutureTask",
                                                      "java.util.concurrent.locks.Condition",
                                                      "java.util.concurrent.locks.LockCondition",
                                                      "java.util.concurrent.locks.LockSupport",
                                                      "java.util.concurrent.locks.ReentrantLock",
                                                      "java.util.zip.Inflater",
                                                      "javax.crypto.Mac",
                                                      "javax.crypto.spec.SecretKeySpec");

    /**
     * Creates the policy.
     */
    public ClasslibPolicy()
    {
        super();
    }

    @Override
    public void contribute(SubstitutionSink sink)
    {
        sink.selectClasses(CLASSES::contains).packagePrefix("com.b3dgs.lionengine.classlib.web.").simpleNamePrefix("T");
    }
}
