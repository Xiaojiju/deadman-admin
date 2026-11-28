package com.mtfm.deadman.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("sys_admin_change")
public class SysAdminChange {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String resourceType;
    private String resourceName;
    private String resourceCode;
    private String actor;
    private String ip;
    private String client;
    private String action;
    private String changesJson;
    private LocalDateTime createTime;
}
