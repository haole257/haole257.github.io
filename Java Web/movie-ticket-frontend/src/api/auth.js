import request from '@/api/request'

export function loginApi(data) {
  return request.post('/auth/login', data)
}

export function registerApi(data) {
  return request.post('/auth/register', data)
}

export function logoutApi() {
  return request.post('/auth/logout')
}

export function getProfileApi() {
  return request.get('/user/profile')
}

export function updateProfileApi(data) {
  return request.put('/user/profile', data)
}

export function changePasswordApi(data) {
  return request.put('/user/password', data)
}
