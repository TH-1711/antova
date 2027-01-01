package vn.antova.company.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Giá cao nhất không được thấp hơn giá thấp nhất. Lỗi gắn vào ô maxPrice. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PriceRange.Validator.class)
public @interface PriceRange {

    String message() default "Giá cao nhất phải lớn hơn hoặc bằng giá thấp nhất.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<PriceRange, TasteProfileData> {

        @Override
        public boolean isValid(TasteProfileData data, ConstraintValidatorContext context) {
            var min = data.minPrice();
            var max = data.maxPrice();
            if (min == null || max == null || min.compareTo(max) <= 0) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("maxPrice")
                    .addConstraintViolation();
            return false;
        }
    }
}
