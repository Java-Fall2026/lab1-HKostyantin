package ua.library.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

public final class DomainValidation {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(FACTORY::close));
    }

    private DomainValidation() {}

    public static Validator validator() {
        return VALIDATOR;
    }

    public static <T> T requireValid(T item) {
        var violations = VALIDATOR.validate(item);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException("Invalid domain data: " + violations.stream()
                    .map(v -> v.getPropertyPath().toString()).distinct().sorted().toList());
        }
        return item;
    }
}
