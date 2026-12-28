package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.MessageSendDTO;
import com.movie.entity.SysMessage;
import com.movie.vo.MessageVO;

import java.util.Map;

/**
 * 消息中心服务（B2）：管理端查询/发送/删除 + 用户端查询/已读
 */
public interface MessageCenterService {

    Map<String, Object> getStats();

    PageResult<MessageVO> pageAdminMessages(String keyword, Integer msgType, Integer isRead,
                                            Long userId, Integer pageNum, Integer pageSize);

    int sendMessage(MessageSendDTO dto);

    void deleteMessage(Long id);

    PageResult<SysMessage> pageMyMessages(Integer msgType, Integer isRead, Integer pageNum, Integer pageSize);

    long getMyUnreadCount();

    void markMyRead(Long id);

    int markMyAllRead();
}
