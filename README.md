# 外卖交易底座 sky-take-out

一个基于 Spring Boot 的外卖平台后端，在经典「外卖交易底座」课程项目基础上做了较大改造：
补齐了高并发营销能力（秒杀 / 优惠券 / 签到积分）、多级缓存、集群会话与消息广播，
并在架构稳定性上做了收口（分布式锁、接口限流、索引与深分页优化）。

## 技术栈

| 分类 | 选型 |
|---|---|
| 框架 | Spring Boot 2.7.3 · Spring MVC · **MyBatis-Plus 3.5.3.1** |
| 存储 | MySQL 8.0 · Redis 5.0（Stream / HyperLogLog / BitMap / GEO / Pub-Sub） · 本地磁盘存图 |
| 中间件 | **Redisson**（分布式锁） · Spring WebSocket（商家端实时提醒） |
| 其他 | JWT 会话托管 · AOP（幂等 / 限流） · PageHelper · Knife4j · POI（报表导出） |

> Redis 必须 **5.0+**：秒杀下单走的是 `XADD` 投递的 Redis Stream，5.0 才引入。

## 功能概览

**管理端**：员工 / 分类 / 菜品 / 套餐管理、订单处理（接单 / 拒单 / 派送 / 完成）、
数据看板（营业额、订单、用户、**UV/PV**）、优惠券 / 秒杀活动 / 订单评价管理、报表导出。

**用户端**：微信登录、菜品浏览与购物车、下单与支付、**限时秒杀**、优惠券领取、
订单评价晒单、**每日签到与积分兑换**、菜品点赞与排行榜、历史订单。

## 快速开始

### 方式一：本地跑（改造时用的方式）

1. 起 MySQL 与 Redis：
   - MySQL 建库 `sky_take_out`，按文件名顺序执行 `docs/sql/` 下的脚本（都是幂等脚本，可重复执行）
   - Redis 需要 5.0+，本项目按 `password=change_me_db_password、database=10` 连（见 `application.yml` 默认值）
2. 改配置（可选）：默认值已能跑本地环境；要接真实第三方时
   `cp sky-server/src/main/resources/application-dev.yml.example application-dev.yml` 再填
3. 启动：`mvn -q -DskipTests install` 后运行 `sky-server` 的 `SkyApplication`
   （或直接用 IDEA 跑），默认端口 8080

> ⚠️ 本机环境里如果存在 `SERVER_PORT` 环境变量，会覆盖默认端口；要固定端口就显式传
> `--server.port=8080`。

### 方式二：Docker 一键起（推荐用于验收 / 演示）

```bash
cp .env.example .env          # 改掉里面的两个 JWT 密钥（openssl rand -base64 32）
docker compose up -d          # 起 MySQL + Redis + 后端 + Nginx
docker compose ps             # 等 healthy
```

起来之后：

- 管理端前端：<http://localhost>（需要先把前端产物放进 `nginx/html/`，目录为空时只返回 404）
- 后端接口：<http://localhost:8080>
- MySQL / Redis：分别映射到宿主机 3306 / 6379

常用命令：

```bash
docker compose logs -f app    # 看后端日志
docker compose down           # 停掉（数据卷保留）
docker compose down -v        # 连数据卷一起删（会清空数据库！）
```

## 环境变量清单

生产环境（`SPRING_PROFILES_ACTIVE=prod`）从左列读取，`docker-compose.yml` 已代为注入；
本地开发可以直接用 `application-dev.yml.example` 里的默认值。

**必填** —— 不配会启动失败（这是故意的，避免出现「忘了改示例密钥」的生产事故）：

| 变量 | 说明 |
|---|---|
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DATABASE` / `MYSQL_USERNAME` / `MYSQL_PASSWORD` | 数据库连接 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接（`REDIS_DATABASE` 默认 0） |
| `SKY_JWT_ADMIN_SECRET` / `SKY_JWT_USER_SECRET` | JWT 签名密钥，**务必用随机长字符串** |

**可选** —— 不配也能启动，只是对应功能不可用：

| 变量 | 说明 |
|---|---|
| `OSS_ENDPOINT` / `OSS_ACCESS_KEY_ID` / `OSS_ACCESS_KEY_SECRET` / `OSS_BUCKET_NAME` | 阿里云 OSS（当前图片存本地磁盘，用不到） |
| `WECHAT_APPID` / `WECHAT_SECRET` / `WECHAT_MCHID` / `WECHAT_MCH_SERIAL_NO` / `WECHAT_API_V3_KEY` / `WECHAT_PRIVATE_KEY_PATH` / `WECHAT_PAY_CERT_PATH` / `WECHAT_NOTIFY_URL` / `WECHAT_REFUND_NOTIFY_URL` | 微信支付（当前走模拟支付） |
| `LOCAL_FILE_BASE_DIR` / `LOCAL_FILE_URL_PREFIX` | 图片存储目录与访问前缀 |
| `BAIDU_MAP_AK` | 百度地图（当前未接入） |

## 目录结构

```
sky-take-out
├── sky-common/          # 常量、工具类、通用异常、上下文、返回结果
├── sky-pojo/            # entity / DTO / VO
├── sky-server/          # 控制器、服务、Mapper、拦截器、切面、定时任务、WebSocket
│   └── src/main/resources/
│       ├── application.yml            # 公共配置（不含密钥）
│       ├── application-dev.yml        # 本地开发（已被 .gitignore 忽略）
│       ├── application-dev.yml.example# 上面那个的模板
│       ├── application-prod.yml       # 生产（全部走环境变量）
│       ├── lua/                       # 秒杀下单、令牌桶限流
│       └── mapper/                    # MyBatis XML
├── docs/sql/            # 建表与索引脚本（docker-compose 首启自动执行）
├── nginx/               # Nginx 配置与前端产物挂载目录
├── Dockerfile
└── docker-compose.yml
```

## ⚠️ 安全整改：已泄露的密钥必须轮换

**背景**：改造过程中发现 `application-dev.yml`（含数据库口令、OSS / 微信支付密钥）
**曾被以明文提交进仓库，且已推送到远端**——也就是说这些密钥都应视为已泄露。

代码侧已经做的：

- 本地开发配置移出版本控制（`git rm --cached`）并加进 `.gitignore`，只留下 `.example` 模板
- 生产配置 `application-prod.yml` 全部改为环境变量占位，且核心项不给默认值
- `.gitignore` 增加 `*.pem` / `*.p12` / `*.jks` / `apiclient_*`，避免证书再被误提交

**还需要你手动完成**（这两件事只能在控制台 / 你的终端做）：

### 1. 轮换密钥

- 阿里云 RAM：给该 AccessKey 换新，或直接禁用旧的那对
- 微信支付商户平台：重置 API v3 密钥，重新下载 API 证书

改完记得把新值填到 `.env`（或部署环境的环境变量）里，**不要**写回仓库中的文件。

### 2. 清理 Git 历史

只删当前文件是没用的——**历史提交里仍然能翻出旧密钥**。要彻底清除得重写历史：

```bash
# 方式一：git-filter-repo（推荐，需要单独安装）
git filter-repo --path sky-server/src/main/resources/application-dev.yml --invert-paths

# 方式二：BFG
java -jar bfg.jar --delete-files application-dev.yml

# 重写完必须强推，并通知所有协作者重新 clone（本地历史已经不一致）
git push --force --all
git push --force --tags
```

> ⚠️ 重写历史会影响所有协作者，务必先沟通再操作。
> 更稳妥的顺序是：**先轮换密钥**（让泄露的值失效），**再清理历史**。
