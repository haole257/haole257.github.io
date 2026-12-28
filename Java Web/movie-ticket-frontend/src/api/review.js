import request from './request'

export function getReviews(params) {
  return request.get('/reviews', { params })
}

export function getMyReviews(params) {
  return request.get('/reviews/mine', { params })
}

export function publishReview(data) {
  return request.post('/reviews', data)
}

export function toggleReviewLike(id, likeType, reason) {
  return request.post(`/reviews/${id}/like`, null, { params: { likeType, reason } })
}
