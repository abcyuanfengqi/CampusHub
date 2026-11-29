package com.campushub.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置（分页必须）
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 单页最大条数：防止前端传 size=100000 把全表捞出来，拖垮数据库和响应时间。
     * 超过时 MyBatis-Plus 会按 100 条截断（不报错），前端仍能正常分页。
     */
    private static final long MAX_PAGE_SIZE = 100L;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(MAX_PAGE_SIZE);

        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
