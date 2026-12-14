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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.metamodel.DataContext;
import org.apache.metamodel.factory.DataContextFactory;
import org.apache.metamodel.factory.DataContextFactoryRegistry;
import org.apache.metamodel.factory.DataContextFactoryRegistryImpl;
import org.apache.metamodel.factory.DataContextPropertiesImpl;
import org.apache.metamodel.factory.UnsupportedDataContextPropertiesException;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;

/**
 * The factory that lets a MongoDB be opened by name.
 *
 * <p>
 * The first test is the one that matters: the registry has to find the
 * factory, because a factory that is not registered cannot be reached by
 * anybody but the code that constructs it.
 */
public class MongoDbDataContextFactoryTest extends MongoDbTestCase {

    /**
     * The registry finds the factory, and the factory answers to the type
     * "mongodb".
     */
    public void testTheFactoryIsRegisteredUnderItsType() {
        final DataContextFactoryRegistry registry = DataContextFactoryRegistryImpl.createFromClasspath();

        final Map<String, Object> properties = new HashMap<>();
        properties.put("type", MongoDbDataContextFactory.TYPE);
        final DataContextPropertiesImpl dataContextProperties = new DataContextPropertiesImpl(properties);

        DataContextFactory factory = null;
        for (DataContextFactory candidate : registry.getFactories()) {
            if (candidate.accepts(dataContextProperties, null)) {
                factory = candidate;
                break;
            }
        }
        assertNotNull("the registry does not accept a 'mongodb' data context", factory);
        assertTrue("the factory is not the MongoDB one", factory instanceof MongoDbDataContextFactory);
    }

    /**
     * A data context without a database is a mistake in the configuration, and
     * it is refused with a message that says so - rather than with a driver
     * error about a URI.
     */
    public void testADataContextWithoutADatabaseIsRefused() {
        final Map<String, Object> properties = new HashMap<>();
        properties.put("type", MongoDbDataContextFactory.TYPE);
        properties.put("hostname", "localhost");
        try {
            new MongoDbDataContextFactory().create(new DataContextPropertiesImpl(properties), null);
            fail("a data context without a database should have been refused");
        } catch (UnsupportedDataContextPropertiesException e) {
            assertTrue("the message does not name the database: " + e.getMessage(),
                    e.getMessage().contains("database"));
        }
    }

    /**
     * The connection string carries the server, the port and the database, and
     * the credentials are percent-encoded - a password with an {@code @} in it
     * would otherwise end the authority of the URI.
     */
    public void testTheConnectionStringCarriesTheServerAndTheDatabase() {
        final Map<String, Object> properties = new HashMap<>();
        properties.put("type", MongoDbDataContextFactory.TYPE);
        properties.put("hostname", "db.internal");
        properties.put("port", 27018);
        properties.put("database", "warehouse");
        properties.put("username", "reader");
        properties.put("password", "p@ss word");

        final String connectionString = new MongoDbDataContextFactory()
                .buildConnectionString(new DataContextPropertiesImpl(properties), "warehouse");

        assertEquals("mongodb://reader:p%40ss%20word@db.internal:27018/warehouse", connectionString);
    }

    /**
     * The defaults: a server on this host, on the port MongoDB listens on.
     */
    public void testTheConnectionStringFallsBackToTheDefaults() {
        final Map<String, Object> properties = new HashMap<>();
        properties.put("type", MongoDbDataContextFactory.TYPE);

        final String connectionString = new MongoDbDataContextFactory()
                .buildConnectionString(new DataContextPropertiesImpl(properties), "warehouse");

        assertEquals("mongodb://localhost:27017/warehouse", connectionString);
    }

    /**
     * The point of the factory: a data context, opened by name, over a real
     * MongoDB.
     *
     * <p>
     * The test uses a database of its own and drops it afterwards. The MongoDB
     * of the integration tests is shared by the modules, and the legacy module
     * asserts that the database it finds is empty - a test that leaves a
     * collection behind would break the next run of the build.
     */
    public void testTheFactoryOpensTheDatabase() throws Exception {
        if (!isConfigured()) {
            System.out.println(getInvalidConfigurationMessage());
            return;
        }

        final String databaseName = "metamodel_factory_test";
        final MongoClient client = MongoClients.create("mongodb://" + getHostname() + ":27017");
        try {
            final MongoDatabase database = client.getDatabase(databaseName);
            final MongoCollection<org.bson.Document> collection = database.getCollection(getCollectionName());
            collection.deleteMany(new org.bson.Document());
            collection.insertOne(new org.bson.Document("name", "ACME").append("amount", 100));

            final Map<String, Object> properties = new HashMap<>();
            properties.put("type", MongoDbDataContextFactory.TYPE);
            properties.put("hostname", getHostname());
            properties.put("port", 27017);
            properties.put("database", databaseName);

            final DataContext dataContext = new MongoDbDataContextFactory()
                    .create(new DataContextPropertiesImpl(properties), null);
            try {
                final List<String> tableNames = dataContext.getDefaultSchema().getTableNames();
                assertTrue("the collection was not found: " + tableNames,
                        tableNames.contains(getCollectionName()));

                final org.apache.metamodel.data.DataSet dataSet = dataContext.query()
                        .from(getCollectionName()).select("name", "amount").execute();
                try {
                    assertTrue("the document was not returned", dataSet.next());
                    assertEquals("ACME", dataSet.getRow().getValue(0));
                    assertEquals(100, ((Number) dataSet.getRow().getValue(1)).intValue());
                    assertFalse("more than one document was returned", dataSet.next());
                } finally {
                    dataSet.close();
                }
            } finally {
                // The context owns the client it opened, and closes it.
                ((java.io.Closeable) dataContext).close();
            }
        } finally {
            client.getDatabase(databaseName).drop();
            client.close();
        }
    }
}
