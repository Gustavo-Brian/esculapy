import { apiGet, apiPost, apiPut } from '../api/config';
import type { CarrinhoRequest, Pedido, MeusPedidosResponse } from '../types/api.types';

export type WireOrder = {
  id: number;
  cliente: { id: number; nome: string };
  status: Pedido['status'];
  dataPedido: string;
  valorTotal: number;
  itens: {
    id: number; quantidade: number; precoUnitario: number; produtoNome: string;
    estoqueLojista: { produtoId: number };
  }[];
  receita?: Pedido['receita'];
};

export const fromApi = (order: WireOrder): Pedido => {
  if (!Number.isSafeInteger(order?.id) || !Array.isArray(order.itens) || !order.itens.length ||
      !Number.isFinite(order.valorTotal) || !order.status || !order.dataPedido) {
    throw new Error('Resposta de pedido inválida. Consulte seus pedidos antes de repetir a compra.');
  }
  return {
    id: order.id, numero: String(order.id), status: order.status, total: order.valorTotal,
    valorTotal: order.valorTotal, createdAt: order.dataPedido, updatedAt: order.dataPedido,
    clienteId: order.cliente.id, clienteNome: order.cliente.nome, receita: order.receita,
    itens: order.itens.map(item => ({
      id: item.id, produtoNome: item.produtoNome, quantidade: item.quantidade,
      pedidoId: order.id, produtoId: item.estoqueLojista.produtoId,
      precoUnitario: item.precoUnitario,
      subtotal: Math.round(item.precoUnitario * 100) * item.quantidade / 100,
    })),
  };
};

export async function criarPedido(cart: CarrinhoRequest): Promise<Pedido> {
  return fromApi(await apiPost('/pedidos', {
    enderecoId: cart.enderecoId,
    itens: cart.itens.map(({ estoqueLojistaId, quantidade }) => ({ estoqueLojistaId, quantidade })),
  }));
}

export async function getMeusPedidos(): Promise<MeusPedidosResponse> {
  const page = await apiGet<{ content: WireOrder[]; totalElements: number }>(
    '/pedidos/meus-pedidos?sort=id,desc');
  return { pedidos: page.content.map(fromApi), total: page.totalElements };
}

export async function getDetalhesPedido(id: number) {
  return fromApi(await apiGet(`/pedidos/${id}`));
}

export async function cancelarPedido(id: number) {
  return fromApi(await apiPost(`/pedidos/${id}/cancelar`));
}

export async function uploadReceita(id: number, file: File | FormData) {
  const form = file instanceof FormData ? file : new FormData();
  if (!(file instanceof FormData)) form.append('arquivo', file);
  return fromApi(await apiPost(`/pedidos/${id}/receita`, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  }));
}

export async function getPedidosFarmacia() {
  const page = await apiGet<{ content: WireOrder[] }>('/farmacia-admin/pedidos?sort=id,desc');
  return page.content.map(fromApi);
}

export async function updateStatusPedido(id: number, status: 'CONFIRMADO' | 'EM_PREPARACAO' |
    'PRONTO_PARA_ENTREGA' | 'EM_TRANSPORTE' | 'ENTREGUE') {
  const path = `/farmacia-admin/pedidos/${id}`;
  if (status === 'CONFIRMADO') return fromApi(await apiPost(`${path}/aceitar`));
  return fromApi(await apiPut(`${path}/status`, { status }));
}
