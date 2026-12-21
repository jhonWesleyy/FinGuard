# ADR-0007: jakarta.persistence no domínio e porta de repositório

**Status:** proposta  
**Data:** 2026-12-21

## Contexto
O serviço de pagamentos tem as camadas `api`, `domain` e `infra`, e a regra "o domínio não
depende de Spring". As entidades (lojista, e depois cobrança e lançamentos do ledger) precisam
ser persistidas com JPA. Há duas perguntas, e as respostas valem para todos os agregados:
1. A entidade de domínio pode ter as anotações JPA, ou é preciso um modelo separado em `infra`?
2. Como o domínio acessa o repositório sem importar o Spring Data?

## Decisão
**1. Anotações `jakarta.persistence` são permitidas no domínio.** A entidade de domínio é a
própria entidade JPA. A especificação Jakarta Persistence não é Spring. O que continua
**proibido** em `domain` é qualquer import de `org.springframework.*`, incluindo Spring Data
(`Persistable`, `@CreatedDate` etc.), e de `org.hibernate.*`.

O JPA impõe algumas regras à classe, e cada uma tem uma forma de conviver com as invariantes:

| Exigência do JPA | Como convivemos com ela |
|---|---|
| Construtor sem argumentos | Fica `protected` e não é usado pelo código de negócio. Ele não valida nada porque só o Hibernate o chama, ao ler uma linha que o banco já validou. |
| Campos não `final` (o Hibernate preenche por reflexão) | Acesso por campo (`@Id` no campo), sem setters públicos. O estado só muda por métodos de negócio. |
| Entidade identificada pelo id | O UUID é gerado no construtor público, e `equals`/`hashCode` usam só o id, que não muda com o persist. |
| `save()` decide entre INSERT e merge pelo `isNew()` | `@Version Long version`: nulo significa "novo". Sem ele, um id atribuído levaria a SELECT + merge e poderia sobrescrever uma linha existente. |

As invariantes ficam no construtor público e nos métodos de negócio. O banco repete as
regras críticas (`NOT NULL`, `UNIQUE`, `CHECK`) como segunda barreira, que também protege
contra dados gravados fora da aplicação.

**2. Porta de repositório no domínio.** Para cada agregado:
- `domain/<X>Repository`: interface só com os métodos que o negócio usa, com assinaturas
  compatíveis com o Spring Data (ex.: `<X> save(<X>)`, `Optional<<X>> findById(UUID)`);
- `infra/SpringData<X>Repository extends JpaRepository<<X>, UUID>, <X>Repository`: o Spring Data
  implementa os métodos da porta sozinho, sem classe adaptadora.

O código de negócio depende só da porta. Um método que o Spring Data não saiba implementar pela
assinatura ganha um adaptador em `infra`, que implementa a porta explicitamente.

## Alternativas consideradas
- **Modelo de domínio puro + entidade JPA em `infra`, com mapper:** o domínio fica sem nenhuma
  anotação, mas cada agregado passa a ter duas classes e um mapeamento a manter. É muito código
  para um MVP mantido por uma pessoa.
- **Spring Data direto, sem porta:** menos código e o padrão mais conhecido. Mas os serviços que
  usam o repositório importariam `org.springframework.data`, o que exigiria uma camada
  `application` à parte. E todo código poderia chamar `delete*`/`saveAll`, inclusive no ledger,
  cujos lançamentos só podem ser incluídos, nunca apagados.
- **`Persistable` no lugar do `@Version`:** também resolve o `isNew()`, mas é uma interface do
  Spring Data dentro do domínio.

## Consequências
- Fica mais fácil: uma classe por agregado. O domínio expõe só as operações permitidas, por
  exemplo nenhum `delete` no ledger. Testes de regra de negócio podem usar um fake em memória
  da porta, sem Spring.
- Fica mais difícil: o domínio carrega restrições do JPA (construtor `protected`, campos não
  `final`), que precisam ser explicadas e respeitadas. As assinaturas da porta seguem as
  convenções do Spring Data. A regra "sem `org.springframework` no domínio" depende de revisão;
  nada a verifica automaticamente.
- Revisitar: um teste de arquitetura (ex.: ArchUnit) para fazer a regra de imports valer no
  build. Ou separar o modelo, se as restrições do JPA começarem a distorcer o domínio.
