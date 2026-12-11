package com.hzbank.risk.newsagent.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hzbank.risk.newsagent.entity.platform.JngRuntimeLockEntity;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * jng_runtime_lock 表 Mapper：基于 TiDB 悲观行锁（SELECT ... FOR UPDATE）实现多副本互斥调度与巡检。
 */
@Mapper
public interface JngRuntimeLockMapper extends BaseMapper<JngRuntimeLockEntity> {

    /** 按锁键名加悲观行锁（FOR UPDATE），返回命中的 lock_key（行不存在时返回 null）。 */
    String lockByKey(@Param("lockKey") String lockKey);

    /** 幂等初始化哨兵锁行（INSERT IGNORE），防止未预先灌入哨兵行时加锁落空。 */
    int ensureLockRow(
            @Param("lockKey") String lockKey, @Param("ownerInstance") String ownerInstance);

    /** 刷新锁行最近持有实例标识与更新时间，便于运维排查当前活跃副本。 */
    int touchOwner(
            @Param("lockKey") String lockKey, @Param("ownerInstance") String ownerInstance);
}
