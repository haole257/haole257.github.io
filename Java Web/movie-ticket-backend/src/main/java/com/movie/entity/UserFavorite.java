package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户电影收藏表 user_favorite
 * 唯一键 uk_user_movie(user_id, movie_id) 保证一人一影一条；
 * deleted=0 已收藏，deleted=1 已取消收藏（重新收藏由自定义 SQL 置回 0）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_favorite")
public class UserFavorite extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long movieId;
}
