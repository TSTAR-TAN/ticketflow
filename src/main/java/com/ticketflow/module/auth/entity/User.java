package com.ticketflow.module.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ticketflow.security.UserRole;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String passwordHash;
    private String nickname;
    private UserRole role;
    private Long groupId;
    private Integer maxLoad;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
