package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户想看电影表 user_wish
 * 结构与 user_favorite 同构：唯一键 uk_user_movie + 逻辑删除标记
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_wish")
public class UserWish extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long movieId;
}
