import axios from 'axios'
import { encryptRequest, decryptPayload } from '../utils/crypto'

const CRYPTO_ENABLED = import.meta.env.VITE_CRYPTO_ENABLED === 'true'

export const userHttp = axios.create({ baseURL: import.meta.env.VITE_USER_BASE || '/user-api' })
export const adminHttp = axios.create({ baseURL: import.meta.env.VITE_ADMIN_BASE || '/admin-api' })

function attach(instance) {
  instance.interceptors.request.use(async (config) => {
    const token = localStorage.getItem('token')
    if (token) config.headers.Authorization = `Bearer ${token}`
    if (!CRYPTO_ENABLED || config.skipCrypto) return config
    // public key cache
    if (!window.__rsaPublicKey) {
      const res = await axios.get((config.baseURL || '') + '/api/crypto/public-key', { skipCrypto: true })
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
