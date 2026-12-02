package com.mtfm.deadman.extension.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowToken;

/**
 * 流程令牌 Mapper。
 */
@Mapper
public interface FlowTokenMapper extends BaseMapper<FlowToken> {

    /**
     * 条件消费 WAIT → CONSUMED（按主键 + 状态）。
     *
     * @param id 令牌主键
     * @return 影响行数；0 表示已被消费
     */
    @Update("""
            UPDATE flow_token
            SET status = 'CONSUMED'
            WHERE id = #{id}
              AND status = 'WAIT'
              AND is_deleted = 0
            """)
    int consumeWaitById(@Param("id") Long id);

    /**
     * 按 token_key 条件消费 WAIT → CONSUMED。
     *
     * @param instanceId 实例
     * @param nodeCode   节点
     * @param tokenKey   令牌键
     * @return 影响行数
     */
    @Update("""
            UPDATE flow_token
            SET status = 'CONSUMED'
            WHERE instance_id = #{instanceId}
              AND node_code = #{nodeCode}
              AND token_key = #{tokenKey}
              AND status = 'WAIT'
              AND is_deleted = 0
            """)
    int consumeWaitByKey(
            @Param("instanceId") Long instanceId,
            @Param("nodeCode") String nodeCode,
            @Param("tokenKey") String tokenKey);
}
