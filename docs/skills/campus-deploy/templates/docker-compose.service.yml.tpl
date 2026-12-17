# docker-compose 服务块模板（campus-deploy Skill）
# 使用：把 {{service}} 替换为 backend / frontend 等，把占位符替换为项目真实值
# 约束：密钥一律通过环境变量注入，不写明文；依赖服务用 condition: service_healthy

  {{service}}:
    build: ./{{dir}}
    container_name: campushub-{{service}}
    restart: unless-stopped
    environment:
      SPRING_PROFILES_ACTIVE: prod
      DB_URL: jdbc:mysql://mysql:3306/campus_hub?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
      DB_USERNAME: ${DB_USERNAME}
      DB_PASSWORD: ${DB_PASSWORD:?请在 .env 中提供 DB_PASSWORD}
      REDIS_HOST: redis
      RABBITMQ_HOST: rabbitmq
      JWT_SECRET: ${JWT_SECRET:?请在 .env 中提供 JWT_SECRET}
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_started
      rabbitmq:
        condition: service_started
    ports:
      - "{{port}}:{{port}}"
    networks: [campushub-net]