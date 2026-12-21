package com.cloudinary.test;

import com.cloudinary.api.ApiResponse;
import com.cloudinary.api.exceptions.GeneralError;
import com.cloudinary.utils.ObjectUtils;
import com.sun.net.httpserver.HttpExchange;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Offline tests (local HTTP server) for how the body of an API response is parsed.
 */
public class ApiResponseBodyTest extends MockedApiTest {
    private static final String NOT_OBJECT_OR_ARRAY = "Invalid JSON response from server: expected an object or an array, got ";

    private volatile int status = 200;
    private volatile String responseBody;
    private volatile boolean truncate = false;

    @Override
    protected void respond(HttpExchange exchange, String req) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("X-FeatureRateLimit-Limit", "500");
        exchange.getResponseHeaders().set("X-FeatureRateLimit-Remaining", "499");
        exchange.getResponseHeaders().set("X-FeatureRateLimit-Reset", "Wed, 01 Jan 2031 00:00:00 GMT");
        if (truncate) {
            // promise more bytes than we send, then drop the connection mid-body
            exchange.sendResponseHeaders(200, 1_000_000);
            OutputStream os = exchange.getResponseBody();
            os.write(responseBody.getBytes(StandardCharsets.UTF_8));
            os.flush();
            exchange.close();
            return;
        }
        byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
    }

    private ApiResponse call(String body) throws Exception {
        responseBody = body;
        return cloudinary.api().ping(null);
    }

    private void assertInvalid(String body, String expectedMessage) throws Exception {
        try {
            call(body);
            fail("expected RuntimeException for body: " + body);
        } catch (GeneralError e) {
            fail("unexpected GeneralError for body: " + body);
        } catch (RuntimeException e) {
            if (expectedMessage != null) {
                assertEquals(body, expectedMessage, e.getMessage());
            } else {
                assertTrue(e.getMessage(), e.getMessage().startsWith("Invalid JSON response from server"));
            }
        }
    }

    @Test
    public void testObjectBodyIsUnchanged() throws Exception {
        ApiResponse res = call("{\"status\":\"ok\",\"count\":2,\"nested\":{\"a\":[1,null]},\"none\":null}");
        assertEquals(new java.util.HashSet<String>(Arrays.asList("status", "count", "nested", "none")), res.keySet());
        assertEquals("ok", res.get("status"));
        assertEquals(2, res.get("count"));
        assertEquals(Arrays.asList(1, null), ((Map<?, ?>) res.get("nested")).get("a"));
        assertNull(res.get("none"));
        assertEquals(500L, res.apiRateLimit().getLimit());
    }

    @Test
    public void testEmptyObjectBodyIsUnchanged() throws Exception {
        assertTrue(call("{}").isEmpty());
    }

    @Test
    public void testObjectBodyWithDataKeyIsUnchanged() throws Exception {
        ApiResponse res = call("{\"data\":[1,2],\"total\":2}");
        assertEquals(Arrays.asList(1, 2), res.get("data"));
        assertEquals(2, res.get("total"));
        assertEquals(2, res.size());
    }

    @Test
    public void testEmptyArrayBodyIsReturnedUnderData() throws Exception {
        ApiResponse res = call("[]");
        assertEquals(Collections.singleton("data"), res.keySet());
        assertTrue(((List<?>) res.get("data")).isEmpty());
        assertEquals(500L, res.apiRateLimit().getLimit());
        assertEquals(499L, res.apiRateLimit().getRemaining());
    }

    @Test
    public void testArrayOfObjectsIsReturnedUnderData() throws Exception {
        ApiResponse res = call("[{\"field_id\":\"f1\",\"id\":\"a\",\"value\":\"vé中\"},{\"data\":1,\"values\":null}]");
        assertEquals(Collections.singleton("data"), res.keySet());
        List<?> data = (List<?>) res.get("data");
        assertEquals(2, data.size());
        assertEquals(ObjectUtils.asMap("field_id", "f1", "id", "a", "value", "vé中"), data.get(0));
        Map<?, ?> second = (Map<?, ?>) data.get(1);
        assertEquals(1, second.get("data"));
        assertTrue(second.containsKey("values"));
        assertNull(second.get("values"));
    }

    @Test
    public void testArrayOfOtherValuesIsReturnedUnderData() throws Exception {
        ApiResponse res = call("[\"a\",1,true,null,[1,2],{\"k\":\"v\"}]");
        assertEquals(Arrays.asList("a", 1, true, null, Arrays.asList(1, 2), ObjectUtils.asMap("k", "v")), res.get("data"));
    }

    @Test
    public void testLeadingWhitespaceIsIgnored() throws Exception {
        assertEquals(Arrays.asList(1), call(" \r\n\t[1]\n").get("data"));
        assertEquals("ok", call(" \r\n\t{\"status\":\"ok\"}\n").get("status"));
    }

    @Test
    public void testLargeArrayBodyIsParsed() throws Exception {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < 100_000; i++) {
            sb.append(i == 0 ? "" : ",").append("{\"field_id\":\"f\",\"id\":\"id").append(i).append("\",\"value\":\"v").append(i).append("\"}");
        }
        List<?> data = (List<?>) call(sb.append("]").toString()).get("data");
        assertEquals(100_000, data.size());
        assertEquals("v99999", ((Map<?, ?>) data.get(99_999)).get("value"));
    }

    @Test
    public void testSkipResponseBodyWithArrayBodyReturnsEmptyResponse() throws Exception {
        responseBody = "[{\"id\":\"a\"}]";
        ApiResponse res = cloudinary.api().ping(ObjectUtils.asMap("skip_response_body", true));
        assertTrue(res.isEmpty());
        assertEquals(499L, res.apiRateLimit().getRemaining());
    }

    @Test
    public void testOtherJsonValuesThrowInvalidJsonRuntimeException() throws Exception {
        assertInvalid("\"red\"", NOT_OBJECT_OR_ARRAY + "string: red");
        assertInvalid("123", NOT_OBJECT_OR_ARRAY + "number: 123");
        assertInvalid("1.5", NOT_OBJECT_OR_ARRAY + "number: 1.5");
        assertInvalid("true", NOT_OBJECT_OR_ARRAY + "boolean: true");
        assertInvalid("false", NOT_OBJECT_OR_ARRAY + "boolean: false");
        assertInvalid("null", NOT_OBJECT_OR_ARRAY + "null");
    }

    @Test
    public void testNonJsonTextThrowsInvalidJsonRuntimeException() throws Exception {
        // Unquoted text is read up to the first JSON delimiter
        assertInvalid("<html><body>Bad Gateway</body></html>", NOT_OBJECT_OR_ARRAY + "string: <html><body>Bad Gateway<");
        assertInvalid("Bad Gateway", NOT_OBJECT_OR_ARRAY + "string: Bad Gateway");
        assertInvalid("OK", NOT_OBJECT_OR_ARRAY + "string: OK");
    }

    @Test
    public void testMalformedJsonThrowsInvalidJsonRuntimeException() throws Exception {
        for (String body : Arrays.asList("[{\"id\":\"a\"", "[1,", "{\"id\": not json", "{\"id\":\"a\"", "", " ")) {
            assertInvalid(body, null);
        }
    }

    @Test
    public void testConnectionDroppedMidArrayThrowsGeneralError() throws Exception {
        truncate = true;
        try {
            call("[{\"field_id\":\"f1\",\"id\":\"a");
            fail("expected GeneralError");
        } catch (GeneralError e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("Error executing request"));
        }
    }

    @Test
    public void testErrorStatusWithArrayBodyThrowsInvalidJsonRuntimeException() throws Exception {
        status = 500;
        assertInvalid("[]", null);
    }
}
