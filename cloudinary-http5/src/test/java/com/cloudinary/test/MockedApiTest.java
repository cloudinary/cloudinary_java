package com.cloudinary.test;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.cloudinary.json.JSONObject;
import org.junit.After;
import org.junit.Before;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Base class for offline tests: runs the SDK against a local HTTP server that mocks the API
 * and exposes the last request it received.
 */
public abstract class MockedApiTest extends MockableTest {
    private HttpServer server;
    private volatile String httpMethod;
    private volatile String url;
    private volatile String body;

    @Before
    public void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext("/", exchange -> {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = exchange.getRequestBody()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bytes.write(buf, 0, n);
            }
            String req = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            httpMethod = exchange.getRequestMethod();
            url = baseUrl + exchange.getRequestURI();
            body = req;
            respond(exchange, req);
        });
        server.start();
        Map<String, Object> config = ObjectUtils.asMap(
                "cloud_name", "test", "api_key", "key", "api_secret", "secret",
                "upload_prefix", baseUrl);
        cloudinary = new Cloudinary(config);
    }

    @After
    public void tearDown() {
        server.stop(0);
    }

    // Writes the mocked response for a received request.
    protected abstract void respond(HttpExchange exchange, String req) throws IOException;

    // Returns a parameter from the JSON body of the last request.
    @Override
    protected Object getParam(String name) {
        return ObjectUtils.toMap(new JSONObject(body)).get(name);
    }

    @Override
    protected String getURL() {
        return url;
    }

    @Override
    protected String getHttpMethod() {
        return httpMethod;
    }
}
