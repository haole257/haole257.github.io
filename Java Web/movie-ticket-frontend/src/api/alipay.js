import request from '@/api/request'

/** 发起支付宝沙箱支付：返回站内扫码二维码 qrCode（未配密钥时为本地模拟二维码） */
export function createAlipayPay(orderNo) {
  return request.post('/payments/alipay/create', { orderNo })
}

/** 查询支付宝交易状态，成功时后端补偿出票 */
export function queryAlipayPay(orderNo) {
  return request.get(`/payments/alipay/query/${orderNo}`)
}

/** 本地模拟收银台「确认付款」 */
export function mockCashierPay(orderNo) {
  return request.post('/payments/alipay/mock-cashier/pay', { orderNo })
}

/** 当前支付模式信息 */
export function getAlipayConfig() {
  return request.get('/payments/alipay/config')
}
