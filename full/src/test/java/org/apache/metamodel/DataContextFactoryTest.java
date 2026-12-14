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
package org.apache.metamodel;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Properties;

import org.apache.metamodel.excel.ExcelConfiguration;
import org.apache.metamodel.excel.ExcelDataContext;
import org.bson.Document;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import junit.framework.TestCase;

public class DataContextFactoryTest extends TestCase {

    public void testCreateExcelDataContext() throws Exception {
        File file = new File("../excel/src/test/resources/xls_people.xls");
        assertTrue(file.exists());

        UpdateableDataContext dc;

        dc = DataContextFactory.createExcelDataContext(file);
        assertNotNull(dc);
        assertTrue(dc instanceof ExcelDataContext);

        dc = DataContextFactory.createExcelDataContext(file,
                new ExcelConfiguration());
        assertNotNull(dc);
        assertTrue(dc instanceof ExcelDataContext);
    }

    /**
     * The legacy MongoDB helper used to produce a data context with no tables
     * at all when it was called without table definitions: the constructor it
     * used passed them straight through, and the collections of the database
     * were never discovered. The helper detects them now.
     *
     * <p>
     * The test uses a database of its own and drops it afterwards. The MongoDB
     * of the integration tests is shared by the modules, and the legacy
     * MongoDB module asserts that the database it finds is empty - a test that
     * leaves a collection behind would break the next run of the build.
     */
    public void testCreateMongoDbDataContext() throws Exception {
        final String hostname = mongodbHostname();
        if (hostname == null) {
            System.out.println("!!! WARN !!! the MongoDB helper is ignored\r\n"
                    + "Configure mongodb.hostname in "
                    + System.getProperty("user.home")
                    + "/metamodel-integrationtest-configuration.properties to run this test");
            return;
        }

        final String databaseName = "metamodel_full_test";
        try (MongoClient client = MongoClients.create("mongodb://" + hostname + ":27017")) {
            client.getDatabase(databaseName).getCollection("my_collection").deleteMany(new Document());
            client.getDatabase(databaseName).getCollection("my_collection")
                    .insertOne(new Document("name", "ACME").append("amount", 100));
        }

        final UpdateableDataContext dc = DataContextFactory.createMongoDbDataContext(hostname, 27017, databaseName,
                null, null, null);
        try {
            assertNotNull(dc);
            assertTrue("the collection was not found: " + dc.getDefaultSchema().getTableNames(),
                    dc.getDefaultSchema().getTableNames().contains("my_collection"));
        } finally {
            ((java.io.Closeable) dc).close();
            try (MongoClient client = MongoClients.create("mongodb://" + hostname + ":27017")) {
                client.getDatabase(databaseName).drop();
            }
        }
    }

    /**
     * @return the host of the MongoDB to test against, or {@code null} when
     *         there is none to test against
     */
    private String mongodbHostname() {
        final File file = new File(System.getProperty("user.home"),
                "metamodel-integrationtest-configuration.properties");
        if (!file.exists()) {
            return null;
        }
        final Properties properties = new Properties();
        try (FileReader reader = new FileReader(file)) {
            properties.load(reader);
        } catch (IOException e) {
            return null;
        }
        final String hostname = properties.getProperty("mongodb.hostname");
        return hostname == null || hostname.isEmpty() ? null : hostname;
    }
}
