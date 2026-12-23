package com.suhash.ragguard.evaluation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Loads the bundled sample golden dataset from the classpath. */
@Component
public class GoldenDatasetLoader {

    private final ObjectMapper objectMapper;

    public GoldenDatasetLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<GoldenCase> loadBundled() {
        try (InputStream in = new ClassPathResource("golden-dataset.json").getInputStream()) {
            return objectMapper.readValue(in, new TypeReference<List<GoldenCase>>() {
            });
        } catch (IOException e) {
            throw new IllegalStateException("Bundled golden-dataset.json is missing or invalid", e);
        }
    }
}
