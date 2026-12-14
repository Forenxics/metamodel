/**
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.metamodel.mongodb.mongo3;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.apache.metamodel.DataContext;
import org.apache.metamodel.factory.AbstractDataContextFactory;
import org.apache.metamodel.factory.DataContextProperties;
import org.apache.metamodel.factory.ResourceFactoryRegistry;
import org.apache.metamodel.factory.UnsupportedDataContextPropertiesException;
import org.apache.metamodel.util.SimpleTableDef;

/**
 * A factory for MongoDB data contexts.
 *
 * <p>
 * The MongoDB module had a data context and a way to build one - the static
 * {@code createMongoDbDataContext} of the {@code full} module, and a Spring
 * delegate around it - but no {@link org.apache.metamodel.factory.DataContextFactory}.
 * That is the interface the registry loads, so a data context that has no
 * factory cannot be opened by name: the only way to reach MongoDB was to
 * construct the context in code.
 *
 * <p>
 * This factory closes that gap. It is registered under the type
 * {@code mongodb}, so {@code type=mongodb} in the properties of a data context
 * opens a MongoDB the same way {@code type=couchdb} opens a CouchDB.
 *
 * <p>
 * The properties are the ones the other factories use:
 *
 * <ul>
 * <li>{@code url} - a complete {@code mongodb://} URI. When it is given, it is
 * used as it is.</li>
 * <li>{@code hostname} and {@code port} - the server, defaulting to
 * {@code localhost} and 27017.</li>
 * <li>{@code database} - the database to open. It is required.</li>
 * <li>{@code username} and {@code password} - the credentials, when the server
 * wants them.</li>
 * <li>{@code table-defs} - the collections to expose. When they are left out,
 * the collections are discovered from the server.</li>
 * </ul>
 *
 * <p>
 * The connection string carries the database in its path, which is also the
 * default authentication source, and the credentials percent-encoded: a
 * password with an {@code @} or a {@code /} in it would otherwise end the
 * authority of the URI.
 */
public class MongoDbDataContextFactory extends AbstractDataContextFactory {

    /** The type this factory is registered under. */
    public static final String TYPE = "mongodb";

    /** The port a MongoDB server listens on when it is not told otherwise. */
    public static final int DEFAULT_PORT = 27017;

    /** The host a MongoDB server runs on when it is not told otherwise. */
    public static final String DEFAULT_HOSTNAME = "localhost";

    @Override
    protected String getType() {
        return TYPE;
    }

    @Override
    public DataContext create(DataContextProperties properties, ResourceFactoryRegistry resourceFactoryRegistry)
            throws UnsupportedDataContextPropertiesException {
        final String database = properties.getDatabaseName();
        if (database == null || database.trim().isEmpty()) {
            throw new UnsupportedDataContextPropertiesException(
                    "a MongoDB data context needs a database; the property 'database' was empty");
        }

        final String url = properties.getUrl();
        final String connectionString = url != null && !url.trim().isEmpty()
                ? url.trim()
                : buildConnectionString(properties, database.trim());

        final SimpleTableDef[] tableDefs = properties.getTableDefs();
        if (tableDefs != null && tableDefs.length > 0) {
            return new MongoDbDataContext(connectionString, database.trim(), tableDefs);
        }
        // Without table definitions the collections of the database are the
        // tables, and they are discovered rather than declared - a document
        // store has no schema to declare.
        return new MongoDbDataContext(connectionString, database.trim(), true);
    }

    /**
     * Builds the connection string of a server that is named by its host and
     * port rather than by a URI.
     *
     * @param properties the data context properties
     * @param database the database to open
     * @return the connection string
     */
    String buildConnectionString(DataContextProperties properties, String database) {
        final StringBuilder connectionString = new StringBuilder("mongodb://");

        final String username = properties.getUsername();
        if (username != null && !username.isEmpty()) {
            final String password = properties.getPassword();
            connectionString.append(encode(username)).append(':');
            if (password != null) {
                connectionString.append(encode(password));
            }
            connectionString.append('@');
        }

        final String hostname = properties.getHostname();
        connectionString.append(hostname == null || hostname.trim().isEmpty()
                ? DEFAULT_HOSTNAME
                : hostname.trim());

        final int port = getInt(properties.getPort(), DEFAULT_PORT);
        if (port > 0) {
            connectionString.append(':').append(port);
        }

        // The database in the path is also the default authentication source.
        connectionString.append('/').append(encode(database));
        return connectionString.toString();
    }

    /**
     * Percent-encodes a value for use in the authority of a connection string.
     *
     * <p>
     * The JDK's {@link URLEncoder} encodes for form data, so a space would
     * become a {@code +} rather than a {@code %20} - and a {@code +} in a
     * password would be read as a space.
     */
    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
                    .replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
