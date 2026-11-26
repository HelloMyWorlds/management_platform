# management_platform

- [frontend](frontend) 使用 Vue 3、Vite 和 JavaScript。
- [backend](backend) 使用 Java 21、Maven、Spring Boot 2.7.18 和 Spring MVC。

## 启动后端

需要 JDK 21 和 Maven。从项目总目录执行。若本机 JDK 21 的安装路径不同，调整第一行路径。

```sh
export JAVA_HOME=/Users/lihui/plugs/jdk/jdk-21/Contents/Home
cd backend
mvn clean verify
"$JAVA_HOME/bin/java" -jar target/management-platform-backend.jar
```

后端监听 `127.0.0.1:21126`。启动时请将业务 JAR 与 `jars/` 保持在同一目录。初始工程可独立运行，无需数据库或 Redis。

## 启动和构建前端

需要 Node.js 22.18 或更高的 22.x 版本，或 Node.js 24.12 及以上。在另一个终端从项目总目录执行。

```sh
cd frontend
npm ci
npm run dev
```

浏览器打开 [前端首页](http://127.0.0.1:11126)。在前端目录执行 `npm run build`，构建产物位于 `frontend/dist/`。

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
