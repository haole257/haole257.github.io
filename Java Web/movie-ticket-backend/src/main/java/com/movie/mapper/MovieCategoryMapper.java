package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.MovieCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 电影分类表 Mapper
 */
@Mapper
public interface MovieCategoryMapper extends BaseMapper<MovieCategory> {

    /**
     * 无关联电影时物理删除，避免唯一索引 uk_name 阻碍同名重建
     */
    int physicalDeleteById(@Param("id") Long id);
}
