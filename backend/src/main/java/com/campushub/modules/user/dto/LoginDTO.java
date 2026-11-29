package com.campushub.modules.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 登录请求参数
 * <p>
 * 这里的 {@code @NotBlank} / {@code @Size} 只是"规则声明"，
 * 必须在 Controller 的方法参数上加 {@code @Valid} 才会真正触发校验，
 * 校验失败会抛 MethodArgumentNotValidException，由全局异常处理器转成 400。
 */
@Data
public class LoginDTO {

    /** 用户名：必填，长度 3~20（与前端注册规则保持一致） */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度需在 3~20 之间")
    private String username;

    /** 密码：必填，长度 6~32 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 之间")
    private String password;
}
