import request from '@/api/request'

/** 领券中心分页（仅发放中且在领取窗口内的券） */
export function getCouponCenter(params) {
  return request.get('/coupons', { params })
}

/** 领取优惠券 */
export function claimCoupon(id) {
  return request.post(`/coupons/${id}/claim`)
}

/** 我的券包（status 可选：0-未使用，1-已使用，2-已过期） */
export function getMyCoupons(status) {
  const params = status === undefined || status === null || status === '' ? {} : { status }
  return request.get('/coupons/my', { params })
}

/** 下单可用券试算：按场次单价 × 座位数计算原价 */
export function getAvailableCoupons(params) {
  return request.get('/coupons/available', { params })
}
