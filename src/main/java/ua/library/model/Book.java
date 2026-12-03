package ua.library.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.Year;
import ua.library.validation.ValidPublicationYear;

@ValidPublicationYear
public record Book(
        @NotBlank(message = "ISBN не може бути порожнім") String isbn,
        @NotBlank(message = "Назва книги не може бути порожньою")
        @Size(max = 200, message = "Назва книги не може перевищувати 200 символів") String title,
        @NotNull(message = "Автор обов'язковий") @Valid Author author,
        @NotNull(message = "Жанр обов'язковий") Genre genre,
        @Positive(message = "Рік видання повинен бути додатним") int publishedYear,
        @PositiveOrZero(message = "Ціна книги не може бути від'ємною") double price,
        @NotNull(message = "Дата внесення в каталог обов'язкова")
        @PastOrPresent(message = "Дата внесення в каталог не може бути в майбутньому")
        LocalDate cataloguedOn) implements Comparable<Book> {
    public Book {
        isbn = isbn == null ? null : isbn.trim();
        title = title == null ? null : title.trim();
        if (!Double.isFinite(price)) {
            throw new IllegalArgumentException("Book price must be finite");
        }
    }

    public Book(String isbn, String title, Author author, Genre genre, int publishedYear, double price) {
        this(isbn, title, author, genre, publishedYear, price, LocalDate.now());
    }

    public Book(String isbn, String title, Author author, Genre genre, int publishedYear) {
        this(isbn, title, author, genre, publishedYear, 0.0);
    }

    @JsonIgnore
    @AssertTrue(message = "Рік видання не може бути в майбутньому")
    public boolean isPublishedYearNotFuture() {
        return publishedYear <= Year.now().getValue();
    }

    @Override
    public int compareTo(Book other) {
        int cmp = Double.compare(price, other.price);
        if (cmp != 0) return cmp;
        cmp = title.compareTo(other.title);
        if (cmp != 0) return cmp;
        cmp = isbn.compareTo(other.isbn);
        if (cmp != 0) return cmp;
        cmp = author.compareTo(other.author);
        if (cmp != 0) return cmp;
        cmp = genre.compareTo(other.genre);
        if (cmp != 0) return cmp;
        cmp = Integer.compare(publishedYear, other.publishedYear);
        if (cmp != 0) return cmp;
        return cataloguedOn.compareTo(other.cataloguedOn);
    }
}
