import request from './request'

export function getMyMessages(params) {
  return request.get('/messages', { params })
}

export function getMyUnreadCount() {
  return request.get('/messages/unread-count')
}

export function markMessageRead(id) {
  return request.patch(`/messages/${id}/read`)
}

export function markAllMessagesRead() {
  return request.patch('/messages/read-all')
}
