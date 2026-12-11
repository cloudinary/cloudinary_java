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

import static org.junit.Assert.assertEquals;

public class UploaderTest {

    private File file;
    private List<Map> sentOptions;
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
        uploader = new Uploader(new Cloudinary("cloudinary://a:b@test123?load_strategies=false&analytics=false"), strategy);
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
}
