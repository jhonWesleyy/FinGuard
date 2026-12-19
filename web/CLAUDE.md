# Painel web (TypeScript)

Regras gerais em `/CLAUDE.md`. Aqui, só o que é específico do front.

- Next.js (App Router) + TypeScript com `strict: true`. Proibido `any`.
- Chamadas à API centralizadas em um único módulo cliente, com tipos
  compartilhados das respostas.
- Token de acesso nunca em `localStorage`; preferir cookie httpOnly.
- Telas do MVP: login, lista de transações com status, detalhe da
  transação, fila de revisão manual.
- Foco em clareza e acessibilidade, não em visual elaborado.

## Identidade visual

Referência de estilo: interfaces utilitárias como a do GitHub (densas,
sóbrias, orientadas a dados). Referência, não cópia: não usar Octicons,
Mona Sans nem o azul do GitHub.

### Princípios
- Informação primeiro: tabelas e listas densas, sem cards decorativos.
- Cor só com significado. A interface é neutra; cor aparece para status,
  ação principal e foco.
- Bordas finas no lugar de sombras. Sombra só em elementos flutuantes
  (menus, modais).
- Modo escuro e claro com a mesma qualidade, via tokens CSS
  (variáveis), nunca cor fixa no componente.

### Tokens
- Fundo escuro: #0f1419 | superfície: #161b22 | borda: #2a313c
- Fundo claro:  #ffffff | superfície: #f6f8fa | borda: #d8dee4
- Texto escuro: #e6edf3 / secundário #8b949e
- Texto claro:  #1f2328 / secundário #59636e
- Destaque (ação principal, links, foco): teal #14b8a6 no escuro,
  #0f766e no claro
- Borda de controle (inputs, selects, checkboxes): #58677e no escuro,
  #7e92a6 no claro. A borda atual continua para divisórias.
- Texto sobre destaque (botão principal): #0f1419 no escuro, #ffffff no claro.
- Status da transação:
  - APROVADA: verde #3fb950 no escuro, #2c8238 no claro
  - EM REVISÃO: âmbar #d29922 no escuro, #936b18 no claro
  - RECUSADA: vermelho #f85149 no escuro, #e31309 no claro
  - PENDENTE: cinza (cor de texto secundário)
- Status nunca depende só da cor: sempre ícone + rótulo (acessibilidade).
- Badges de status são texto colorido sobre o fundo; se ganharem fundo
  próprio, medir o contraste de novo antes de usar.

### Tipografia
- Interface: IBM Plex Sans (400 e 500 apenas).
- Dados (IDs, valores, scores, hashes): IBM Plex Mono.
- Valores monetários alinhados à direita, com tabular-nums.
- Tamanho base 14px, densidade alta.

### Forma
- Raio de borda: 6px (controles), 8px (painéis). Nada de pílulas,
  exceto badges de status.
- Ícones: Lucide, traço 1.5px, 16px.
- Espaçamento em múltiplos de 4px.

### Proibido
- Gradientes, glassmorphism, glow e neon.
- Gradiente roxo-azul e ilustrações genéricas de "fintech".
- Grade de cards idênticos com ícone + número.
- Animações decorativas. Transições só para estado (hover, abrir/fechar),
  até 150ms.
