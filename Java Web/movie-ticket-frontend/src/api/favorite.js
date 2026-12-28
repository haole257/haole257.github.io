import request from '@/api/request'

/** 分页查询我的收藏 */
export function getFavorites(params) {
  return request.get('/favorites', { params })
}

/** 查询某部电影的收藏与想看状态：{ favorited, wished } */
export function getFavoriteStatus(movieId) {
  return request.get(`/favorites/${movieId}/status`)
}

/** 收藏电影（幂等） */
export function addFavorite(movieId) {
  return request.post(`/favorites/${movieId}`)
}

/** 取消收藏（幂等） */
export function removeFavorite(movieId) {
  return request.delete(`/favorites/${movieId}`)
}

/** 分页查询我的想看 */
export function getWishes(params) {
  return request.get('/wishes', { params })
}

/** 标记想看（幂等） */
export function addWish(movieId) {
  return request.post(`/wishes/${movieId}`)
}

/** 取消想看（幂等） */
export function removeWish(movieId) {
  return request.delete(`/wishes/${movieId}`)
}
