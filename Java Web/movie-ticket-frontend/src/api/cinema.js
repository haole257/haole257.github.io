import request from '@/api/request'

/** 查询营业中的影院列表（公开接口） */
export function getCinemas() {
  return request.get('/cinemas')
}
