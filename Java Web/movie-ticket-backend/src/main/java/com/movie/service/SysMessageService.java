package com.movie.service;

import com.movie.entity.SysMessage;
import com.movie.mapper.SysMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 用户消息通知服务
 */
@Service
@RequiredArgsConstructor
public class SysMessageService {

    private final SysMessageMapper sysMessageMapper;

    public void send(Long userId, String title, String content, Integer msgType, String bizNo) {
        SysMessage message = new SysMessage();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setMsgType(msgType);
        message.setIsRead(0);
        message.setBizNo(bizNo);
        sysMessageMapper.insert(message);
    }
}
