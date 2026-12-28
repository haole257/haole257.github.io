import request from './request'

/** 当前用户会员等级、积分与最近流水 */
export function getMyMember() {
  return request.get('/member/me')
}
