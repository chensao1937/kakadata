# KakaData

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-brightgreen.svg)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-blue.svg)](https://www.mysql.com/)
[![Redis](https://img.shields.io/badge/Redis-7-red.svg)](https://redis.io/)

[KakaData（中文）](./README.md)

A **virtual goods (digital card) auto-delivery storefront** built with Spring Boot and Vue 3. It is designed for selling digital products such as prepaid cards, game keys, membership codes and software licenses: buyers place orders and pay online, the system delivers card secrets automatically or manually, and notifies the result by email.

> This repository is a baseline version intended for learning and technical exchange. Before using it for real transactions, complete the [Security Notes](#security-notes) and evaluate your own compliance and risk-control requirements.

---

## Table of Contents

- [Features](#features)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Prerequisites](#prerequisites)
- [Quick Start](#quick-start)
- [Configuration](#configuration)
- [Email (Resend / SMTP)](#email-resend--smtp)
- [Payment Channels](#payment-channels)
- [Default Accounts](#default-accounts)
- [Security Notes](#security-notes)
- [Performance](#performance)
- [Project Structure](#project-structure)
- [Contributing](#contributing)
- [License](#license)

---

## Features

**Buyer side**

- Browse products and categories; automatic and manual card-secret delivery modes
- Register / login / password reset with email verification codes; guest checkout and order lookup
- Online payments via WeChat Pay, Alipay and PayPal, plus an offline payment confirmation flow
- Coupon discounts, platform coins and coin redemption codes
- Personal profile, merchant applications and after-sale tickets

**Admin side**

- Dashboard overview; management of products, categories, card secrets, orders and after-sale tickets
- Merchant onboarding review, member management and statistics, withdrawal review, commission records
- Payment channel configuration, announcements, notification templates and system settings
- Coin redemption codes and coupons
- Operation logs and login logs for auditing

**Platform capabilities**

- **Bilingual UI**: switch between Chinese and English with one click; the choice persists in the browser
- **Email gateway**: prefers the [Resend](https://resend.com/) HTTP API and falls back to SMTP when no API key is set
- **Security**: JWT auth, token-version invalidation, BCrypt password hashing, AES-GCM encryption for sensitive fields, slider CAPTCHA on login, rate limiting and a CORS allowlist
- **Reliability**: mail outbox retry, idempotent payment callbacks and automatic closing of unpaid orders

---

## Tech Stack

| Layer | Technologies |
| --- | --- |
| Frontend | Vue 3, Vite 6, Element Plus, Pinia, vue-i18n, Axios |
| Backend | Java 17, Spring Boot 3.5, Spring JDBC, MyBatis-Flex 1.10, Spring Data Redis, JJWT 0.12 |
| Storage | MySQL 8 (utf8mb4), Redis 7 |
| Email | Resend API (preferred) / SMTP (fallback) |
| Build | Maven (backend), npm / Node.js (frontend) |

---

## Architecture

```
Browser (Vue 3 + Element Plus)
        │  HTTP / JSON, Bearer Token
        ▼
Spring Boot backend (context-path: /api)
        ├── Controller: auth, validation, rate limiting
        ├── Service:    trading / order / payment / card / settlement domains
        └── Infra:      MySQL (MyBatis-Flex), Redis, mail gateway, local file storage
```

- Frontend and backend are decoupled. In development, Vite proxies `/api` to `http://127.0.0.1:8080`; in production, put Nginx in front as a reverse proxy.
- Sensitive data (e.g. ID card numbers) is stored with AES-GCM encryption; keys come from environment variables and never land in the repository.
- All passwords, keys and external URLs are injected via environment variables; the repository contains no real credentials.

---

## Prerequisites

| Software | Version |
| --- | --- |
| JDK | 17 or newer |
| Maven | 3.8+ |
| Node.js | 18+ (20 LTS recommended) |
| MySQL | 8.0+ |
| Redis | 7.x |

---

## Quick Start

### 1. Initialize the database

```bash
# Create the database (utf8mb4)
mysql -uroot -p -e "CREATE DATABASE kaka_data DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# Create tables and load initial dictionary data
mysql -uroot -p kaka_data < kaka-backend/src/main/resources/db/kaka_data.sql

# Optional: load demo data (test products, orders, accounts — local testing only)
mysql -uroot -p kaka_data < kaka-backend/src/main/resources/db/test_data.sql
```

The `upgrade_*.sql` files in `db/` are incremental migration scripts for older versions and only need to be run when upgrading an existing database.

### 2. Start the backend

At minimum, configure the database, Redis and JWT secret before starting:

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

The backend listens on port `8080` with the `/api` prefix. A log line `Started KakaApplication` indicates a successful start. If `KAKA_ADMIN_PASSWORD` is not set on first launch, admin creation is skipped — see [Default Accounts](#default-accounts).

### 3. Start the frontend

```bash
cd kaka-frontend
npm install
npm run dev
```

Open <http://127.0.0.1:5173> in your browser. In development, `/api` requests are proxied to the backend automatically.

### 4. Production build

```bash
# Frontend static assets are written to kaka-frontend/dist
npm --prefix kaka-frontend run build

# Backend executable jar
mvn -f kaka-backend/pom.xml clean package -DskipTests
```

Deploy `dist/` to Nginx and reverse-proxy `/api` to the backend service.

---

## Configuration

All options are defined in `kaka-backend/src/main/resources/application.yml` and can be overridden by environment variables. Items marked **required** must be set in production.

### Core configuration

| Variable | Description | Default |
| --- | --- | --- |
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://127.0.0.1:3306/kaka_data?...` |
| `DB_USERNAME` | Database username (required) | empty |
| `DB_PASSWORD` | Database password (required) | empty |
| `REDIS_HOST` | Redis host | `127.0.0.1` |
| `REDIS_PORT` | Redis port | `6379` |
| `REDIS_DATABASE` | Redis database index | `0` |
| `REDIS_PASSWORD` | Redis password | empty |
| `JWT_SECRET` | JWT signing secret, **at least 32 random bytes (required)** | empty |
| `JWT_ACCESS_TOKEN_MINUTES` | Access token lifetime (minutes) | `720` |
| `KAKA_ADMIN_PASSWORD` | Password for the admin created on first launch | empty (skip creation) |
| `KAKA_AES_KEY` | Sensitive-field encryption key, 16/24/32 bytes (required in production) | empty |
| `KAKA_AES_LEGACY_KEY` | Legacy key for migrating old encrypted data | empty |

### Site, payment and security

| Variable | Description | Default |
| --- | --- | --- |
| `SITE_BASE_URL` | Frontend URL used for payment-confirmation links in emails | `http://127.0.0.1:5173` |
| `PAY_NOTIFY_BASE_URL` | Prefix for online payment callback URLs | `http://127.0.0.1:8080/api` |
| `CORS_ALLOWED_ORIGINS` | CORS allowlist, comma separated; empty disables CORS | empty |
| `CORS_ALLOW_CREDENTIALS` | Allow credentials in cross-origin requests | `false` |
| `LOG_LEVEL` | Backend log level; use `info` in production | `debug` |
| `MYBATIS_LOG_IMPL` | SQL logging implementation; keep `NoLoggingImpl` in production | `NoLoggingImpl` |
| `MAX_FILE_SIZE` | Max size per uploaded file | `600KB` |
| `MAX_REQUEST_SIZE` | Max total request size | `2MB` |
| `APP_NAME` | Application name in email subjects | `KakaData` |

Generate secrets with:

```bash
# JWT_SECRET (Base64 of 48 random bytes)
openssl rand -base64 48

# KAKA_AES_KEY (32 bytes, take the first 32 chars of Base64)
openssl rand -base64 32 | cut -c1-32
```

---

## Email (Resend / SMTP)

A unified mail gateway is used: when `RESEND_API_KEY` is set, emails go through the Resend HTTP API; otherwise it falls back to SMTP. Verification-code and order-notification emails share this gateway.

| Variable | Description | Default |
| --- | --- | --- |
| `RESEND_API_KEY` | Resend API key; when set, the API is preferred | empty (use SMTP) |
| `RESEND_BASE_URL` | Resend API base URL | `https://api.resend.com` |
| `MAIL_FROM` | Sender address; must be a verified domain on Resend | `noreply@mail.qanvor.com` |
| `MAIL_ORDER_NOTIFICATION_ENABLED` | Master switch for order emails (placed / paid / delivered / reminder) | `true` |
| `MAIL_HOST` | SMTP host (fallback channel) | `smtp.resend.com` |
| `MAIL_PORT` | SMTP port | `465` |
| `MAIL_USERNAME` | SMTP username | `resend` |
| `MAIL_PASSWORD` | SMTP password / app password | empty |

> Sender precedence: `MAIL_FROM` → `spring.mail.properties.from` → `MAIL_USERNAME`.
> To disable all order notification emails, set `MAIL_ORDER_NOTIFICATION_ENABLED=false` (verification-code emails are unaffected).

---

## Payment Channels

**WeChat Pay, Alipay and PayPal** are supported. The admin "Payment Channels" page maintains each channel's gateway URL, App ID, merchant number and AppKey, so you can switch to a real gateway without changing code. When no gateway URL is configured or it points to `/api/pay/mock`, a local test gateway is used for development.

- The callback URL is built from `PAY_NOTIFY_BASE_URL`; in production set it to your public `https://<domain>/api`.
- Callbacks are de-duplicated with Redis to prevent double crediting; orders whose callback amount differs from the payable amount are flagged as abnormal.

---

## Default Accounts

- **Admin**: on first launch, the backend creates the `admin` account using `KAKA_ADMIN_PASSWORD`. If the variable is unset, no default weak-password account is created and you must seed an admin manually.
- **Demo data**: `test_data.sql` contains test accounts such as merchant `merchant01` and buyer `buyer01`, all with password `Test@123456` (the demo admin password is `admin123`). **Local testing only — never use these in production.**

---

## Security Notes

Confirm the following before going live:

1. Set strong `JWT_SECRET` and `KAKA_AES_KEY` values and store them safely; never use the sample values.
2. Set `KAKA_ADMIN_PASSWORD` to create the admin, and change the password immediately after first login.
3. Remove or replace all demo data; demo account passwords are publicly known.
4. Set `LOG_LEVEL` to `info` or higher to avoid debug output in production.
5. Change `SITE_BASE_URL` and `PAY_NOTIFY_BASE_URL` to real domains and restrict `CORS_ALLOWED_ORIGINS` to trusted origins.
6. Sensitive fields rely on AES encryption; configure `KAKA_AES_LEGACY_KEY` when migrating an old database. A lost key makes encrypted data unrecoverable.
7. Back up and restrict the `uploads/` and private package directory `private-packages/`; digital product archives are not served statically.

Built-in mechanisms include JWT auth with token-version invalidation, BCrypt password hashing, a slider CAPTCHA on login, API rate limiting, email verification that prevents account enumeration, PII-masked logging and a CORS allowlist.

---

## Performance

The repository includes a performance report ([`PERFORMANCE_REPORT.md`](./PERFORMANCE_REPORT.md)) covering config-read caching, SQL aggregation and indexing, and frontend on-demand loading and chunking, with before/after measurements (the public config endpoint's average latency dropped by about 78% and the frontend entry bundle shrank from ~1.29 MB to ~74 KB).

---

## Project Structure

```
KakaData/
├── kaka-backend/                       # Spring Boot backend
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/qanvor/kaka/
│       │   ├── common/                 # utilities, exceptions, initializer
│       │   ├── config/                 # web / mail gateway configuration
│       │   ├── security/               # JWT, rate limiting
│       │   └── modules/                # business modules
│       │       ├── auth/ shop/ product/ card/ order/
│       │       ├── payment/ channel/ settle/ coin/ marketing/
│       │       └── aftersale/ consent/ template/ system/
│       └── resources/
│           ├── application.yml
│           ├── db/                     # schema, demo data and migrations
│           └── mapper/
└── kaka-frontend/                      # Vue 3 frontend
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── views/                      # pages (buyer / admin)
        ├── layouts/ components/ router/ store/
        ├── i18n/                       # bilingual messages and switcher
        └── utils/ styles/
```

---

## Contributing

Issues and pull requests are welcome:

1. Fork this repository
2. Create a branch off `master`, e.g. `feat/xxx` or `fix/xxx`
3. Commit your changes with clear messages
4. Push to your fork and open a pull request

Before submitting, make sure both `mvn -f kaka-backend/pom.xml clean package -DskipTests` and `npm --prefix kaka-frontend run build` pass, and that no plaintext secrets or real personal data are introduced.

---

## License

This repository does not yet include a license file. Before an official open-source release, choose a license appropriate for your goals (e.g. MIT, Apache-2.0, GPL-3.0) and add the corresponding `LICENSE` file at the repository root. Until a license is specified, use of this project is subject to the repository owner's terms.
