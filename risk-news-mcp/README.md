# MCP 独立进程模块

## 模块说明

`risk-news-mcp` 是舆情风险智能体平台的 MCP（Model Context Protocol）独立进程模块，提供基于 MCP 协议的工具服务。

## 架构设计

### 与主平台的关系

```
┌─────────────────────────────────────┐
│      主平台 (risk-news-agent)        │
│  - HTTP API Server (Port 8080)      │
│  - AgentScope Runtime               │
│  - Database Access (TiDB/MySQL)     │
│  - 内部数据 API: /internal/v1/data  │
└──────────────┬──────────────────────┘
               │ HTTP + Token 认证
               ▼
┌─────────────────────────────────────┐
│    MCP 进程 (risk-news-mcp)          │
│  - Streamable HTTP (Port 8081)      │
│  - MCP Server SDK                   │
│  - 无数据库连接                     │
│  - 通过 HTTP 调用主平台数据 API       │
└─────────────────────────────────────┘
```

### 核心特性

1. **独立进程**: 与主平台分离部署，独立端口（默认 8081）
2. **无数据库依赖**: 排除所有 DataSource 自动配置
3. **HTTP 客户端**: 通过受保护的 HTTP API 访问主平台数据
4. **MCP 协议**: 实现 Model Context Protocol 标准
5. **健康检查**: 通过 Actuator 提供健康检查端点

## 快速开始

### 构建项目

```bash
cd /media/kf4018/DATA1/舆情后端
mvn clean package -DskipTests
```

构建后会生成两个独立的 JAR 包：
- `risk-news-agent/target/micro-client-example.jar` - 主平台
- `risk-news-mcp/target/risk-news-mcp-1.0.0-mcp.jar` - MCP 进程

### 启动 MCP 进程

#### 方式一：直接运行 JAR

```bash
java -jar risk-news-mcp/target/risk-news-mcp-1.0.0-mcp.jar \
  --spring.profiles.active=dev \
  --server.port=8081
```

#### 方式二：使用启动脚本

```bash
# 创建启动脚本
cat > start_mcp.sh << 'EOF'
#!/bin/bash
set -e

APP_NAME="risk-news-mcp"
JAR_PATH="risk-news-mcp/target/${APP_NAME}-1.0.0-mcp.jar"
LOG_PATH="/media/kf4018/DATA1/舆情后端/logs/${APP_NAME}"
PROFILE="${1:-dev}"

# 创建日志目录
mkdir -p "$LOG_PATH"

# 启动应用
nohup java -Xms512m -Xmx2g \
  -jar "$JAR_PATH" \
  --spring.profiles.active="$PROFILE" \
  --server.port=8081 \
  --logging.file.path="$LOG_PATH" \
  > "$LOG_PATH/startup.log" 2>&1 &

echo "MCP 进程已启动，PID: $!"
echo "日志目录：$LOG_PATH"
EOF

chmod +x start_mcp.sh
./start_mcp.sh dev
```

### 配置说明

#### 本地开发配置（application-mcp.yml）

```yaml
server:
  port: 8081

mcp:
  http:
    token: your-mcp-http-token  # MCP HTTP 访问令牌
    allowed-origins:
      - http://localhost:3000
    request-timeout-seconds: 30
  
  platform-data:
    base-url: http://127.0.0.1:8080  # 主平台地址
    token: your-platform-data-token  # 平台数据 API 令牌
    timeout-seconds: 30
```

#### 生产环境配置（Nacos）

在 Nacos 配置中心创建 `risk-news-mcp.yaml`：

```yaml
mcp:
  http:
    token: ENC(AES加密后的令牌)
    allowed-origins:
      - https://your-domain.com
    request-timeout-seconds: 60
  
  platform-data:
    base-url: http://internal-lb:8080
    token: ENC(AES 加密后的令牌)
    timeout-seconds: 60
```

使用 Jasypt 加密：

```bash
java -cp jasypt-spring-boot-starter-3.0.5.jar \
  org.jasypt.intf.cli.JasyptPBEStringEncrypterCLI \
  password=<JASYPT_PASSWORD> \
  algorithm=PBEWithMD5AndDES \
  input="your-secret-token"
```

## API 端点

### 健康检查

```bash
GET http://localhost:8081/actuator/health
```

响应示例：

```json
{
  "status": "UP",
  "components": {
    "livenessState": {
      "status": "UP"
    },
    "readinessState": {
      "status": "UP"
    },
    "platformDataHealthIndicator": {
      "status": "UP"
    }
  }
}
```

### MCP 工具端点

| 端点 | 分类 | 能力 |
| --- | --- | --- |
| `POST /mcp/risk-common-mcp` | 风险通用（riskCommonMcp） | 百度千帆AI智能搜索（bd_search）、客户名模糊检索（lookup_customer_by_name） |
| `POST /mcp/public-opinion-analyzer` | 舆情分析（publicOpinionAnalyzer） | 关联图谱查询（query_rela_data）、客户舆情排查宽表（search_risk_profile_by_industry、query_cust_info_by_cust_no、query_cust_updown_relations）、舆情排查报表落库（news_save_data） |

