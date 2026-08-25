# FreeTravel travel-app

模块化单体后端（见 `docs/单体架构设计`）。

## 本机启动（推荐：本机 MySQL，不需要 Docker / WSL）

1. 确保本机 MySQL 已启动（Windows 服务即可）
2. 建库（Navicat / 命令行都行）：

```sql
CREATE DATABASE IF NOT EXISTS freetravel DEFAULT CHARACTER SET utf8mb4;
```

3. 把 `src/main/resources/application-local.yml` 里的 `spring.datasource.password` 改成**你本机 root 密码**
4. IDEA 运行 `TravelApplication`，Active profiles 填 `local`  
   （Flyway 会在启动时自动建表 + 种子数据）

- API 前缀：`/api/v1/**`
- Swagger：http://localhost:8080/swagger-ui.html
- 健康检查：http://localhost:8080/actuator/health

## 可选：用 Docker 起 MySQL

没有本机 MySQL 时才需要。有本机库就忽略 `docker-compose.yml`。

LLM / Maps Key 用环境变量，勿提交 Git。
