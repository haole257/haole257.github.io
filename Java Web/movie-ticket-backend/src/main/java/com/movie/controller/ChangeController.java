package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.ChangeApplyDTO;
import com.movie.service.ChangeService;
import com.movie.vo.ChangeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户端订单改签接口
 */
@Tag(name = "用户端-订单改签")
@RestController
@RequestMapping("/api/changes")
@RequiredArgsConstructor
public class ChangeController {

    private final ChangeService changeService;

    @Operation(summary = "查询订单可改签场次与余座")
    @GetMapping("/options")
    public Result<List<Map<String, Object>>> getOptions(@RequestParam String orderNo) {
        return Result.success(changeService.getChangeableSchedules(orderNo));
    }

    @Operation(summary = "我的改签记录")
    @GetMapping
    public Result<PageResult<ChangeVO>> pageMyChanges(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(changeService.pageMyChanges(pageNum, pageSize));
    }

    @Operation(summary = "申请改签")
    @PostMapping
    public Result<ChangeVO> applyChange(@Valid @RequestBody ChangeApplyDTO dto) {
        return Result.success(changeService.applyChange(dto));
    }
}
