package ua.library.io;

import jakarta.validation.Validator;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.library.io.LoadResult.RejectedRecord;
import ua.library.io.LoadResult.Violation;
import ua.library.repository.DuplicateIdentityException;
import ua.library.repository.GenericRepository;

public class DataLoader {
    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);
    private final Validator validator;

    public DataLoader(Validator validator) {
        this.validator = validator;
    }

    public <T> LoadResult load(Path file, FileStorage<T> storage, GenericRepository<T> repository) {
        List<RejectedRecord> rejected = new ArrayList<>();
        int read = 0;
        int added = 0;
        try {
            var entries = storage.loadEntries(file);
            read = entries.size();
            for (var entry : entries) {
                List<Violation> violations;
                if (entry.error() != null) {
                    violations = List.of(new Violation(entry.field(), entry.error()));
                } else {
                    violations = validator.validate(entry.item()).stream()
                            .map(v -> new Violation(v.getPropertyPath().toString(), v.getMessage()))
                            .sorted(Comparator.comparing(Violation::field).thenComparing(Violation::message))
                            .toList();
                    if (violations.isEmpty()) {
                        try {
                            repository.add(entry.item());
                            added++;
                            continue;
                        } catch (DuplicateIdentityException e) {
                            violations = List.of(new Violation("identity", e.getMessage()));
                        }
                    }
                }
                RejectedRecord record = new RejectedRecord(entry.number(), violations);
                rejected.add(record);
                log.warn("{}: rejected record {}: {}", file, record.number(), record.violations());
            }
        } catch (IOException | IllegalArgumentException e) {
            rejected.add(new RejectedRecord(0, List.of(new Violation("file", e.getMessage()))));
            log.error("Cannot read {}: {}", file, e.getMessage());
        }
        log.info("{}: read={}, added={}, rejected={}", file, read, added, rejected.size());
        return new LoadResult(read, added, rejected);
    }
}
