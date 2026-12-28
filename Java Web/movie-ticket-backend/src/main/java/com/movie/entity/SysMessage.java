package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户消息通知表 sys_message
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_message")
public class SysMessage extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private String title;
    private String content;

    /** 消息类型：1-订单通知，2-支付通知，3-退票通知，4-系统消息 */
    private Integer msgType;

    /** 是否已读：0-未读，1-已读 */
    private Integer isRead;

    private String bizNo;
}
