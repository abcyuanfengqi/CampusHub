package com.campushub.modules.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册请求参数
 * <p>
 * 服务端校验是最后一道防线：前端校验可以被绕过（curl/Postman 直接调接口），
 * 所以必填、长度、格式规则必须在后端再写一遍。
 * 注意：对象为 null 的可选字段（email/phone 传空串）不会被 @Pattern 判为非法，
 * 因此手机号正则显式允许空串。
 */
@Data
public class RegisterDTO {

    /** 用户名（学号）：必填，3~20 位，只允许字母/数字/下划线 */
    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_]{3,20}$", message = "用户名只能是 3~20 位字母、数字或下划线")
    private String username;

    /** 密码：必填，6~32 位 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 之间")
    private String password;

    /** 昵称：选填，最长 20 字 */
    @Size(max = 20, message = "昵称最长 20 个字符")
    private String nickname;

    /** 邮箱：选填，最长 64 位；@Email 会把 null / 空串视为合法（不填即不校验格式） */
    @Email(message = "邮箱格式不正确")
    @Size(max = 64, message = "邮箱最长 64 个字符")
    private String email;

    /** 手机号：选填，空串合法；填写则必须是 11 位大陆手机号 */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;
}
