package com.movie.vo;

import com.movie.entity.SysMessage;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 管理端消息列表视图（含接收用户账号信息）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MessageVO extends SysMessage implements Serializable {

    private String username;

    private String nickname;
}
