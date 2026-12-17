# KakaData

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-brightgreen.svg)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-blue.svg)](https://www.mysql.com/)
[![Redis](https://img.shields.io/badge/Redis-7-red.svg)](https://redis.io/)

[KakaData（English）](./Readme.en.md)

一个基于 Spring Boot + Vue 3 的**虚拟商品（发卡）自动发货销售系统**。适用于点卡、激活码、会员钥、软件授权等数字商品的在线售卖：买家自助下单与支付，系统自动或人工交付卡密，并通过邮件通知交付结果。

> 本仓库为学习与技术交流用途的基础版本。用于真实交易场景前，请务必完成本文「安全须知」中的配置，并自行评估合规与风控要求。

---

## 目录

- [功能特性](#功能特性)
- [技术栈](#技术栈)
- [系统架构](#系统架构)
- [环境要求](#环境要求)
- [快速开始](#快速开始)
- [配置说明](#配置说明)
- [邮件配置（Resend / SMTP）](#邮件配置resend--smtp)
- [支付通道](#支付通道)
- [默认账号](#默认账号)
- [安全须知](#安全须知)
- [性能测试](#性能测试)
- [目录结构](#目录结构)
- [参与贡献](#参与贡献)
- [许可证](#许可证)

---

## 功能特性

**买家端**

- 商城浏览商品、分类筛选，支持卡密自动交付与人工交付两种模式
- 注册 / 登录 / 忘记密码，邮箱验证码校验，支持游客下单与订单找回
- 微信 / 支付宝 / PayPal 在线支付，以及线下支付确认流程
- 优惠码抵扣、卡币（平台积分）支付与兑换码
- 个人中心、申请开店、售后工单

**管理端**

- 工作台数据概览，商品 / 分类 / 卡密 / 订单 / 售后工单管理
- 商户入驻审核、会员管理、会员统计、提现审核、佣金记录
- 支付通道配置、公告管理、通知模板、系统配置
- 卡币兑换码、优惠码管理
- 操作日志与登录日志审计

**平台能力**

- **中英文双语**：界面一键切换，选择持久化到浏览器本地
- **邮件网关**：优先使用 [Resend](https://resend.com/) HTTP API，未配置密钥时自动回退 SMTP
- **安全设计**：JWT 鉴权、令牌版本失效、BCrypt 密码哈希、AES-GCM 敏感字段加密、登录滑块验证码、接口频率限制、CORS 白名单
- **可靠性**：邮件 outbox 失败重试、支付回调幂等去重、未支付订单自动关闭

---

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 前端 | Vue 3、Vite 6、Element Plus、Pinia、vue-i18n、Axios |
| 后端 | Java 17、Spring Boot 3.5、Spring JDBC、MyBatis-Flex 1.10、Spring Data Redis、JJWT 0.12 |
| 存储 | MySQL 8（utf8mb4）、Redis 7 |
| 邮件 | Resend API（默认优先）/ SMTP（兼容回退） |
| 构建 | Maven（后端）、npm / Node.js（前端） |

---

## 系统架构

```
浏览器 (Vue 3 + Element Plus)
        │  HTTP / JSON，浏览器携带 Bearer Token
        ▼
Spring Boot 后端 (context-path: /api)
        ├── Controller 层：鉴权、参数校验、限流
        ├── Service 层：交易 / 订单 / 支付 / 卡密 / 结算 等领域逻辑
        └── 基础设施：MySQL（MyBatis-Flex）、Redis、邮件网关、本地文件存储
```

- 前后端分离，开发期由 Vite 代理 `/api` 到后端 `http://127.0.0.1:8080`；生产环境建议由 Nginx 统一反向代理。
- 敏感信息（如身份证号）以 AES-GCM 加密入库，密钥来自环境变量，不落地到仓库。
- 所有口令、密钥、外链地址均通过环境变量注入，仓库中不含任何真实凭据。

---

## 环境要求

| 软件 | 版本 |
| --- | --- |
| JDK | 17 及以上 |
| Maven | 3.8+ |
| Node.js | 18+（建议 20 LTS） |
| MySQL | 8.0+ |
| Redis | 7.x |

---

## 快速开始

### 1. 初始化数据库

```bash
# 创建数据库（字符集 utf8mb4）
mysql -uroot -p -e "CREATE DATABASE kaka_data DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# 建表 + 初始字典数据
mysql -uroot -p kaka_data < kaka-backend/src/main/resources/db/kaka_data.sql

# 可选：导入演示数据（含测试商品、订单、账号，仅限本地测试环境）
mysql -uroot -p kaka_data < kaka-backend/src/main/resources/db/test_data.sql
```

`db/` 目录下的 `upgrade_*.sql` 为历史版本的增量升级脚本，仅旧库升级时需要执行。

### 2. 启动后端

至少设置数据库、Redis 和 JWT 密钥后启动：

```bash
export DB_USERNAME=your_db_user
export DB_PASSWORD=your_db_password
export REDIS_PASSWORD=your_redis_password
export JWT_SECRET='replace-with-a-random-secret-at-least-32-bytes'
export KAKA_ADMIN_PASSWORD='your-admin-password'
export KAKA_AES_KEY='your-16-24-or-32-byte-key'

mvn -f kaka-backend/pom.xml clean package -DskipTests
java -jar kaka-backend/target/kaka-backend-1.1.0.jar
```

后端默认监听 `8080`，接口前缀为 `/api`。启动日志出现 `Started KakaApplication` 即表示成功。若首次启动未设置 `KAKA_ADMIN_PASSWORD`，会跳过管理员初始化，请见[默认账号](#默认账号)。

### 3. 启动前端

```bash
cd kaka-frontend
npm install
npm run dev
```

浏览器打开 <http://127.0.0.1:5173>。开发模式下 `/api` 请求会自动代理到后端。

### 4. 生产构建

```bash
# 前端静态产物输出到 kaka-frontend/dist
npm --prefix kaka-frontend run build

# 后端可执行 jar
mvn -f kaka-backend/pom.xml clean package -DskipTests
```

将 `dist/` 部署到 Nginx，并把 `/api` 反向代理到后端服务即可。

---

## 配置说明

所有可选项均定义在 `kaka-backend/src/main/resources/application.yml` 中，通过环境变量覆盖。生产环境**必须**设置标记为「必填」的项。

### 必填 / 核心配置

| 环境变量 | 说明 | 默认值 |
| --- | --- | --- |
| `DB_URL` | MySQL JDBC 连接串 | `jdbc:mysql://127.0.0.1:3306/kaka_data?...` |
| `DB_USERNAME` | 数据库用户名（必填） | 空 |
| `DB_PASSWORD` | 数据库密码（必填） | 空 |
| `REDIS_HOST` | Redis 地址 | `127.0.0.1` |
| `REDIS_PORT` | Redis 端口 | `6379` |
| `REDIS_DATABASE` | Redis 库编号 | `0` |
| `REDIS_PASSWORD` | Redis 密码 | 空 |
| `JWT_SECRET` | JWT 签名密钥，**至少 32 字节随机值（必填）** | 空 |
| `JWT_ACCESS_TOKEN_MINUTES` | 访问令牌有效期（分钟） | `720` |
| `KAKA_ADMIN_PASSWORD` | 首次启动创建的管理员密码 | 空（跳过创建） |
| `KAKA_AES_KEY` | 敏感字段加密密钥，长度 16/24/32 字节（生产必填） | 空 |
| `KAKA_AES_LEGACY_KEY` | 旧版加密数据兼容密钥，仅在迁移历史数据时需要 | 空 |

### 站点、支付与安全

| 环境变量 | 说明 | 默认值 |
| --- | --- | --- |
| `SITE_BASE_URL` | 邮件中支付确认链接使用的前端地址 | `http://127.0.0.1:5173` |
| `PAY_NOTIFY_BASE_URL` | 在线支付回调地址前缀 | `http://127.0.0.1:8080/api` |
| `CORS_ALLOWED_ORIGINS` | 允许跨域的来源白名单，逗号分隔，留空不启用 | 空 |
| `CORS_ALLOW_CREDENTIALS` | 跨域是否允许携带凭据 | `false` |
| `LOG_LEVEL` | 后端日志级别，生产建议 `info` | `debug` |
| `MYBATIS_LOG_IMPL` | SQL 日志实现，生产保持 `NoLoggingImpl` | `NoLoggingImpl` |
| `MAX_FILE_SIZE` | 单文件上传上限 | `600KB` |
| `MAX_REQUEST_SIZE` | 请求体总上限 | `2MB` |
| `APP_NAME` | 邮件主题中的应用名称 | `KakaData` |

生成安全密钥的示例：

```bash
# JWT_SECRET（48 字节随机值的 Base64）
openssl rand -base64 48

# KAKA_AES_KEY（32 字节，Base64 后取 32 字符）
openssl rand -base64 32 | cut -c1-32
```

---

## 邮件配置（Resend / SMTP）

系统采用统一邮件网关：设置 `RESEND_API_KEY` 后走 Resend HTTP API，否则回退到 SMTP。验证码邮件与订单通知邮件共用该网关。

| 环境变量 | 说明 | 默认值 |
| --- | --- | --- |
| `RESEND_API_KEY` | Resend API 密钥；设置后优先走 API | 空（走 SMTP） |
| `RESEND_BASE_URL` | Resend API 地址 | `https://api.resend.com` |
| `MAIL_FROM` | 发件地址；Resend 需为已验证域名 | `noreply@mail.qanvor.com` |
| `MAIL_ORDER_NOTIFICATION_ENABLED` | 订单通知邮件总开关（下单 / 支付确认 / 交付 / 催办） | `true` |
| `MAIL_HOST` | SMTP 主机（回退通道） | `smtp.resend.com` |
| `MAIL_PORT` | SMTP 端口 | `465` |
| `MAIL_USERNAME` | SMTP 用户名 | `resend` |
| `MAIL_PASSWORD` | SMTP 密码 / 授权码 | 空 |

> 发件地址优先级：`MAIL_FROM` → `spring.mail.properties.from` → `MAIL_USERNAME`。
> 关闭全部订单通知邮件：设置 `MAIL_ORDER_NOTIFICATION_ENABLED=false`（验证码邮件不受影响）。

---

## 支付通道

支持 **微信支付、支付宝、PayPal**。后台「支付通道」页面维护各通道的网关地址、App ID、商户号与 AppKey，无需修改代码即可切换真实网关。未配置网关地址或指向 `/api/pay/mock` 时使用本地测试网关，便于开发联调。

- 回调地址由 `PAY_NOTIFY_BASE_URL` 拼接生成，生产环境务必改为公开的 `https://域名/api`。
- 支付回调基于 Redis 做幂等去重，防止重复入账；回调金额与应付金额不一致的订单会标记为异常。

---

## 默认账号

- **管理员**：首次启动时由后端根据 `KAKA_ADMIN_PASSWORD` 自动创建账号 `admin`。未设置该变量则不会创建任何默认弱口令账号，需自行在数据库中初始化。
- **演示数据**：`test_data.sql` 内含商户 `merchant01`、买家 `buyer01` 等测试账号，统一口令为 `Test@123456`（其中 admin 演示口令为 `admin123`）。**仅限本地测试，切勿用于生产环境。**

---

## 安全须知

上线前请逐项确认：

1. 设置强度足够的 `JWT_SECRET`、`KAKA_AES_KEY`，并妥善保管；不要使用仓库示例值。
2. 设置 `KAKA_ADMIN_PASSWORD` 创建管理员，首次登录后立即修改密码。
3. 移除或覆盖所有演示数据；演示账号口令为公开值。
4. `LOG_LEVEL` 调整为 `info` 或以上，避免生产环境输出调试信息。
5. `SITE_BASE_URL`、`PAY_NOTIFY_BASE_URL` 改为真实域名，`CORS_ALLOWED_ORIGINS` 配置为可信来源。
6. 敏感字段依赖 AES 加密，迁移旧库时按需配置 `KAKA_AES_LEGACY_KEY`；密钥一旦丢失，加密数据将无法解密。
7. 上传目录 `uploads/` 与私有包目录 `private-packages/` 应纳入备份与访问控制；数字商品压缩包不对外提供静态访问。

系统内置的安全机制包括：JWT 鉴权与令牌版本失效、BCrypt 密码哈希、登录滑块验证码、接口频率限制、邮箱验证码防账号枚举、敏感信息脱敏日志、CORS 白名单。

---

## 性能测试

项目附带性能测评报告 [`PERFORMANCE_REPORT.md`](./PERFORMANCE_REPORT.md)，记录了配置读取缓存、SQL 聚合与索引、前端按需加载与分包等优化，以及优化前后的对比数据（公开配置接口平均耗时下降约 78%，前端入口包体由约 1.29 MB 降至约 74 KB）。

---

## 目录结构

```
KakaData/
├── kaka-backend/                       # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/qanvor/kaka/
│       │   ├── common/                 # 通用工具、异常、初始化器
│       │   ├── config/                 # Web / 邮件网关等配置
│       │   ├── security/               # JWT、限流
│       │   └── modules/                # 业务模块
│       │       ├── auth/ shop/ product/ card/ order/
│       │       ├── payment/ channel/ settle/ coin/ marketing/
│       │       └── aftersale/ consent/ template/ system/
│       └── resources/
│           ├── application.yml
│           ├── db/                     # 建表、演示数据与升级脚本
│           └── mapper/
└── kaka-frontend/                      # Vue 3 前端
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── views/                      # 页面（buyer / admin）
        ├── layouts/ components/ router/ store/
        ├── i18n/                       # 中英文词条与切换
        └── utils/ styles/
```

---

## 参与贡献

欢迎通过 Issue 与 Pull Request 参与改进：

1. Fork 本仓库
2. 基于 `master` 新建分支，如 `feat/xxx` 或 `fix/xxx`
3. 提交代码，保持提交信息清晰
4. 推送到你的 Fork 并创建 Pull Request

提交前请确保：`mvn -f kaka-backend/pom.xml clean package -DskipTests` 与 `npm --prefix kaka-frontend run build` 均能通过，且不引入任何明文密钥或真实个人信息。

---

## 许可证

本仓库尚未附带许可证文件。正式开源发布前，请根据项目定位选择合适的开源许可证（如 MIT、Apache-2.0、GPL-3.0），并在仓库根目录添加对应的 `LICENSE` 文件。在许可证明确之前，请按仓库所有者的要求使用本项目。
