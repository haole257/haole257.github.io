package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.entity.UserWish;
import com.movie.vo.FavoriteVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户想看电影 Mapper（与收藏同构）
 */
@Mapper
public interface UserWishMapper extends BaseMapper<UserWish> {

    int upsertWish(@Param("userId") Long userId, @Param("movieId") Long movieId);

    int cancelWish(@Param("userId") Long userId, @Param("movieId") Long movieId);

    int countActive(@Param("userId") Long userId, @Param("movieId") Long movieId);

    IPage<FavoriteVO> selectWishPage(Page<FavoriteVO> page, @Param("userId") Long userId);
}
