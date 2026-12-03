package ua.library.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Year;

public record Author(
        @NotBlank(message = "Код автора не може бути порожнім")
        @Pattern(regexp = "A-[0-9]+", message = "Код автора повинен мати формат A-число")
        String authorCode,
        @NotBlank(message = "Ім'я автора не може бути порожнім")
        @Size(max = 120, message = "Ім'я автора не може перевищувати 120 символів")
        String name,
        @Min(value = 1800, message = "Рік народження має бути не раніше 1800")
        int birthYear) implements Comparable<Author> {
    public Author {
        authorCode = authorCode == null ? null : authorCode.trim();
        name = name == null ? null : name.trim();
    }

    @JsonIgnore
    @AssertTrue(message = "Рік народження не може бути в майбутньому")
    public boolean isBirthYearNotFuture() {
        return birthYear <= Year.now().getValue();
    }

    @Override
    public int compareTo(Author other) {
        int byName = name.compareTo(other.name);
        if (byName != 0) return byName;
        int byYear = Integer.compare(birthYear, other.birthYear);
        return byYear != 0 ? byYear : authorCode.compareTo(other.authorCode);
    }
}
