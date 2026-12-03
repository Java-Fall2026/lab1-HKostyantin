package ua.library.io;

import java.util.List;

public record LoadResult(int read, int added, List<RejectedRecord> rejected) {
    public LoadResult {
        rejected = List.copyOf(rejected);
    }

    public record Violation(String field, String message) {}

    public record RejectedRecord(int number, List<Violation> violations) {
        public RejectedRecord {
            violations = List.copyOf(violations);
        }

        public String description() {
            String prefix = number == 0 ? "Файл" : "Запис №" + number;
            return prefix + ": " + String.join("; ", violations.stream()
                    .map(v -> v.field() + " — " + v.message()).toList());
        }
    }
}
