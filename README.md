# management_platform

- [frontend](frontend) 使用 Vue 3、Vite 和 JavaScript。
- [backend](backend) 使用 Java 21、Maven、Spring Boot 2.7.18、MyBatis-Plus、MySQL、Redis 和 Sa-Token。

## 启动后端

需要 JDK 21 和 Maven。默认使用 `local` 配置：内存数据库，登录态也放在内存里，不需要安装 MySQL 或 Redis。重启后账单和账号会回到示例数据。

装好 MySQL 和 Redis 后，可以用 `dev` 或 `pro`。MySQL 为 `localhost`、账号 `root`、密码 `root`，Redis 为 `localhost:6379`、无密码。库不存在时先执行：

```sh
mysql -uroot -proot -e "CREATE DATABASE IF NOT EXISTS management_platform DEFAULT CHARACTER SET utf8mb4;"
```

然后在启动命令后加上 `--spring.profiles.active=dev`。生产环境使用 `--spring.profiles.active=pro`。

从项目总目录执行。若本机 JDK 21 的安装路径不同，调整第一行路径。

```sh
export JAVA_HOME=/Users/lihui/plugs/jdk/jdk-21/Contents/Home
cd backend
mvn clean verify
"$JAVA_HOME/bin/java" -jar target/management-platform-backend.jar
```

后端监听 `127.0.0.1:21126`。启动时请将业务 JAR 与 `jars/` 保持在同一目录。Flyway 会建表并写入三个初始账号。使用 `local` 时，`ld`（领导）、`gly`（管理员）、`ptyh`（普通用户）的演示密码均为 `LocalDemo-2026`。

`dev` 和 `pro` 拒绝初始演示凭证。部署前，为需要启用的初始账号配置独立的 BCrypt 密码哈希，至少保留 `gly` 等一个可登录的管理员，并撤销旧演示账号会话。

升级已有 MySQL 库前，备份数据库及 Flyway 迁移记录。首次启动新版本时，Flyway 的 `V2__bill_actor_snapshots.sql` 给账单新增两个可空的姓名快照字段，`V4__user_enabled.sql` 给用户新增启用状态，既有账号默认启用。MySQL DDL 会隐式提交。应用回退时可保留新增字段，保留已记录的数据。回退后旧应用无法识别停用状态，应先限制已停用账号访问；如需回退数据库结构，从备份恢复并核对 Flyway 版本。

## 启动和构建前端

需要 Node.js 22.18 或更高的 22.x 版本，或 Node.js 24.12 及以上。在另一个终端从项目总目录执行。

```sh
cd frontend
npm ci
npm run dev
```

浏览器打开 [前端首页](http://127.0.0.1:11126)。Vite 开发模式可搭配后端 `local` 使用快速进入。设置 `VITE_LOCAL_DEMO=false` 可关闭。执行 `npm run build` 后，`frontend/dist/` 中的产物会排除快速入口和演示密码。

## 验证联调

保持两个服务运行。Vite 开发服务器会将 `/api` 请求代理到后端。

```sh
curl --fail-with-body http://127.0.0.1:21126/api/health
curl --fail-with-body http://127.0.0.1:11126/api/health
```

两条请求均应返回 HTTP 200 和以下 JSON。

```json
{"code":200,"message":"success","data":{"status":"UP"}}
```
