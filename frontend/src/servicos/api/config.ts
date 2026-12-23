import axios, { AxiosRequestConfig } from 'axios';
import { clearAuthData, getToken } from '../auth/storage';

const baseURL = process.env.EXPO_PUBLIC_API_URL ?? 'http://127.0.0.1:8080/api';
if (!/^https:\/\//.test(baseURL) && !/^http:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:\d+)?\/api$/.test(baseURL)) {
  throw new Error('Use HTTPS or a local emulator API.');
}

export const api = axios.create({ baseURL, timeout: 15000 });
api.interceptors.request.use(async config => {
  const path = config.url ?? '';
  if (!/^\/(?![\/\\])/.test(path)) throw new Error('Caminho inválido.');
  const publicRoute = path.startsWith('/auth/') ||
    (config.method === 'get' && /^\/(catalogo|estoque|farmacias)(\/|\?|$)/.test(path));
  if (!publicRoute) {
    const token = await getToken();
    if (token) config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(response => response, async error => {
  const status = error.response?.status;
  if (status === 401 && error.config?.headers?.Authorization) await clearAuthData();
  const message = error.response?.data?.message || (status === 401
    ? 'Entre novamente para continuar.'
    : 'Falha na comunicação. Confira seus pedidos antes de repetir uma compra.');
  throw Object.assign(new Error(message), { status });
});

interface ApiResponse<T> {
  success: boolean;
  data: T;
  message?: string;
}

/**
 * Helper para requisições GET
 * Extrai automaticamente o campo 'data' do ApiResponse do backend
 */
export const apiGet = async <T>(url: string, config?: AxiosRequestConfig): Promise<T> => {
  const response = await api.get<ApiResponse<T>>(url, config);
  // Se a resposta tem o campo 'data', extrai ele (ApiResponse)
  // Senão, retorna a resposta diretamente (para compatibilidade)
  const responseData: any = response.data;

  return responseData.data !== undefined ? responseData.data : responseData;
};

/**
 * Helper para requisições POST
 * Extrai automaticamente o campo 'data' do ApiResponse do backend
 */
export const apiPost = async <T>(
  url: string,
  data?: any,
  config?: AxiosRequestConfig
): Promise<T> => {
  const response = await api.post<ApiResponse<T>>(url, data, config);
  const responseData: any = response.data;
  return responseData.data !== undefined ? responseData.data : responseData;
};

/**
 * Helper para requisições PUT
 * Extrai automaticamente o campo 'data' do ApiResponse do backend
 */
export const apiPut = async <T>(
  url: string,
  data?: any,
  config?: AxiosRequestConfig
): Promise<T> => {
  const response = await api.put<ApiResponse<T>>(url, data, config);
  const responseData: any = response.data;
  return responseData.data !== undefined ? responseData.data : responseData;
};

/**
 * Helper para requisições PATCH
 * Extrai automaticamente o campo 'data' do ApiResponse do backend
 */
export const apiPatch = async <T>(
  url: string,
  data?: any,
  config?: AxiosRequestConfig
): Promise<T> => {
  const response = await api.patch<ApiResponse<T>>(url, data, config);
  const responseData: any = response.data;
  return responseData.data !== undefined ? responseData.data : responseData;
};

/**
 * Helper para requisições DELETE
 * Extrai automaticamente o campo 'data' do ApiResponse do backend
 */
export const apiDelete = async <T>(url: string, config?: AxiosRequestConfig): Promise<T> => {
  const response = await api.delete<ApiResponse<T>>(url, config);
  const responseData: any = response.data;
  return responseData.data !== undefined ? responseData.data : responseData;
};

export default api;
