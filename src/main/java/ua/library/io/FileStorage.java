package ua.library.io;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class FileStorage<T> {
    private final Class<T> type;
    private final ObjectMapper json = configure(new ObjectMapper());
    private final ObjectMapper yaml = configure(new ObjectMapper(new YAMLFactory()));

    public FileStorage(Class<T> type) {
        this.type = Objects.requireNonNull(type);
    }

    private static ObjectMapper configure(ObjectMapper mapper) {
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        mapper.enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
        return mapper;
    }

    private ObjectMapper mapper(Path file) {
        return switch (DataFormat.fromPath(file)) {
            case JSON -> json;
            case YAML -> yaml;
        };
    }

    public List<T> load(Path file) throws IOException {
        List<T> items = new ArrayList<>();
        for (Entry<T> entry : loadEntries(file)) {
            if (entry.error() != null) {
                throw new IOException("Record " + entry.number() + ": " + entry.error());
            }
            items.add(entry.item());
        }
        return List.copyOf(items);
    }

    List<Entry<T>> loadEntries(Path file) throws IOException {
        ObjectMapper mapper = mapper(file);
        JsonNode root = mapper.readTree(file.toFile());
        if (root == null || !root.isArray()) {
            throw new IOException("Expected an array of records: " + file);
        }
        List<Entry<T>> entries = new ArrayList<>();
        int number = 0;
        for (JsonNode node : root) {
            number++;
            if (!node.isObject()) {
                entries.add(new Entry<>(number, null, "<record>", "Expected an object"));
                continue;
            }
            try {
                entries.add(new Entry<>(number, mapper.treeToValue(node, type), null, null));
            } catch (JsonProcessingException e) {
                String field = "<record>";
                if (e instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()) {
                    field = String.join(".", mapping.getPath().stream()
                            .map(ref -> ref.getFieldName() == null ? "[" + ref.getIndex() + "]" : ref.getFieldName())
                            .toList());
                }
                entries.add(new Entry<>(number, null, field, e.getOriginalMessage()));
            } catch (IllegalArgumentException e) {
                entries.add(new Entry<>(number, null, "<record>", e.getMessage()));
            }
        }
        return entries;
    }

    public void save(Path file, List<T> items) throws IOException {
        ObjectMapper mapper = mapper(file);
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), items);
    }

    record Entry<T>(int number, T item, String field, String error) {}
}
