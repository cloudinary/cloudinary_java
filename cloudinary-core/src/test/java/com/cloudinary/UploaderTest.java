package com.cloudinary;

import com.cloudinary.strategies.AbstractUploaderStrategy;
import com.cloudinary.utils.ObjectUtils;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class UploaderTest {

    private File file;
    private List<Map> sentOptions;
    private Cloudinary cloudinary;
    private Uploader uploader;

    @Before
    public void setUp() throws IOException {
        file = File.createTempFile("upload-large", ".bin");
        file.deleteOnExit();
        Files.write(file.toPath(), new byte[]{1, 2, 3});

        sentOptions = new ArrayList<Map>();
        AbstractUploaderStrategy strategy = new AbstractUploaderStrategy() {
            @Override
            public Map callApi(String action, Map<String, Object> params, Map options, Object file, ProgressCallback progressCallback) {
                sentOptions.add(options);
                return ObjectUtils.asMap("public_id", "sample");
            }
        };
        cloudinary = new Cloudinary("cloudinary://a:b@test123?load_strategies=false&analytics=false");
        uploader = new Uploader(cloudinary, strategy);
    }

    @Test
    public void uploadLargeAcceptsUnmodifiableOptions() throws IOException {
        Map options = Collections.unmodifiableMap(ObjectUtils.asMap("resource_type", "raw"));

        uploader.uploadLarge(file, options);

        assertEquals(1, sentOptions.size());
        assertEquals(file.getName(), sentOptions.get(0).get("filename"));
    }

    @Test
    public void uploadLargeDoesNotModifyCallerOptions() throws IOException {
        Map options = new HashMap(ObjectUtils.asMap("resource_type", "raw"));

        uploader.uploadLarge(file, options);

        assertEquals(ObjectUtils.asMap("resource_type", "raw"), options);
        assertEquals(file.getName(), sentOptions.get(0).get("filename"));
    }

    @Test
    public void uploadLargeAcceptsUnmodifiableOptionsForPath() throws IOException {
        Map options = Collections.unmodifiableMap(ObjectUtils.asMap("resource_type", "raw"));

        uploader.uploadLarge(file.getAbsolutePath(), options);

        assertEquals(1, sentOptions.size());
        assertEquals(file.getName(), sentOptions.get(0).get("filename"));
    }

    @Test
    public void spriteAndMultiAcceptUnmodifiableOptions() throws IOException {
        Map options = Collections.unmodifiableMap(ObjectUtils.asMap("transformation", "w_100"));
        String[] urls = {"https://example.com/sample.jpg"};

        uploader.generateSprite("sprite_tag", options);
        uploader.generateSprite(urls, options);
        uploader.multi("multi_tag", options);
        uploader.multi(urls, options);

        assertEquals(4, sentOptions.size());
        assertEquals("sprite_tag", sentOptions.get(0).get("tag"));
        assertArrayEquals(urls, (String[]) sentOptions.get(1).get("urls"));
        assertEquals("multi_tag", sentOptions.get(2).get("tag"));
        assertArrayEquals(urls, (String[]) sentOptions.get(3).get("urls"));
    }

    @Test
    public void spriteAndMultiDoNotModifyCallerOptions() throws IOException {
        Map options = new HashMap(ObjectUtils.asMap("transformation", "w_100"));
        String[] urls = {"https://example.com/sample.jpg"};

        uploader.generateSprite("sprite_tag", options);
        uploader.generateSprite(urls, options);
        uploader.multi("multi_tag", options);
        uploader.multi(urls, options);

        assertEquals(ObjectUtils.asMap("transformation", "w_100"), options);
    }

    @Test
    public void uploadTagParamsAcceptsUnmodifiableOptions() {
        Map options = Collections.unmodifiableMap(ObjectUtils.asMap(
                "resource_type", "image",
                "callback", "https://example.com/cloudinary_cors.html"));

        String params = uploader.uploadTagParams(options);

        assertTrue(params.contains("cloudinary_cors.html"));
    }

    @Test
    public void uploadTagParamsDoesNotModifyCallerOptions() {
        cloudinary.config.callback = "https://example.com/cloudinary_cors.html";
        Map options = new HashMap(ObjectUtils.asMap("resource_type", "image"));

        String params = uploader.uploadTagParams(options);

        assertTrue(params.contains("cloudinary_cors.html"));
        assertEquals(ObjectUtils.asMap("resource_type", "image"), options);
    }
}
