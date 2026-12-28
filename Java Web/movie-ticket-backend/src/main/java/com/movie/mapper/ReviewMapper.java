package com.movie.mapper;

import com.movie.entity.MovieReview;
import com.movie.entity.ReviewLike;
import com.movie.vo.ReviewVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 电影评价与点赞 Mapper（B3）
 */
@Mapper
public interface ReviewMapper {

    List<ReviewVO> pageAdminReviews(@Param("keyword") String keyword,
                                    @Param("movieId") Long movieId,
                                    @Param("status") Integer status,
                                    @Param("offset") Integer offset,
                                    @Param("size") Integer size);

    Long countAdminReviews(@Param("keyword") String keyword,
                           @Param("movieId") Long movieId,
                           @Param("status") Integer status);

    List<ReviewVO> pagePublicReviews(@Param("movieId") Long movieId,
                                     @Param("userId") Long userId,
                                     @Param("status") Integer status,
                                     @Param("offset") Integer offset,
                                     @Param("size") Integer size);

    Long countPublicReviews(@Param("movieId") Long movieId,
                            @Param("userId") Long userId,
                            @Param("status") Integer status);

    ReviewVO selectReviewById(@Param("id") Long id);

    int insertReview(MovieReview review);

    int updateReviewStatus(@Param("id") Long id,
                           @Param("status") Integer status,
                           @Param("auditUserId") Long auditUserId,
                           @Param("auditTime") java.time.LocalDateTime auditTime);

    int deleteReviewById(@Param("id") Long id);

    int deleteLikeByReviewId(@Param("reviewId") Long reviewId);

    Long countReviewsByUserMovie(@Param("userId") Long userId, @Param("movieId") Long movieId);

    ReviewLike selectLike(@Param("reviewId") Long reviewId,
                          @Param("userId") Long userId,
                          @Param("likeType") Integer likeType);

    int insertLike(ReviewLike like);

    int restoreLike(@Param("id") Long id);

    int deleteLike(@Param("id") Long id);

    Long countLikes(@Param("reviewId") Long reviewId);

    /** 审核通过后按正常评价重算电影 10 分制评分与评分人数 */
    void recomputeMovieScore(@Param("movieId") Long movieId);
}
