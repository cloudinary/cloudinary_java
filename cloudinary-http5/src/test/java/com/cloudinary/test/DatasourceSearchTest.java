package com.cloudinary.test;

import com.cloudinary.utils.ObjectUtils;
import com.sun.net.httpserver.HttpExchange;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Offline tests (local HTTP server) for the datasource search requests.
 */
public class DatasourceSearchTest extends MockedApiTest {
    private volatile String responseBody = "{\"values\":[]}";

    @Override
    protected void respond(HttpExchange exchange, String req) throws IOException {
        byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
    }

    @Test
    public void testSearchFieldDatasourceRequest() throws Exception {
        cloudinary.api().searchMetadataFieldDatasource("upc", null, null);
        assertEquals("POST", getHttpMethod());
        assertTrue(getURL(), getURL().endsWith("/metadata_fields/upc/datasource/search"));
        assertNull(getParam("term"));
        assertNull(getParam("max_results"));
        assertNull(getParam("exact_match"));
        assertNull(getParam("payload"));

        cloudinary.api().searchMetadataFieldDatasource("upc", "red", ObjectUtils.asMap(
                "max_results", 5, "exact_match", true, "payload", ObjectUtils.asMap("color", "dark"),
                "timeout", 30));
        assertEquals("red", getParam("term"));
        assertEquals(5, getParam("max_results"));
        assertEquals(true, getParam("exact_match"));
        assertEquals(ObjectUtils.asMap("color", "dark"), getParam("payload"));
        assertNull(getParam("timeout"));
    }

    @Test
    public void testSearchAllDatasourcesRequest() throws Exception {
        responseBody = "[]";
        cloudinary.api().searchAllMetadataFieldDatasources("red", null);
        assertEquals("POST", getHttpMethod());
        assertTrue(getURL(), getURL().endsWith("/metadata_fields/datasource/search"));
        assertEquals("red", getParam("term"));
        assertNull(getParam("max_results"));

        cloudinary.api().searchAllMetadataFieldDatasources("red", ObjectUtils.asMap(
                "max_results", 5, "exact_match", true));
        assertEquals("red", getParam("term"));
        assertEquals(5, getParam("max_results"));
        assertNull(getParam("exact_match"));
    }

    @Test
    public void testSearchAllDatasourcesRequiresTerm() throws Exception {
        try {
            cloudinary.api().searchAllMetadataFieldDatasources(null, ObjectUtils.asMap("max_results", 5));
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertEquals("Must supply term", e.getMessage());
        }
        // No request was sent
        assertNull(getURL());
    }

    @Test
    public void testBlankTermIsSentAsIs() throws Exception {
        cloudinary.api().searchMetadataFieldDatasource("upc", "", ObjectUtils.asMap("exact_match", true));
        assertEquals("", getParam("term"));
        assertEquals(true, getParam("exact_match"));

        cloudinary.api().searchMetadataFieldDatasource("upc", " ", null);
        assertEquals(" ", getParam("term"));

        responseBody = "[]";
        cloudinary.api().searchAllMetadataFieldDatasources("", null);
        assertEquals("", getParam("term"));

        cloudinary.api().searchAllMetadataFieldDatasources(" ", null);
        assertEquals(" ", getParam("term"));
    }
}
