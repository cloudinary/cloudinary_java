package com.cloudinary.test;

import com.cloudinary.utils.ObjectUtils;
import com.sun.net.httpserver.HttpExchange;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Offline tests (local HTTP server) for the request sent when deleting datasource entries.
 */
public class DatasourceDeleteEntriesTest extends MockedApiTest {

    @Override
    protected void respond(HttpExchange exchange, String req) throws IOException {
        byte[] body = "{\"values\":[]}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
    }

    @Test
    public void testDeleteEntriesPermanentParam() throws Exception {
        cloudinary.api().deleteDatasourceEntries("upc", Arrays.asList("a"));
        assertEquals(Arrays.asList("a"), getParam("external_ids"));
        assertNull(getParam("permanent"));

        cloudinary.api().deleteDatasourceEntries("upc", Arrays.asList("a"),
                ObjectUtils.asMap("permanent", true));
        assertEquals("DELETE", getHttpMethod());
        assertTrue(getURL(), getURL().endsWith("/metadata_fields/upc/datasource"));
        assertEquals(Arrays.asList("a"), getParam("external_ids"));
        assertEquals(true, getParam("permanent"));
    }
}
