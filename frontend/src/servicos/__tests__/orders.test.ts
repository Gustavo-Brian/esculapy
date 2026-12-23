import { getPedidosPendentesValidacao, rejeitarReceitaPedido } from '../farmaceutico/receitaService';
import { apiPost, apiGet } from '../api/config';
import { criarPedido, cancelarPedido, getMeusPedidos, fromApi } from '../pedidos/pedidoService';

jest.mock('../api/config', () => ({ apiGet: jest.fn(), apiPost: jest.fn() }));

const saved = {
  id: 81, status: 'AGUARDANDO_PAGAMENTO' as const, valorTotal: 30.21,
  dataPedido: '2026-01-01T12:00:00', cliente: { id: 7, nome: 'Teste' },
  itens: [{ id: 10, quantidade: 3, produtoNome: 'Gel', precoUnitario: 10.07,
    estoqueLojista: { produtoId: 8 } }],
};

it('sends only the selected offer, address and quantity and uses the server price', async () => {
  jest.mocked(apiPost).mockResolvedValueOnce(saved);
  const response = await criarPedido({ enderecoId: 4, itens: [
    { estoqueLojistaId: 9, produtoId: 8, farmaciaId: 5, precoUnitario: 12, quantidade: 3 },
  ] });
  expect(apiPost).toHaveBeenCalledWith('/pedidos', {
    enderecoId: 4, itens: [{ estoqueLojistaId: 9, quantidade: 3 }],
  });
  expect(response.itens[0].subtotal).toBe(30.21);
  expect(response.total).toBe(30.21);
});

it('maps a Spring page and the original order number', async () => {
  jest.mocked(apiGet).mockResolvedValueOnce({ content: [saved], totalElements: 1 });
  const { pedidos } = await getMeusPedidos();
  expect(pedidos[0]).toMatchObject({ numero: '81', createdAt: saved.dataPedido });
});

it('does not silently accept a malformed response', () => {
  expect(() => fromApi({ ...saved, itens: [] })).toThrow('inválida');
});

it('returns cancellation only after confirmation from the API', async () => {
  jest.mocked(apiPost).mockRejectedValueOnce(new Error('Conflito'));
  await expect(cancelarPedido(81)).rejects.toThrow('Conflito');
  jest.mocked(apiPost).mockResolvedValueOnce({ ...saved, status: 'CANCELADO' });
  expect((await cancelarPedido(81)).status).toBe('CANCELADO');
  expect(apiPost).toHaveBeenLastCalledWith('/pedidos/81/cancelar');
});

it('reads the pharmacist queue and submits a rejection reason under the API field name', async () => {
  jest.mocked(apiGet).mockResolvedValueOnce({ content: [saved] });
  expect((await getPedidosPendentesValidacao())[0].id).toBe(81);
  jest.mocked(apiPost).mockResolvedValueOnce({ ...saved, status: 'CANCELADO' });
  expect((await rejeitarReceitaPedido(81, 'Ilegível')).status).toBe('CANCELADO');
  expect(apiPost).toHaveBeenLastCalledWith('/farmaceutico/pedidos/81/receita/rejeitar', {
    justificativa: 'Ilegível',
  });
});
