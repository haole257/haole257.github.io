import request from '@/api/request'

export function getMovies(params) {
  return request.get('/movies', { params })
}

export function getMovieDetail(id) {
  return request.get(`/movies/${id}`)
}
