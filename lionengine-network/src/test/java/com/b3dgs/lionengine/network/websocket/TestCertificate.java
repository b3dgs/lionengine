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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Path;
import java.security.KeyStore;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/**
 * Certificate of a server on {@code localhost}, trusted by the same context.
 */
final class TestCertificate
{
    /**
     * Private constructor.
     */
    private TestCertificate()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Makes a certificate with the tool of the JDK.
     *
     * @param folder The folder of its file.
     * @return The context of the server and of its clients.
     * @throws Exception If impossible.
     */
    static SSLContext create(Path folder) throws Exception
    {
        final File file = folder.resolve("server.p12").toFile();
        final Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                                                   "-genkeypair", "-alias", "server", "-keyalg", "EC", "-dname",
                                                   "CN=localhost", "-ext", "san=dns:localhost", "-storetype", "PKCS12",
                                                   "-keystore", file.getPath(), "-storepass", "secret").start();
        assertEquals(0, process.waitFor());
        final char[] password = "secret".toCharArray();
        final KeyStore store = KeyStore.getInstance("PKCS12");
        try (FileInputStream input = new FileInputStream(file))
        {
            store.load(input, password);
        }
        final KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, password);
        final TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        final SSLContext context = SSLContext.getInstance("TLS");
        context.init(keys.getKeyManagers(), trust.getTrustManagers(), null);
        return context;
    }
}
