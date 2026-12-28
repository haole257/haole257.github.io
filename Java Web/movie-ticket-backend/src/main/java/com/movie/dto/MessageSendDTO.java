package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端发送系统消息请求参数
 * userIds 为空且 sendToAll=true 时向全部正常用户发送。
 */
@Data
public class MessageSendDTO implements Serializable {

    private List<Long> userIds;

    private Boolean sendToAll = false;

    @NotBlank(message = "请填写消息标题")
    @Size(max = 150, message = "消息标题不能超过 150 个字符")
    private String title;

    @NotBlank(message = "请填写消息内容")
    @Size(max = 500, message = "消息内容不能超过 500 个字符")
    private String content;

    @NotNull(message = "请选择消息类型")
    private Integer msgType;
}
