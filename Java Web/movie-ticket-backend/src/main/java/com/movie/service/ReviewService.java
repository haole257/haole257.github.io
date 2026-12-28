package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.ReviewPublishDTO;
import com.movie.vo.ReviewVO;

import java.util.Map;

/**
 * 电影评价发布、点赞与管理端审核服务（B3）
 */
public interface ReviewService {

    ReviewVO publishReview(ReviewPublishDTO dto);

    Map<String, Object> toggleLike(Long reviewId, Integer likeType, String reason);

    PageResult<ReviewVO> pagePublicReviews(Long movieId, Integer pageNum, Integer pageSize);

    PageResult<ReviewVO> pageMyReviews(Integer pageNum, Integer pageSize);

    PageResult<ReviewVO> pageAdminReviews(String keyword, Long movieId, Integer status,
                                          Integer pageNum, Integer pageSize);

    ReviewVO auditReview(Long id, Boolean approve);

    void deleteReview(Long id);

    Map<String, Object> getStats();
}
