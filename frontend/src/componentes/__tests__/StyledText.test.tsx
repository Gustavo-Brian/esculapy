import React from 'react';
import { render } from '@testing-library/react-native';
import { MonoText } from '../StyledText';

it('preserves the child text', () => {
  expect(render(<MonoText>Pedido</MonoText>).getByText('Pedido')).toBeOnTheScreen();
});
