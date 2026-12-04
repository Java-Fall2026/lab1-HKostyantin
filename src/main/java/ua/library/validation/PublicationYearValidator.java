package ua.library.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.library.model.Book;

public class PublicationYearValidator implements ConstraintValidator<ValidPublicationYear, Book> {
    @Override
    public boolean isValid(Book book, ConstraintValidatorContext context) {
        if (book == null || book.author() == null || book.publishedYear() <= 0) return true;
        if (book.publishedYear() >= book.author().birthYear()) return true;
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("publishedYear").addConstraintViolation();
        return false;
    }
}
