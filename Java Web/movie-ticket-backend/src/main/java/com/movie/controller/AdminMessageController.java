package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.MessageSendDTO;
import com.movie.service.MessageCenterService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.MessageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理员消息通知接口（B2）
 */
@Tag(name = "管理员-消息通知")
@RestController
@RequestMapping("/api/admin/messages")
@RequiredArgsConstructor
public class AdminMessageController {

    private final MessageCenterService messageCenterService;

    @Operation(summary = "消息统计（总数、未读、已读）")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        SecurityUtils.requireAdmin();
        return Result.success(messageCenterService.getStats());
    }

    @Operation(summary = "分页查询系统消息")
    @GetMapping
    public Result<PageResult<MessageVO>> pageMessages(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer msgType,
            @RequestParam(required = false) Integer isRead,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        SecurityUtils.requireAdmin();
        return Result.success(messageCenterService.pageAdminMessages(keyword, msgType, isRead, userId, pageNum, pageSize));
    }

    @Operation(summary = "发送系统消息（指定用户或全体用户）")
    @PostMapping
    public Result<Map<String, Object>> sendMessage(@Valid @RequestBody MessageSendDTO dto) {
        SecurityUtils.requireAdmin();
        int count = messageCenterService.sendMessage(dto);
        return Result.success(Map.of("sentCount", count));
    }

    @Operation(summary = "删除消息（逻辑删除）")
    @DeleteMapping("/{id}")
    public Result<Object> deleteMessage(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        messageCenterService.deleteMessage(id);
        return Result.success();
    }
}
