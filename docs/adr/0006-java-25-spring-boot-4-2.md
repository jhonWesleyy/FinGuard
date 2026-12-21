# ADR-0006: Java 25 e Spring Boot 4.2 no serviço de pagamentos

**Status:** proposta  
**Data:** 2026-12-21

## Contexto
O `CLAUDE.md` do serviço de pagamentos fixava Java 21 e Spring Boot 3. Quando o esqueleto
foi planejado (etapa 2 do roadmap):
- o suporte open source da linha 3.x terminou com o 3.5, em 30/06/2026. Começar um projeto
  novo nela significa não receber correção de CVE sem contrato pago;
- o suporte open source do 4.0 termina em 31/12/2026;
- o 4.2 foi lançado em 30/11/2026, e a versão atual é a 4.2.1. O suporte open source vai até
  31/12/2027 e o comercial até 31/12/2028;
- o JDK instalado na máquina de desenvolvimento é o 25, que é LTS.

As datas vêm de endoflife.date (consultado em 21/12/2026), porque a página do projeto em
spring.io não mostra a tabela de suporte. Conferir de novo antes de aceitar.

## Decisão
O serviço de pagamentos usa **Java 25 (LTS)** e **Spring Boot 4.2**, com a versão exata
fixada no `pom.xml` (hoje `4.2.1`). O `maven-enforcer-plugin` exige o JDK 25 no build, e as
imagens Docker usam `eclipse-temurin:25` (JDK no build, JRE no runtime), para que os testes e
a produção rodem na mesma versão. Atualizações de patch (4.2.x) entram sem novo ADR.

## Alternativas consideradas
- **Spring Boot 3.5 + Java 21:** é o que os documentos diziam, e há mais material de estudo.
  Mas o projeto já nasceria sem suporte open source, e o Testcontainers 1.x que ele gerencia
  tem problemas conhecidos com o Docker Engine 29.
- **Spring Boot 4.0:** o suporte open source acaba dez dias depois desta decisão.
- **Spring Boot 4.2 + Java 21:** funcionaria (o Boot 4 exige Java 17 ou mais), mas obrigaria a
  manter um segundo JDK instalado só para validar a versão de runtime. O 25 também é LTS.

## Consequências
- Fica mais fácil: o projeto começa numa linha com correções de segurança até o fim de 2027.
  O Testcontainers 2.x, gerenciado pelo Boot 4, funciona com o Docker 29.
- Fica mais difícil: há menos tutoriais para o Boot 4 do que para o 3.x, e as mudanças afetam o
  dia a dia:
  - Jackson 3, com pacotes `tools.jackson` em vez de `com.fasterxml.jackson`;
  - starters modulares, como `spring-boot-starter-flyway` e `spring-boot-starter-webmvc`;
  - starters de teste por módulo, como `spring-boot-starter-data-jpa-test`;
  - Spring Framework 7.
- Revisitar: antes de 31/12/2027, atualizar para a linha 4.x vigente. Os outros serviços
  (risco e web) não são afetados.
