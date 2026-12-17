import axios from 'axios'
import { encryptRequest, decryptPayload } from '../utils/crypto'

// 与服务端 CRYPTO_ENABLED 保持一致：开启时全链路（登录/查询/导出/审批/登出）走应用层加密，
// 关闭时不加密、也不发送任何跳过加密的标记。传输机密性靠 TLS，应用层加密只是纵深防御。
const CRYPTO_ENABLED = import.meta.env.VITE_CRYPTO_ENABLED === 'true'

export const userHttp = axios.create({ baseURL: import.meta.env.VITE_USER_BASE || '/user-api' })
export const adminHttp = axios.create({ baseURL: import.meta.env.VITE_ADMIN_BASE || '/admin-api' })

function attach(instance) {
  instance.interceptors.request.use(async (config) => {
    const token = localStorage.getItem('token')
    if (token) config.headers.Authorization = `Bearer ${token}`
    if (!CRYPTO_ENABLED) return config
    // public key cache
    if (!window.__rsaPublicKey) {
      // 公钥接口在服务端加密排除名单内，且用裸 axios 不走拦截器
      const res = await axios.get((config.baseURL || '') + '/api/crypto/public-key')
      window.__rsaPublicKey = res.data?.data?.publicKey
    }
    const { body, headers, aesKey } = await encryptRequest(window.__rsaPublicKey, config.data || {})
    config.data = body
    Object.assign(config.headers, headers)
    config.__aesKey = aesKey
    return config
  })
  instance.interceptors.response.use(async (response) => {
    if (CRYPTO_ENABLED && response.config.__aesKey && response.data?.payload) {
      response.data = await decryptPayload(response.config.__aesKey, response.data.payload)
    }
    return response
  })
}

attach(userHttp)
attach(adminHttp)
