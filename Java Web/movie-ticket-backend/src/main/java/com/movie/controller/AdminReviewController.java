package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.service.ReviewService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.ReviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理员评价审核接口（B3）
 */
@Tag(name = "管理员-评价审核")
@RestController
@RequestMapping("/api/admin/reviews")
@RequiredArgsConstructor
public class AdminReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "评价统计（总数、待审核、已通过）")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        SecurityUtils.requireAdmin();
        return Result.success(reviewService.getStats());
    }

    @Operation(summary = "分页查询评价")
    @GetMapping
    public Result<PageResult<ReviewVO>> pageReviews(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        SecurityUtils.requireAdmin();
        return Result.success(reviewService.pageAdminReviews(keyword, movieId, status, pageNum, pageSize));
    }

    @Operation(summary = "审核评价（通过/隐藏）并回写电影评分")
    @PatchMapping("/{id}/audit")
    public Result<ReviewVO> auditReview(@PathVariable Long id, @RequestParam Boolean approve) {
        SecurityUtils.requireAdmin();
        return Result.success(reviewService.auditReview(id, approve));
    }

    @Operation(summary = "删除评价（逻辑删除并重算评分）")
    @DeleteMapping("/{id}")
    public Result<Object> deleteReview(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        reviewService.deleteReview(id);
        return Result.success();
    }
}
