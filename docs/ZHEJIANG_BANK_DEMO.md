# 浙江本地银行演示数据

脚本：`scripts/sql/seed_zhejiang_banks_demo.sql`。以总部在浙江的全国性股份制商业银行、城市商业银行和民营银行为范围，共 16 家。不包含农商行、农信社、村镇银行及外省银行在浙江的分行。

银行名称和类型为真实机构信息。全部业务关系、金额、授信、保函和资产质量分类为虚构，统一携带 `dataset=zhejiang-banks-demo-v1`、`is_simulated=true` 和 `business_data_is_simulated=true`。真实银行名称保持原名，元数据以 `name_is_real=true` 与虚拟主体区分。

| 银行全称 | 类型 | 总部城市 | 客户编码 | 官网 |
| --- | --- | --- | --- | --- |
| 浙商银行股份有限公司 | 全国性股份制商业银行 | 杭州 | `CZBANK` | [官网](https://www.czbank.com/cn/) |
| 杭州银行股份有限公司 | 城市商业银行 | 杭州 | `HANGZHOU_BANK` | [官网](https://www.hzbank.com.cn/) |
| 宁波银行股份有限公司 | 城市商业银行 | 宁波 | `NINGBO_BANK` | [官网](https://www.nbcb.com.cn/) |
| 温州银行股份有限公司 | 城市商业银行 | 温州 | `WENZHOU_BANK` | [官网](https://www.wzbank.cn/) |
| 嘉兴银行股份有限公司 | 城市商业银行 | 嘉兴 | `JIAXING_BANK` | [官网](https://www.bojx.com/) |
| 湖州银行股份有限公司 | 城市商业银行 | 湖州 | `HUZHOU_BANK` | [官网](http://www.hzccb.com/) |
| 绍兴银行股份有限公司 | 城市商业银行 | 绍兴 | `SHAOXING_BANK` | [官网](https://www.sxccb.com/) |
| 金华银行股份有限公司 | 城市商业银行 | 金华 | `JINHUA_BANK` | [官网](https://www.jhccb.com.cn/) |
| 台州银行股份有限公司 | 城市商业银行 | 台州 | `TAIZHOU_BANK` | [官网](https://www.tzbank.com/) |
| 浙江泰隆商业银行股份有限公司 | 城市商业银行 | 台州 | `TAILONG_BANK` | [官网](https://www.zjtlcb.com/) |
| 浙江民泰商业银行股份有限公司 | 城市商业银行 | 台州 | `MINTAI_BANK` | [官网](https://www.mintaibank.com/) |
| 浙江稠州商业银行股份有限公司 | 城市商业银行 | 金华 | `CHOUZHOU_BANK` | [官网](https://www.czcb.com.cn/) |
| 宁波通商银行股份有限公司 | 城市商业银行 | 宁波 | `NINGBO_COMMERCE_BANK` | [官网](https://www.ncbank.cn/) |
| 宁波东海银行股份有限公司 | 城市商业银行 | 宁波 | `NINGBO_DONGHAI_BANK` | [官网](https://www.ndhb.cn/) |
| 浙江网商银行股份有限公司 | 民营银行 | 杭州 | `MYBANK` | [官网](https://mybank.cn/) |
| 温州民商银行股份有限公司 | 民营银行 | 温州 | `WENZHOU_MINSHANG_BANK` | [官网](https://www.ms-bank.cn/) |

共新增 15 条用于检索和图谱演示的同业关系、32 条业务关系（16 条放款、16 条保函服务）、32 条风险敞口（16 条贷款、16 条保函）。前端关系展示直接查询工商和业务两张现用表。保函金额为票面金额，资金方向为 `unknown`，不计作已发生资金流。业务数据时点为 2026-09-30。

复用此前 `banking-demo-v1` 的 16 家模拟产业客户，各银行配套一笔贷款和一笔保函。银行作为敞口持有人，模拟企业作为交易对手。工商 MCP 从关系端点构建客户目录，因此通过 `INDUSTRY_PEER` 同业关系接入银行名称，未编造真实机构的股权或控制关系。

在项目配置的 TiDB/MySQL 数据库执行脚本。历史脚本含已退役混合关系表写入，不能在当前数据库原样重跑；现用表以 `tidb_schema.sql` 为准；使用事务及确定性 ID，可以重复执行，不修改已有记录。当前已接入独立 `bsg_bank_customer` 主表与授信批次/业务快照；杭州银行身份判断使用主表，不从本同业样例的通用敞口推断。跨行业新增样例见 `HANGZHOU_MULTISECTOR_DEMO.md`。

官网资料核对日期：2026-10-04。部分官网存在访问限制，银行名称结合公开官网搜索结果核对。此清单是本次演示数据的范围说明，不是金融许可证或最新监管名录。
