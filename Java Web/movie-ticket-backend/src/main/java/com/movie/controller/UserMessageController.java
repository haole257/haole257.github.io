package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.entity.SysMessage;
import com.movie.service.MessageCenterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用户端消息中心接口（B2）
 */
@Tag(name = "用户端-消息中心")
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class UserMessageController {

    private final MessageCenterService messageCenterService;

    @Operation(summary = "当前用户未读消息数")
    @GetMapping("/unread-count")
    public Result<Map<String, Object>> getUnreadCount() {
        return Result.success(Map.of("unreadCount", messageCenterService.getMyUnreadCount()));
    }

    @Operation(summary = "分页查询我的消息")
    @GetMapping
    public Result<PageResult<SysMessage>> pageMyMessages(
            @RequestParam(required = false) Integer msgType,
            @RequestParam(required = false) Integer isRead,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(messageCenterService.pageMyMessages(msgType, isRead, pageNum, pageSize));
    }

    @Operation(summary = "标记单条消息为已读")
    @PatchMapping("/{id}/read")
    public Result<Object> markRead(@PathVariable Long id) {
        messageCenterService.markMyRead(id);
        return Result.success();
    }

    @Operation(summary = "全部标记已读")
    @PatchMapping("/read-all")
    public Result<Map<String, Object>> markAllRead() {
        return Result.success(Map.of("updatedCount", messageCenterService.markMyAllRead()));
    }
}
