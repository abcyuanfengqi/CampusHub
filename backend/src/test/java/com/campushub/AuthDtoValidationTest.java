package com.campushub;

import com.campushub.modules.user.dto.LoginDTO;
import com.campushub.modules.user.dto.RegisterDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 登录/注册参数校验单元测试
 * <p>
 * 不启动 Spring 容器，直接用 Jakarta Validator 校验 DTO，
 * 验证 Service 之前的"第一道闸门"是否按预期拦截。
 */
class AuthDtoValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private int violationCount(Object bean) {
        Set<ConstraintViolation<Object>> violations = validator.validate(bean);
        return violations.size();
    }

    @Test
    void 登录账号密码为空应校验失败() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("");
        dto.setPassword("");
        // 空串同时违反 @NotBlank 和 @Size(min)，两个字段共 4 条违规，说明两条规则都在生效
        assertEquals(4, violationCount(dto));
    }

    @Test
    void 登录密码过短应校验失败() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("student");
        dto.setPassword("123");
        assertEquals(1, violationCount(dto));
    }

    @Test
    void 合法登录参数应通过校验() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("admin");
        dto.setPassword("123456");
        assertEquals(0, violationCount(dto));
    }

    @Test
    void 合法注册参数应通过校验() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("S26051421");
        dto.setPassword("123456");
        dto.setNickname("杜锦超");
        dto.setEmail("abc@example.com");
        dto.setPhone("13812345678");
        assertEquals(0, violationCount(dto));
    }

    @Test
    void 注册选填项留空应视为合法() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("S26051421");
        dto.setPassword("123456");
        dto.setNickname("");
        dto.setEmail("");
        dto.setPhone("");
        assertEquals(0, violationCount(dto));
    }

    @Test
    void 注册密码过短应校验失败() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("S26051421");
        dto.setPassword("12345");
        assertEquals(1, violationCount(dto));
    }

    @Test
    void 注册手机号格式错误应校验失败() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("S26051421");
        dto.setPassword("123456");
        dto.setPhone("12345678901");
        assertEquals(1, violationCount(dto));
    }

    @Test
    void 注册用户名含中文应校验失败() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("张同学");
        dto.setPassword("123456");
        assertTrue(violationCount(dto) >= 1);
    }

    @Test
    void 注册邮箱格式错误应校验失败() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("S26051421");
        dto.setPassword("123456");
        dto.setEmail("not-an-email");
        assertEquals(1, violationCount(dto));
    }
}
