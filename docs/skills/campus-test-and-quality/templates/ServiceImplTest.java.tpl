package com.campushub;

import com.campushub.common.exception.BusinessException;
import com.campushub.modules.{{module}}.entity.{{Entity}};
import com.campushub.modules.{{module}}.mapper.{{Entity}}Mapper;
import com.campushub.modules.{{module}}.service.impl.{{Entity}}ServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {{Entity}} 模块单元测试模板
 * 规范：英文方法名 + @DisplayName 中文说明；纯 Mockito，不连真实数据库
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class {{Entity}}ServiceImplTest {

    @Mock {{Entity}}Mapper mapper;

    private {{Entity}}ServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new {{Entity}}ServiceImpl(mapper);
        UserContext.set(1L, "tester", "STUDENT");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    @DisplayName("正常场景：返回结果符合预期")
    void normalCaseReturnsExpected() {
        {{Entity}} e = new {{Entity}}();
        e.setId(1L);
        when(mapper.selectById(1L)).thenReturn(e);
        assertNotNull(service.get(1L));
    }

    @Test
    @DisplayName("异常场景：越权/非法状态抛出业务异常")
    void invalidCaseThrowsBusinessException() {
        when(mapper.selectById(1L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.get(1L));
    }
}