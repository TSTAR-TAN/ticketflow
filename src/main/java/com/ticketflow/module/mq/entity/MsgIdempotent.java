package com.ticketflow.module.mq.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_msg_idempotent")
public class MsgIdempotent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String msgId;
    private String consumerName;
    private String status;
    private LocalDateTime createdAt;
}
