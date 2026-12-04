package ua.library;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.library.io.AppProperties;
import ua.library.io.DataFormat;
import ua.library.io.DataLoader;
import ua.library.io.FileStorage;
import ua.library.model.Author;
import ua.library.model.Book;
import ua.library.model.Genre;
import ua.library.repository.domain.AuthorRepository;
import ua.library.repository.domain.BookRepository;
import ua.library.validation.ValidPublicationYear;

import static org.junit.jupiter.api.Assertions.*;

class LibraryLab6Test {
    @TempDir Path directory;
    private static ValidatorFactory factory;
    private static Validator validator;
    private final Author author = new Author("A-1", "Test Author", 1900);
    private final LocalDate date = LocalDate.of(2020, 11, 2);

    @BeforeAll
    static void startValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    private Book book(String isbn) {
        return new Book(isbn, "Test Book", author, Genre.FICTION, 2000, 20.0, date);
    }

    private <T> void assertViolation(T item, String field, Class<? extends java.lang.annotation.Annotation> annotation) {
        assertTrue(validator.validate(item).stream().anyMatch(v ->
                v.getPropertyPath().toString().equals(field)
                        && v.getConstraintDescriptor().getAnnotation().annotationType().equals(annotation)),
                () -> "Expected " + annotation.getSimpleName() + " on " + field + ": " + validator.validate(item));
    }

    @Test
    @DisplayName("JSON round trip preserves authors")
    void jsonRoundTrip() throws IOException {
        var storage = new FileStorage<>(Author.class);
        var items = List.of(author, new Author("A-2", "Другий автор", 1950));
        Path file = directory.resolve("authors.json");
        storage.save(file, items);
        assertEquals(items, storage.load(file));
    }

    @Test
    @DisplayName("YAML round trip preserves nested records and dates")
    void yamlRoundTrip() throws IOException {
        var storage = new FileStorage<>(Book.class);
        var items = List.of(book("ISBN-1"), book("ISBN-2"));
        Path file = directory.resolve("books.yaml");
        storage.save(file, items);
        assertEquals(items, storage.load(file));
    }

    @Test
    @DisplayName("Dates are written as ISO strings in JSON and YAML")
    void isoDate() throws IOException {
        var storage = new FileStorage<>(Book.class);
        for (String extension : List.of("json", "yml")) {
            Path file = directory.resolve("dates." + extension);
            storage.save(file, List.of(book("ISBN-1")));
            String content = Files.readString(file);
            assertTrue(content.contains("2020-11-02"));
            assertEquals(List.of(book("ISBN-1")), storage.load(file));
            if (extension.equals("json")) assertTrue(content.contains("\"2020-11-02\""));
        }
    }

    @Test
    @DisplayName("Unknown extensions are rejected for both operations")
    void unknownExtension() {
        Path file = directory.resolve("authors.txt");
        var storage = new FileStorage<>(Author.class);
        assertThrows(IllegalArgumentException.class, () -> storage.save(file, List.of(author)));
        assertThrows(IllegalArgumentException.class, () -> storage.load(file));
        assertEquals(DataFormat.YAML, DataFormat.fromPath(directory.resolve("test.YML")));
    }

    @Test
    @DisplayName("Standard author constraints identify their fields")
    void authorConstraints() {
        assertTrue(validator.validate(author).isEmpty());
        assertViolation(new Author("A-1", " ", 1900), "name", jakarta.validation.constraints.NotBlank.class);
        assertViolation(new Author("bad", "Name", 1900), "authorCode", jakarta.validation.constraints.Pattern.class);
        assertViolation(new Author("A-1", "x".repeat(121), 1900), "name", jakarta.validation.constraints.Size.class);
        assertViolation(new Author("A-1", "Name", 1799), "birthYear", jakarta.validation.constraints.Min.class);
        assertViolation(new Author("A-1", "Name", Year.now().getValue() + 1), "birthYearNotFuture", jakarta.validation.constraints.AssertTrue.class);
    }

    @Test
    @DisplayName("Standard book constraints and nested author validation")
    void bookConstraints() {
        assertTrue(validator.validate(book("ISBN-1")).isEmpty());
        assertViolation(book(" "), "isbn", jakarta.validation.constraints.NotBlank.class);
        assertViolation(new Book("B", " ", author, Genre.FICTION, 2000, 20, date), "title", jakarta.validation.constraints.NotBlank.class);
        assertViolation(new Book("B", "x".repeat(201), author, Genre.FICTION, 2000, 20, date), "title", jakarta.validation.constraints.Size.class);
        assertViolation(new Book("B", "Name", null, Genre.FICTION, 2000, 20, date), "author", jakarta.validation.constraints.NotNull.class);
        assertViolation(new Book("B", "Name", author, null, 2000, 20, date), "genre", jakarta.validation.constraints.NotNull.class);
        assertViolation(new Book("B", "Name", author, Genre.FICTION, 0, 20, date), "publishedYear", jakarta.validation.constraints.Positive.class);
        assertViolation(new Book("B", "Name", author, Genre.FICTION, 2000, -1, date), "price", jakarta.validation.constraints.PositiveOrZero.class);
        assertViolation(new Book("B", "Name", author, Genre.FICTION, 2000, 20, null), "cataloguedOn", jakarta.validation.constraints.NotNull.class);
        assertViolation(new Book("B", "Name", author, Genre.FICTION, 2000, 20, LocalDate.now().plusDays(1)), "cataloguedOn", jakarta.validation.constraints.PastOrPresent.class);
        assertViolation(new Book("B", "Name", author, Genre.FICTION, Year.now().getValue()+1, 20, date), "publishedYearNotFuture", jakarta.validation.constraints.AssertTrue.class);
        assertViolation(new Book("B", "Name", new Author("A-1", " ", 1900), Genre.FICTION, 2000, 20, date), "author.name", jakarta.validation.constraints.NotBlank.class);
    }

