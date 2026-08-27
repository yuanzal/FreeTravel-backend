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

## DR5HN 地理库（CSC）

Flyway `V8` 创建 `geo_csc_*` 参考表并扩展 `destination` 列。全量城市 **不要** 写进 Flyway，用离线脚本：

```bash
cd TravelBackend
npm install
npm run geo:import-dr5hn
```

仅下载数据 / 仅灌参考表 / 仅同步 destination 子集：

```bash
npm run geo:fetch-csc
npm run geo:import-ref
npm run geo:sync-dest
```

数据库连接默认对齐 `application-local.yml`（`127.0.0.1:3307`，库 `freetravel`）。可用环境变量 `MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_USER`、`MYSQL_PASSWORD`、`MYSQL_DATABASE` 覆盖。

数据来源：[dr5hn/countries-states-cities-database](https://github.com/dr5hn/countries-states-cities-database) · ODbL v1.0
