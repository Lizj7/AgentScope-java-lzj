-- 客户身份、授信快照与批次覆盖信息分开存储，不从通用敞口反推未提款额度。
CREATE TABLE IF NOT EXISTS bsg_bank_customer (
    id VARCHAR(36) NOT NULL COMMENT '客户身份版本主键',
    bank_code VARCHAR(64) NOT NULL COMMENT '银行机构编码，如 HANGZHOU_BANK',
    bank_customer_id VARCHAR(64) NOT NULL COMMENT '银行内部客户号，不是图谱企业编码',
    entity_code VARCHAR(64) NOT NULL COMMENT '关联图谱中的企业精确编码',
    unified_social_credit_code VARCHAR(18) DEFAULT NULL COMMENT '统一社会信用代码，模拟企业可为空',
    customer_name VARCHAR(200) NOT NULL COMMENT '客户名称，名称不能作为自动匹配依据',
    customer_status VARCHAR(20) NOT NULL COMMENT '身份状态：active 有效，inactive 无效',
    valid_from DATE NOT NULL COMMENT '该身份版本生效日期，含当日',
    valid_to DATE DEFAULT NULL COMMENT '该身份版本失效日期，不含当日，空表示无截止',
    source_system VARCHAR(100) NOT NULL COMMENT '客户主数据来源系统',
    source_ref VARCHAR(500) NOT NULL COMMENT '来源记录或证据标识',
    simulated BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否模拟客户身份，不可用于真实业务结论',
    synced_at DATETIME NOT NULL COMMENT '源数据同步时间，UTC',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，UTC',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间，UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uq_bank_customer_version (bank_code, bank_customer_id, valid_from),
    KEY ix_bank_customer_entity_date (bank_code, entity_code, valid_from),
    CONSTRAINT ck_bank_customer_period CHECK (valid_to IS NULL OR valid_to > valid_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='银行客户身份历史版本与图谱企业编码映射';

CREATE TABLE IF NOT EXISTS bsg_bank_credit_snapshot_batch (
    id VARCHAR(36) NOT NULL COMMENT '授信快照同步批次主键',
    bank_code VARCHAR(64) NOT NULL COMMENT '快照所属银行机构编码',
    as_of_date DATE NOT NULL COMMENT '业务快照日期，不使用当前日期替代',
    batch_status VARCHAR(20) NOT NULL COMMENT '批次状态：loading 加载中，completed 已完成，failed 失败',
    customer_data_complete BOOLEAN NOT NULL DEFAULT FALSE COMMENT '该日期客户身份数据是否覆盖完整',
    credit_data_complete BOOLEAN NOT NULL DEFAULT FALSE COMMENT '该日期授信数据是否覆盖已用信、未提款和表外全部范围',
    source_system VARCHAR(100) NOT NULL COMMENT '同步数据来源系统',
    source_ref VARCHAR(500) NOT NULL COMMENT '同步批次来源及核验依据',
    simulated BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否模拟批次',
    synced_at DATETIME NOT NULL COMMENT '源数据同步时间，UTC',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，UTC',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间，UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uq_bank_credit_batch_date (bank_code, as_of_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='银行按业务日期的客户和授信数据覆盖与同步批次';

CREATE TABLE IF NOT EXISTS bsg_bank_credit_facility_snapshot (
    id VARCHAR(36) NOT NULL COMMENT '授信业务快照主键',
    batch_id VARCHAR(36) NOT NULL COMMENT '同步批次主键，机构和日期由批次确定',
    customer_id VARCHAR(36) NOT NULL COMMENT '客户身份历史版本主键，必须在快照日期有效',
    facility_id VARCHAR(100) NOT NULL COMMENT '授信合同或业务编号，同一批次不能重复',
    facility_status VARCHAR(20) NOT NULL COMMENT '业务状态：active，suspended，expired，closed 或 cancelled；正余额仍需排查',
    product_type VARCHAR(80) NOT NULL COMMENT '业务类型，如贷款、授信额度、保函',
    currency VARCHAR(8) NOT NULL COMMENT '金额币种，禁止跨币种直接汇总',
    granted_limit DECIMAL(20,2) DEFAULT NULL COMMENT '批准授信额度，空表示未知，不能与已用信重复相加',
    drawn_balance DECIMAL(20,2) DEFAULT NULL COMMENT '已用信余额，空表示来源缺失',
    undrawn_amount DECIMAL(20,2) DEFAULT NULL COMMENT '可用未提款授信，源系统明确提供，禁止以额度减余额推算',
    off_balance_amount DECIMAL(20,2) DEFAULT NULL COMMENT '表外业务金额，如保函，空表示来源缺失',
    maturity_date DATE DEFAULT NULL COMMENT '业务到期日期，到期但有余额仍纳入排查',
    source_system VARCHAR(100) NOT NULL COMMENT '授信数据来源系统',
    source_ref VARCHAR(500) NOT NULL COMMENT '授信记录或证据标识',
    simulated BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否模拟授信业务',
    synced_at DATETIME NOT NULL COMMENT '源数据同步时间，UTC',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，UTC',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间，UTC',
    PRIMARY KEY (id),
    UNIQUE KEY uq_bank_facility_batch (batch_id, facility_id),
    KEY ix_bank_facility_customer (customer_id, batch_id),
    CONSTRAINT fk_bank_facility_batch FOREIGN KEY (batch_id) REFERENCES bsg_bank_credit_snapshot_batch (id),
    CONSTRAINT fk_bank_facility_customer FOREIGN KEY (customer_id) REFERENCES bsg_bank_customer (id),
    CONSTRAINT ck_bank_facility_amounts CHECK (
        (granted_limit IS NULL OR granted_limit >= 0) AND (drawn_balance IS NULL OR drawn_balance >= 0)
        AND (undrawn_amount IS NULL OR undrawn_amount >= 0) AND (off_balance_amount IS NULL OR off_balance_amount >= 0)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='银行逐授信业务快照，分别保留已用信、未提款和表外金额';
