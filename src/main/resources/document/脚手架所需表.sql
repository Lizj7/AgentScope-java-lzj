CREATE TABLE `pmg_serial_def` (
                                  `serial_no` int(255) NOT NULL AUTO_INCREMENT COMMENT '序列编号',
                                  `serial_name` varchar(100) NOT NULL COMMENT '序列名称',
                                  `sequence` varchar(60) CHARACTER SET latin1 COLLATE latin1_bin NOT NULL COMMENT '序列对应的sequence',
                                  `template_code` int(255) DEFAULT NULL COMMENT '序列使用的模板编号',
                                  PRIMARY KEY (`serial_no`) /*T![clustered_index] NONCLUSTERED */,
                                  KEY `pmg_spma_serial_i0` (`sequence`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin AUTO_INCREMENT=120001 COMMENT='序列定义表';


CREATE TABLE `pmg_template_def` (
                                    `template_code` int(255) NOT NULL AUTO_INCREMENT COMMENT '模板编号',
                                    `template_desc` varchar(255) NOT NULL COMMENT '模版描述',
                                    PRIMARY KEY (`template_code`) /*T![clustered_index] NONCLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin AUTO_INCREMENT=150002 COMMENT='模板定义表';


CREATE TABLE `pmg_template_fact` (
                                     `template_fact_code` int(255) NOT NULL AUTO_INCREMENT COMMENT '要素编号',
                                     `template_code` int(255) NOT NULL COMMENT '模板编号',
                                     `fact_type` smallint(255) NOT NULL COMMENT '要素类型(1：日期类型；2：固定字符串；3：自定义字符串；4：序列号）',
                                     `fact_value` varchar(20) DEFAULT NULL COMMENT '模式/值/长度',
                                     `fact_order` smallint(255) NOT NULL COMMENT '要素排序',
                                     PRIMARY KEY (`template_fact_code`) /*T![clustered_index] NONCLUSTERED */,
                                     KEY `pmg_spma_serial_template_fact_i0` (`template_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin AUTO_INCREMENT=150001 COMMENT='模板要素定义表';


CREATE TABLE `bsg_sys_file_meta` (
                                     `file_serial_no` int(32) NOT NULL AUTO_INCREMENT COMMENT '文件编号',
                                     `file_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL COMMENT '文件名',
                                     `original_file_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '原文件名',
                                     `file_type` varchar(10) CHARACTER SET latin1 COLLATE latin1_bin DEFAULT NULL COMMENT '文件类型',
                                     `file_size` bigint(64) NOT NULL COMMENT '文件大小',
                                     `file_path` varchar(80) CHARACTER SET latin1 COLLATE latin1_bin DEFAULT NULL COMMENT '存储文件路径',
                                     `file_status` tinyint(1) NOT NULL COMMENT '文件状态',
                                     `bat_no` varchar(100) CHARACTER SET latin1 COLLATE latin1_bin NOT NULL COMMENT '批次号',
                                     `content_id` varchar(8) CHARACTER SET latin1 COLLATE latin1_bin NOT NULL COMMENT '模型内容码',
                                     `upload_oper` varchar(10) CHARACTER SET latin1 COLLATE latin1_bin NOT NULL COMMENT '上传操作员',
                                     `upload_date` datetime NOT NULL COMMENT '上传日期',
                                     `delete_oper` varchar(10) DEFAULT NULL COMMENT '删除操作员',
                                     `delete_date` datetime DEFAULT NULL COMMENT '删除日期',
                                     PRIMARY KEY (`file_serial_no`) /*T![clustered_index] NONCLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8 COLLATE=utf8_bin AUTO_INCREMENT=8668 COMMENT='文件上传记录表';

CREATE TABLE `pmg_ods_hand_out` (
                                    `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '序号',
                                    `target_owner` varchar(30) NOT NULL COMMENT '自己数据库的用户名（oracle用户名，mysql库名）',
                                    `ttable_name` varchar(50) NOT NULL COMMENT '自己数据库的表名',
                                    `source_owner` varchar(20) NOT NULL COMMENT '汇聚平台用户名',
                                    `stable_name` varchar(30) NOT NULL COMMENT '汇聚平台表名',
                                    `busi_date` varchar(30) DEFAULT NULL COMMENT '抽取业务日期 例如：2020-06-19格式要求yyyy-mm-dd如果dwflag传2，分发分钟级抽出，格式要求yyyy-mm-dd hh:mm:ss',
                                    `flag` varchar(100) DEFAULT NULL COMMENT '请求条件标识(可选row_date或者data_dt)',
                                    `dw_flag` varchar(30) DEFAULT NULL COMMENT '数仓标识 如果分发数仓，请传1，sourceowner为etl_tera如果涉及分发分钟级抽数，请传2',
                                    `del_flag` varchar(20) DEFAULT NULL COMMENT '全删或增量删 0表示按照增量删除(row_date/data_dt)，1表示全删（truncate，尽量选择全删，目标库表名表作为临时表，此时deletecondition无效）',
                                    `insert_condition` varchar(500) DEFAULT NULL COMMENT '插入条件',
                                    `delete_condition` varchar(500) DEFAULT NULL COMMENT '删除条件',
                                    `dispatcher_id` varchar(50) DEFAULT NULL COMMENT '分发id',
                                    `reg_valid` varchar(5) DEFAULT '0' COMMENT '有效标识（0有效）',
                                    PRIMARY KEY (`id`) /*T![clustered_index] NONCLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin AUTO_INCREMENT=120001 COMMENT='ods抽数配置表';

CREATE TABLE `jng_ods_hand_log` (
                                    `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '序号',
                                    `reg_date` varchar(50) DEFAULT NULL COMMENT '操作日期',
                                    `reg_code` varchar(100) DEFAULT NULL COMMENT '操作结果',
                                    `reg_msg` varchar(100) DEFAULT NULL COMMENT '返回信息',
                                    `target_owner` varchar(30) DEFAULT NULL COMMENT '自己数据库的用户名（oracle用户名，mysql库名）',
                                    `ttable_name` varchar(50) DEFAULT NULL COMMENT '自己数据库的表名',
                                    `source_owner` varchar(20) DEFAULT NULL COMMENT '汇聚平台用户名',
                                    `stable_name` varchar(30) DEFAULT NULL COMMENT '汇聚平台表名',
                                    `busi_date` varchar(30) DEFAULT NULL COMMENT '抽取业务日期 例如：2020-06-19格式要求yyyy-mm-dd如果dwflag传2，分发分钟级抽出，格式要求yyyy-mm-dd hh:mm:ss',
                                    `flag` varchar(100) DEFAULT NULL COMMENT '请求条件标识(可选row_date或者data_dt)',
                                    `dw_flag` varchar(30) DEFAULT NULL COMMENT '数仓标识 如果分发数仓，请传1，sourceowner为etl_tera如果涉及分发分钟级抽数，请传2',
                                    `del_flag` varchar(20) DEFAULT NULL COMMENT '全删或增量删 0表示按照增量删除(row_date/data_dt)，1表示全删（truncate，尽量选择全删，目标库表名表作为临时表，此时deletecondition无效）',
                                    `insert_condition` varchar(100) DEFAULT NULL COMMENT '插入条件',
                                    `delete_condition` varchar(100) DEFAULT NULL COMMENT '删除条件',
                                    `dispatcher_id` varchar(50) DEFAULT NULL COMMENT '分发id',
                                    PRIMARY KEY (`id`) /*T![clustered_index] NONCLUSTERED */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin AUTO_INCREMENT=240001 COMMENT='ods抽数记录表';