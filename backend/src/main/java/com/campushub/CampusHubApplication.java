package com.campushub;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * CampusHub 校园服务中心启动类
 *
 * @author campushub
 */
@SpringBootApplication  // Spring Boot 自动装配配置类和Bean
@MapperScan({"com.campushub.modules.**.mapper", "com.campushub.common.audit"})  // 扫描业务模块 Mapper 与公共审计 Mapper
@EnableScheduling   // 开启定时任务
@EnableAsync    // 开启异步
public class CampusHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusHubApplication.class, args);
        System.out.println("=============================================");
        System.out.println("  CampusHub 校园服务中心启动成功！");
        System.out.println("  接口文档: http://localhost:8080/api/swagger-ui.html");
        System.out.println("=============================================");
    }

}
