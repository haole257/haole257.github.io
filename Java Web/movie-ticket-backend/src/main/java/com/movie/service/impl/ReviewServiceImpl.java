package com.movie.service.impl;

import com.movie.common.PageResult;
import com.movie.dto.ReviewPublishDTO;
import com.movie.entity.Movie;
import com.movie.entity.MovieReview;
import com.movie.entity.Orders;
import com.movie.entity.PointRecord;
import com.movie.entity.ReviewLike;
import com.movie.entity.UserPoint;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.MemberMapper;
import com.movie.mapper.MovieMapper;
import com.movie.mapper.OrdersMapper;
import com.movie.mapper.ReviewMapper;
import com.movie.service.ReviewService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.ReviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 电影评价服务实现（B3）
 * 新评价进入待审核（status=0）；审核通过后回写 movie.score / score_count 并奖励积分。
 */
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    /** 审核通过时的评价积分奖励 */
    private static final int REVIEW_REWARD_POINTS = 10;

    private final ReviewMapper reviewMapper;
    private final MovieMapper movieMapper;
    private final OrdersMapper ordersMapper;
    private final MemberMapper memberMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO publishReview(ReviewPublishDTO dto) {
        Long userId = SecurityUtils.getUserId();
        Movie movie = movieMapper.selectById(dto.getMovieId());
        if (movie == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影不存在");
        }
        if (nvl(reviewMapper.countReviewsByUserMovie(userId, dto.getMovieId())) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "您已评价过该电影，请勿重复提交");
        }
        if (dto.getOrderId() != null) {
            Orders order = ordersMapper.selectById(dto.getOrderId());
            if (order == null || !userId.equals(order.getUserId())
                    || (order.getOrderStatus() != 2 && order.getOrderStatus() != 5)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "关联订单无效或不满足观影后评价条件");
            }
        }
        MovieReview review = new MovieReview();
        review.setMovieId(dto.getMovieId());
        review.setUserId(userId);
        review.setOrderId(dto.getOrderId());
        review.setRating(dto.getRating());
        review.setContent(dto.getContent().trim());
        review.setStatus(0);
        reviewMapper.insertReview(review);
        return reviewMapper.selectReviewById(review.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleLike(Long reviewId, Integer likeType, String reason) {
        Long userId = SecurityUtils.getUserId();
        if (!Integer.valueOf(1).equals(likeType) && !Integer.valueOf(2).equals(likeType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "操作类型不合法（1-点赞，2-举报）");
        }
        ReviewVO review = reviewMapper.selectReviewById(reviewId);
        if (review == null || !Integer.valueOf(1).equals(review.getStatus())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评价不存在或尚未审核通过");
        }
        if (Integer.valueOf(2).equals(likeType) && (reason == null || reason.isBlank())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请填写举报原因");
        }
        ReviewLike existing = reviewMapper.selectLike(reviewId, userId, likeType);
        boolean active;
        if (existing == null) {
            ReviewLike like = new ReviewLike();
            like.setReviewId(reviewId);
            like.setUserId(userId);
            like.setLikeType(likeType);
            like.setReason(reason == null ? null : reason.trim());
            reviewMapper.insertLike(like);
            active = true;
        } else if (Integer.valueOf(0).equals(existing.getDeleted())) {
            reviewMapper.deleteLike(existing.getId());
            active = false;
        } else {
            reviewMapper.restoreLike(existing.getId());
            active = true;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("active", active);
        result.put("likeCount", nvl(reviewMapper.countLikes(reviewId)));
        return result;
    }

    @Override
    public PageResult<ReviewVO> pagePublicReviews(Long movieId, Integer pageNum, Integer pageSize) {
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(50, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        List<ReviewVO> rows = reviewMapper.pagePublicReviews(movieId, null, 1, offset, size);
        fillLikedByMe(rows);
        long total = nvl(reviewMapper.countPublicReviews(movieId, null, 1));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    public PageResult<ReviewVO> pageMyReviews(Integer pageNum, Integer pageSize) {
        Long userId = SecurityUtils.getUserId();
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(50, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        List<ReviewVO> rows = reviewMapper.pagePublicReviews(null, userId, null, offset, size);
        fillLikedByMe(rows);
        long total = nvl(reviewMapper.countPublicReviews(null, userId, null));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    public PageResult<ReviewVO> pageAdminReviews(String keyword, Long movieId, Integer status,
                                                 Integer pageNum, Integer pageSize) {
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<ReviewVO> rows = reviewMapper.pageAdminReviews(kw, movieId, status, offset, size);
        long total = nvl(reviewMapper.countAdminReviews(kw, movieId, status));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO auditReview(Long id, Boolean approve) {
        if (approve == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请指定审核结果");
        }
        ReviewVO review = reviewMapper.selectReviewById(id);
        if (review == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评价不存在");
        }
        int targetStatus = approve ? 1 : 0;
        boolean firstApprove = approve && !Integer.valueOf(1).equals(review.getStatus());
        reviewMapper.updateReviewStatus(id, targetStatus, SecurityUtils.getUserId(), LocalDateTime.now());
        reviewMapper.recomputeMovieScore(review.getMovieId());
        if (firstApprove) {
            rewardPoints(review.getUserId(), id);
        }
        return reviewMapper.selectReviewById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteReview(Long id) {
        ReviewVO review = reviewMapper.selectReviewById(id);
        if (review == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "评价不存在");
        }
        reviewMapper.deleteLikeByReviewId(id);
        reviewMapper.deleteReviewById(id);
        reviewMapper.recomputeMovieScore(review.getMovieId());
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", nvl(reviewMapper.countAdminReviews(null, null, null)));
        stats.put("pending", nvl(reviewMapper.countAdminReviews(null, null, 0)));
        stats.put("approved", nvl(reviewMapper.countAdminReviews(null, null, 1)));
        return stats;
    }

    // ------------------------------------------------------------------ 私有方法

    private void rewardPoints(Long userId, Long reviewId) {
        UserPoint account = memberMapper.selectPointAccount(userId);
        if (account == null) {
            account = new UserPoint();
            account.setUserId(userId);
            account.setBalance(0);
            account.setTotalEarned(0);
            account.setTotalUsed(0);
            account.setTotalExpired(0);
            account.setVersion(0);
            memberMapper.insertPointAccount(account);
            account = memberMapper.selectPointAccount(userId);
        }
        int rows = memberMapper.adjustPointBalance(userId, REVIEW_REWARD_POINTS,
                REVIEW_REWARD_POINTS, 0, account.getVersion());
        if (rows <= 0) {
            return;
        }
        UserPoint latest = memberMapper.selectPointAccount(userId);
        PointRecord record = new PointRecord();
        record.setUserId(userId);
        record.setChangeType(1);
        record.setChangeValue(REVIEW_REWARD_POINTS);
        record.setBalanceAfter(latest.getBalance());
        record.setBizType("REVIEW_REWARD");
        record.setBizNo("REVIEW_" + reviewId);
        record.setRemark("评价审核通过奖励");
        memberMapper.insertPointRecord(record);
        memberMapper.syncUserPoints(userId, latest.getBalance());
    }

    private void fillLikedByMe(List<ReviewVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Long userId;
        try {
            userId = SecurityUtils.getUserId();
        } catch (BusinessException e) {
            return;
        }
        for (ReviewVO row : rows) {
            ReviewLike like = reviewMapper.selectLike(row.getId(), userId, 1);
            row.setLikedByMe(like != null && Integer.valueOf(0).equals(like.getDeleted()));
        }
    }

    private long nvl(Long v) {
        return v == null ? 0 : v;
    }
}
