import { ServicoCarrinho } from '../servicos/ServicoCarrinho';
import { ItemCarrinho } from '../tipos/ItemCarrinho';

it('combines repeated selections of the same offer and persists every unit', async () => {
  const cart = new ServicoCarrinho();
  const offer = {
    id: 1, estoqueId: 15, produtoId: 8, nome: 'Gel', preco: 10.07,
    farmacia: 'Exemplo', farmaciaId: 5,
  };
  await cart.adicionarItem(new ItemCarrinho({ ...offer, quantidade: 1 }));
  await cart.adicionarItem(new ItemCarrinho({ ...offer, quantidade: 2 }));
  const restored = new ServicoCarrinho();
  await restored.carregarCarrinho();
  expect(restored.itens).toHaveLength(1);
  expect(restored.quantidadeTotal).toBe(3);
  expect(restored.itens[0].calcularSubtotal()).toBe(30.21);
});
