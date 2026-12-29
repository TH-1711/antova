package vn.antova.common.web;

import java.util.List;

public record ErrorResponse(Body error) {

    public record Body(String code, String message, List<Detail> details) {}

    public record Detail(String field, String message) {}

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(new Body(code, message, List.of()));
    }

    public static ErrorResponse of(String code, String message, List<Detail> details) {
        return new ErrorResponse(new Body(code, message, details));
    }
}
