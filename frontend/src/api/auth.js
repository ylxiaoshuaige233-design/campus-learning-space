import request from './request'

/**
 * 登录。对应后端 POST /api/auth/login。
 * @param {{username: string, password: string}} payload
 * @returns {Promise<{code:number, message:string, data:{token:string, tokenType:string, expiresIn:number, user:object}}>}
 */
export function login(payload) {
  return request.post('/auth/login', payload)
}

/**
 * 获取当前登录用户。对应后端 GET /api/auth/me。
 * 身份完全由请求头中的 JWT 决定，不传任何 userId 参数。
 * @returns {Promise<{code:number, message:string, data:object}>}
 */
export function getMe() {
  return request.get('/auth/me')
}
