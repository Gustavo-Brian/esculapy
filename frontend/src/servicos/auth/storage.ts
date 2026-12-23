// Credentials live only for this process. Closing the app ends the local session.
import AsyncStorage from '@react-native-async-storage/async-storage';

type Profile = { id: number; email: string; role?: string; tipo?: 'cliente' | 'farmacia' };
let token: string | null = null;
let refresh: string | null = null;
let user: Profile | null = null;
let role: string | null = null;

export async function saveToken(value: string) {
  if (!value) throw new Error('Sessão inválida.');
  user = null;
  role = null;
  token = value;
}
export async function getToken() { return token; }
export async function removeToken() { token = null; }
export async function saveRefreshToken(value: string) { refresh = value; }
export async function getRefreshToken() { return refresh; }
export async function removeRefreshToken() { refresh = null; }
export async function saveUserData(value: Profile) {
  user = value;
  role = value.role ?? value.tipo ?? null;
}
export async function getUserData() { return user; }
export async function removeUserData() { user = null; }
export async function saveRole(value: string) { role = value; }
export async function getRole() { return role; }
export async function removeRole() { role = null; }
export async function isAuthenticated() { return token !== null; }
export async function clearAuthData() {
  token = refresh = role = user = null;
  await AsyncStorage.multiRemove([
    '@esculapi:token', '@esculapi:refresh_token', '@esculapi:user', '@esculapi:role',
    '@esculapi:access_token', '@esculapi:user_data', '@auth:token', '@auth:usuario', '@auth:role',
    '@esculapi:carrinho', '@esculapi:cupom',
  ]);
}
