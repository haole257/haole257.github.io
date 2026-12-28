package com.movie.service;

import com.movie.common.PageResult;
import com.movie.query.PageQuery;
import com.movie.vo.FavoriteVO;

import java.util.Map;

/**
 * 收藏 / 想看服务
 */
public interface FavoriteService {

    PageResult<FavoriteVO> pageFavorites(Long userId, PageQuery query);

    PageResult<FavoriteVO> pageWishes(Long userId, PageQuery query);

    /**
     * 查询当前用户对某部电影的收藏与想看状态
     *
     * @return {"favorited": boolean, "wished": boolean}
     */
    Map<String, Boolean> getStatus(Long userId, Long movieId);

    void addFavorite(Long userId, Long movieId);

    void removeFavorite(Long userId, Long movieId);

    void addWish(Long userId, Long movieId);

    void removeWish(Long userId, Long movieId);
}
