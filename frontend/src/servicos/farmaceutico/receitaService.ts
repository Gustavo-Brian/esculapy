import { apiGet, apiPost } from '../api/config';
import { fromApi, type WireOrder } from '../pedidos/pedidoService';

export async function getPedidosPendentesValidacao() {
  const page = await apiGet<{ content: WireOrder[] }>('/farmaceutico/pedidos/pendentes');
  return page.content.map(fromApi);
}

export async function aprovarReceitaPedido(pedidoId: number) {
  return fromApi(await apiPost(`/farmaceutico/pedidos/${pedidoId}/receita/aprovar`));
}

export async function rejeitarReceitaPedido(pedidoId: number, motivo: string) {
  return fromApi(await apiPost(`/farmaceutico/pedidos/${pedidoId}/receita/rejeitar`, {
    justificativa: motivo,
  }));
}

export default {
  getPedidosPendentesValidacao,
  aprovarReceitaPedido,
  rejeitarReceitaPedido,
};
