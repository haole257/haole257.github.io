package com.movie.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.movie.common.PageResult;
import com.movie.dto.MessageSendDTO;
import com.movie.entity.SysMessage;
import com.movie.entity.SysUser;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.SysMessageMapper;
import com.movie.mapper.SysUserMapper;
import com.movie.service.MessageCenterService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.MessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息中心服务实现（B2）
 */
@Service
@RequiredArgsConstructor
public class MessageCenterServiceImpl implements MessageCenterService {

    private static final int MAX_BROADCAST_USERS = 1000;

    private final SysMessageMapper sysMessageMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public Map<String, Object> getStats() {
        Long total = sysMessageMapper.selectCount(Wrappers.<SysMessage>lambdaQuery()
                .eq(SysMessage::getDeleted, 0));
        Long unread = sysMessageMapper.selectCount(Wrappers.<SysMessage>lambdaQuery()
                .eq(SysMessage::getDeleted, 0).eq(SysMessage::getIsRead, 0));
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", nvl(total));
        stats.put("unread", nvl(unread));
        stats.put("read", nvl(total) - nvl(unread));
        return stats;
    }

    @Override
    public PageResult<MessageVO> pageAdminMessages(String keyword, Integer msgType, Integer isRead,
                                                   Long userId, Integer pageNum, Integer pageSize) {
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<MessageVO> rows = sysMessageMapper.pageAdminMessages(kw, msgType, isRead, userId, offset, size);
        long total = nvl(sysMessageMapper.countAdminMessages(kw, msgType, isRead, userId));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int sendMessage(MessageSendDTO dto) {
        if (dto.getMsgType() == null || !List.of(1, 2, 3, 4).contains(dto.getMsgType())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "消息类型不合法");
        }
        List<Long> targetIds;
        if (Boolean.TRUE.equals(dto.getSendToAll())) {
            targetIds = sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                    .eq(SysUser::getStatus, 1)
                    .eq(SysUser::getDeleted, 0)
                    .select(SysUser::getId))
                    .stream().map(SysUser::getId).toList();
        } else {
            if (dto.getUserIds() == null || dto.getUserIds().isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "请选择接收用户或选择全体发送");
            }
            targetIds = dto.getUserIds().stream().distinct().toList();
        }
        if (targetIds.isEmpty() || targetIds.size() > MAX_BROADCAST_USERS) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "接收用户数量须在 1 ~ " + MAX_BROADCAST_USERS + " 之间");
        }
        long validUsers = sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .in(SysUser::getId, targetIds).eq(SysUser::getDeleted, 0));
        if (validUsers != targetIds.size()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "接收用户中包含不存在的账号");
        }
        for (Long userId : targetIds) {
            SysMessage message = new SysMessage();
            message.setUserId(userId);
            message.setTitle(dto.getTitle().trim());
            message.setContent(dto.getContent().trim());
            message.setMsgType(dto.getMsgType());
            message.setIsRead(0);
            sysMessageMapper.insert(message);
        }
        return targetIds.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        SysMessage message = sysMessageMapper.selectById(id);
        if (message == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "消息不存在");
        }
        sysMessageMapper.deleteById(id);
    }

    @Override
    public PageResult<SysMessage> pageMyMessages(Integer msgType, Integer isRead, Integer pageNum, Integer pageSize) {
        Long userId = SecurityUtils.getUserId();
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        List<SysMessage> rows = sysMessageMapper.pageUserMessages(userId, msgType, isRead, offset, size);
        long total = nvl(sysMessageMapper.countUserMessages(userId, msgType, isRead));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    public long getMyUnreadCount() {
        return nvl(sysMessageMapper.countUnread(SecurityUtils.getUserId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markMyRead(Long id) {
        Long userId = SecurityUtils.getUserId();
        SysMessage message = sysMessageMapper.selectById(id);
        if (message == null || !userId.equals(message.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "消息不存在");
        }
        if (!Integer.valueOf(1).equals(message.getIsRead())) {
            SysMessage update = new SysMessage();
            update.setId(id);
            update.setIsRead(1);
            sysMessageMapper.updateById(update);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markMyAllRead() {
        return sysMessageMapper.markAllRead(SecurityUtils.getUserId());
    }

    private long nvl(Long v) {
        return v == null ? 0 : v;
    }
}
