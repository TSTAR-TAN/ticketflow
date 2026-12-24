package com.ticketflow.module.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddCommentRequest {

    @NotBlank(message = "评论内容不能为空")
    @Size(max = 2000, message = "评论内容不能超过 2000 个字符")
    private String content;

    /**
     * 是否仅坐席/管理员内部可见（USER 传入会被忽略或拒绝）
     */
    private Boolean isInternal = false;
}
