package com.hzbank.risk.newsagent.entity.platform;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** jng_runtime_lock 表的持久化实体（多副本分布式互斥锁）。 */
@Getter
@Setter
@TableName("jng_runtime_lock")
public class JngRuntimeLockEntity {

    /** 全局分布式锁键名（如 subagent_dispatch、expired_recovery）。 */
    @TableId(value = "lock_key", type = IdType.INPUT)
    private String lockKey;

    /** 最近持有锁的实例标识（主机名/Pod 名）。 */
    @TableField("owner_instance")
    private String ownerInstance;

    /** 最近加锁更新时间，UTC。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
