package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.entity.UserFavorite;
import com.movie.vo.FavoriteVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户电影收藏 Mapper
 * 自定义 SQL 集中处理「逻辑删除行复活」与联表分页，规避 @TableLogic 查不到已取消记录的问题
 */
@Mapper
public interface UserFavoriteMapper extends BaseMapper<UserFavorite> {

    /**
     * 幂等收藏：不存在则插入，存在（含已取消 deleted=1）则复活并刷新 update_time
     */
    int upsertFavorite(@Param("userId") Long userId, @Param("movieId") Long movieId);

    /**
     * 幂等取消收藏
     */
    int cancelFavorite(@Param("userId") Long userId, @Param("movieId") Long movieId);

    /**
     * 统计有效的收藏记录数（1 表示已收藏），绕过逻辑删除过滤
     */
    int countActive(@Param("userId") Long userId, @Param("movieId") Long movieId);

    /**
     * 我的收藏分页（联 movie 表）
     */
    IPage<FavoriteVO> selectFavoritePage(Page<FavoriteVO> page, @Param("userId") Long userId);
}
