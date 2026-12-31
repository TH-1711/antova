package vn.antova.account.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Có inviteCode thì vào công ty của mã và companyName bị bỏ qua, không có thì companyName là bắt buộc. */
@CompanyNameOrInviteCode
public record RegisterRequest(
        @NotBlank(message = "Nhập họ tên.") @Size(max = 100, message = "Họ tên tối đa 100 ký tự.") String fullName,
        @NotBlank(message = "Nhập email.") @Email(message = "Email chưa đúng định dạng.")
                @Size(max = 254, message = "Email quá dài.") String email,
        @NotNull(message = "Nhập mật khẩu.") @Size(min = 8, max = 72, message = "Mật khẩu từ 8 đến 72 ký tự.")
                String password,
        @Size(max = 200, message = "Tên công ty tối đa 200 ký tự.") String companyName,
        @Size(max = 64, message = "Mã mời không đúng.") String inviteCode) {}
