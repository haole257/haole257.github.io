package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.ReviewPublishDTO;
import com.movie.service.ReviewService;
import com.movie.vo.ReviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用户端评价发布、点赞与公开查询接口（B3）
 */
@Tag(name = "用户端-电影评价")
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "查询电影已审核评价（公开）")
    @GetMapping
    public Result<PageResult<ReviewVO>> pagePublicReviews(
            @RequestParam(required = false) Long movieId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(reviewService.pagePublicReviews(movieId, pageNum, pageSize));
    }

    @Operation(summary = "查询我的评价")
    @GetMapping("/mine")
    public Result<PageResult<ReviewVO>> pageMyReviews(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(reviewService.pageMyReviews(pageNum, pageSize));
    }

    @Operation(summary = "发表电影评价（待审核）")
    @PostMapping
    public Result<ReviewVO> publishReview(@Valid @RequestBody ReviewPublishDTO dto) {
        return Result.success(reviewService.publishReview(dto));
    }

    @Operation(summary = "点赞/取消点赞或举报评价")
    @PostMapping("/{id}/like")
    public Result<Map<String, Object>> toggleLike(@PathVariable Long id,
                                                  @RequestParam Integer likeType,
                                                  @RequestParam(required = false) String reason) {
        return Result.success(reviewService.toggleLike(id, likeType, reason));
    }
}