> 脚手架自带的 customer-relations、business-fund-relations、risk-exposures 三个示例端点已下线，
> 源码备份于 `/tmp/cbow/scaffold-backup-20261019`（见该目录 BACKUP-NOTES.md）。

## 开发指南

### 添加新的 MCP 工具

1. 创建工具服务类：

```java
@Component
@RequiredArgsConstructor
public class RiskCommonMcpServer {

    public static final String SERVER_NAME = "risk-common-mcp";

    private final PlatformDataClient client;

    public List<McpServerFeatures.SyncToolSpecification> tools() {
        return List.of(bdSearch());
    }

    private McpServerFeatures.SyncToolSpecification bdSearch() {
        // 实现工具逻辑
    }
}
```

2. 在 `McpHttpConfiguration` 中配置 HTTP 端点（Server 类为 `@Component`，自动扫描即可）：

```java
@Bean(destroyMethod = "close")
public McpHttpEndpoint riskCommonHttp(
        RiskCommonMcpServer server, ObjectMapper mapper, McpHttpProperties properties) {
    return new McpHttpEndpoint(
            RiskCommonMcpServer.SERVER_NAME,
            RiskCommonMcpServer.INSTRUCTIONS,
            server.tools(),
            new JacksonMcpJsonMapper(mapper),
            Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
}
```

### 调用主平台数据 API

主平台暴露 `/internal/v1/data/**` 或约定路径的数据接口，例如：

```java
@PostMapping("/mcp/bdSearch/search")
public Map<String, Object> bdSearch(@RequestBody BdSearchRequest request) {
    // 实现百度千帆智能搜索透传逻辑
    return bdSearchService.search(request);
}
```

MCP 进程通过 `PlatformDataClient` 调用：

```java
Map<String, Object> result = client.bdSearch(body);
```

## 部署架构

### 容器化部署（Docker）

```dockerfile
# Dockerfile.mcp
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY risk-news-mcp/target/risk-news-mcp-1.0.0-mcp.jar app.jar

ENV SPRING_PROFILES_ACTIVE=prd
ENV SERVER_PORT=8081
ENV MCP_PLATFORM_DATA_BASE_URL=http://risk-news-agent:8080

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
```

### Kubernetes 部署

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: risk-news-mcp
spec:
  replicas: 2
  selector:
    matchLabels:
      app: risk-news-mcp
  template:
    metadata:
      labels:
        app: risk-news-mcp
    spec:
      containers:
      - name: mcp
        image: registry.example.com/risk-news-mcp:1.0.0
        ports:
        - containerPort: 8081
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "prd"
        - name: MCP_PLATFORM_DATA_BASE_URL
          value: "http://risk-news-agent:8080"
        - name: MCP_PLATFORM_DATA_TOKEN
          valueFrom:
            secretKeyRef:
              name: mcp-secrets
              key: platform-data-token
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8081
          initialDelaySeconds: 30
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8081
          initialDelaySeconds: 10
          periodSeconds: 5
---
apiVersion: v1
kind: Service
metadata:
  name: risk-news-mcp
spec:
  selector:
    app: risk-news-mcp
  ports:
  - port: 8081
    targetPort: 8081
  type: ClusterIP
```

## 监控与日志

### 指标收集

集成 Micrometer，支持 Prometheus：

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus
  metrics:
    export:
      prometheus:
        enabled: true
```

访问指标：`GET http://localhost:8081/actuator/prometheus`

### 日志配置

日志文件位置：`${user.dir}/logs/risk-news-mcp/mcp.log`

日志轮转配置：
- 单个文件最大：100MB
- 保留历史：30 天
- 输出格式：带时间戳、线程、级别、类名

## 安全加固

1. **Token 认证**: 所有请求必须携带 Bearer Token
2. **CORS 限制**: 只允许信任的源访问
3. **禁止重定向**: HTTP 客户端禁用重定向
4. **超时控制**: 配置合理的连接和读取超时
5. **最小权限**: MCP 进程不持有数据库凭据

## 故障排查

### 常见问题

#### 1. 启动失败：无法连接平台数据 API

检查事项：
- 主平台是否已启动且可访问
- `mcp.platform-data.base-url` 配置是否正确
- `mcp.platform-data.token` 是否配置且有效
- 网络防火墙规则

#### 2. 健康检查失败

查看日志：
```bash
tail -f logs/risk-news-mcp/mcp.log | grep "HealthIndicator"
```

#### 3. Token 认证失败

确认令牌一致性：
- 主平台的 `PLATFORM_DATA_API_TOKEN`
- MCP 进程的 `MCP_PLATFORM_DATA_TOKEN`
- 两者必须完全一致

## 版本历史

- **v1.0.0** (2026-10): 初始版本，基础框架和配置

## 联系方式

- 项目负责人：yf014
- 技术支持：开发团队