    @Test
    @DisplayName("Publication year must not precede the author's birth year")
    void customConstraint() {
        Book valid = new Book("B", "Title", author, Genre.FICTION, 1900, 20, date);
        assertTrue(validator.validate(valid).isEmpty());
        Book invalid = new Book("B", "Title", author, Genre.FICTION, 1899, 20, date);
        assertViolation(invalid, "publishedYear", ValidPublicationYear.class);
    }

    @Test
    @DisplayName("Loader retains every violation and continues with valid rows")
    void invalidRecords() throws IOException {
        var storage = new FileStorage<>(Author.class);
        Path file = directory.resolve("authors.json");
        Author invalid = new Author("bad", " ", 1700);
        Author last = new Author("A-2", "Second", 1950);
        storage.save(file, List.of(author, invalid, last));
        var repository = new AuthorRepository();
        var result = new DataLoader(validator).load(file, storage, repository);
        assertEquals(3, result.read());
        assertEquals(2, result.added());
        assertEquals(1, result.rejected().size());
        assertEquals(2, result.rejected().getFirst().number());
        assertEquals(3, result.rejected().getFirst().violations().size());
        assertEquals(List.of(author, last), repository.findAll());
    }

    @Test
    @DisplayName("Duplicate ISBN is rejected without losing valid books")
    void duplicate() throws IOException {
        var storage = new FileStorage<>(Book.class);
        Path file = directory.resolve("books.yaml");
        storage.save(file, List.of(book("B-1"), book("B-1"), book("B-2")));
        var repository = new BookRepository();
        var result = new DataLoader(validator).load(file, storage, repository);
        assertEquals(3, result.read());
        assertEquals(2, result.added());
        assertEquals(1, result.rejected().size());
        assertEquals(2, result.rejected().getFirst().number());
        assertEquals("identity", result.rejected().getFirst().violations().getFirst().field());
    }

    @Test
    @DisplayName("A syntactically broken file is reported without partial additions")
    void brokenFile() throws IOException {
        Path file = directory.resolve("broken.json");
        Files.writeString(file, "[{\"authorCode\":\"A-1\",\"name\":\"Test\",\"birthYear\":1900}, {");
        var repository = new AuthorRepository();
        var result = new DataLoader(validator).load(file, new FileStorage<>(Author.class), repository);
        assertEquals(0, result.read());
        assertEquals(0, result.added());
        assertEquals(0, repository.size());
        assertEquals(0, result.rejected().getFirst().number());
    }

    @Test
    @DisplayName("Missing file is reported and a subsequent file is loaded")
    void missingFile() throws IOException {
        var storage = new FileStorage<>(Author.class);
        var repository = new AuthorRepository();
        var loader = new DataLoader(validator);
        var result = loader.load(directory.resolve("absent.json"), storage, repository);
        assertEquals(0, result.read());
        assertEquals(0, result.added());
        assertEquals(1, result.rejected().size());
        assertEquals(0, result.rejected().getFirst().number());
        Path good = directory.resolve("good.json");
        storage.save(good, List.of(author));
        assertEquals(1, loader.load(good, storage, repository).added());
    }

    @Test
    @DisplayName("A mapping error in a single record does not stop loading")
    void mappingError() throws IOException {
        Path file = directory.resolve("types.json");
        Files.writeString(file, """
                [ {"authorCode":"A-1","name":"Test","birthYear":1900},
                  {"authorCode":"A-2","name":"Wrong","birthYear":"not a year"},
                  {"authorCode":"A-3","name":"Last","birthYear":1980} ]
                """);
        var repository = new AuthorRepository();
        var result = new DataLoader(validator).load(file, new FileStorage<>(Author.class), repository);
        assertEquals(3, result.read());
        assertEquals(2, result.added());
        assertEquals(1, result.rejected().size());
        assertEquals(2, result.rejected().getFirst().number());
        assertEquals("birthYear", result.rejected().getFirst().violations().getFirst().field());
    }

    @Test
    @DisplayName("Missing or blank configuration key is named in the exception")
    void missingKey() {
        Properties properties = new Properties();
        properties.setProperty("existing", directory.toString());
        properties.setProperty("blank", " ");
        var config = new AppProperties(properties);
        assertEquals(directory, config.path("existing"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> config.path("data.books"))
                .getMessage().contains("data.books"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> config.path("blank"))
                .getMessage().contains("blank"));
    }
}
