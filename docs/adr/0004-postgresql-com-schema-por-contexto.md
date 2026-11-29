# ADR 0004 — Persistir em PostgreSQL, com um schema por contexto e acesso via JDBC

- **Status:** Proposta
- **Data:** 2026-11-29
- **Decisores:** João Gherardi

## Contexto

Até aqui, Catálogo e Reserva guardam os dados em memória, como previsto nas SPECs 0001 e 0002
enquanto não houvesse decisão sobre banco. Os dados se perdem a cada reinício, e a exclusão mútua
na agenda depende de `synchronized`, que só vale dentro de um processo.

Restrições:

- Os contextos serão extraídos como serviços, e cada serviço deve ser dono dos próprios dados
  (*Database per Service*). A separação precisa existir desde já, para que a extração não exija
  reescrever consultas que cruzam contextos.
- A Reserva tem uma invariante de exclusão mútua — duas reservas confirmadas do mesmo recurso não se
  sobrepõem — que precisa valer com mais de uma instância da aplicação.
- O [ADR 0002](0002-ddd-no-backend.md) deixou em aberto se o domínio ficaria livre de anotações de
  persistência.
- O Outbox transacional ([ADR 0005](0005-rabbitmq-com-outbox-transacional.md)) exige gravar o
  agregado e o evento na mesma transação, no mesmo banco do contexto.

## Decisão

**Banco:** PostgreSQL 17.

**Separação por contexto:** enquanto a aplicação for um monólito, há uma única instância do
PostgreSQL, com um schema por contexto: `catalogo`, `reserva` e `notificacao`. Cada contexto lê e
escreve apenas as tabelas do próprio schema. Não há chave estrangeira, *join* nem *view* entre
schemas. Referências a dados de outro contexto são feitas só pelo identificador.

Na extração de um serviço, o schema dele passa para um banco próprio, sem mudança de modelo.

**Migrations:** Flyway, com os scripts separados por contexto em
`src/main/resources/db/migration/<contexto>/`. Os números de versão são únicos na aplicação inteira,
porque, enquanto ela for uma só, o Flyway mantém um único histórico. Na extração, cada pasta segue
com o serviço.

**Acesso:** Spring JDBC (`JdbcClient`), com SQL escrito à mão nos repositórios da camada
`infrastructure`. O domínio continua sem anotações de persistência, o que fecha a questão deixada em
aberto pelo ADR 0002. Os agregados ganham um método de fábrica `reconstituir`, usado só pelos
repositórios, para recriar o objeto a partir do que está gravado sem repetir as validações de
criação.

JPA foi avaliado e recusado. Para manter o domínio sem anotações seria preciso uma classe de
entidade por agregado e o mapeamento entre as duas, o que dobra o código de persistência. Além
disso, o Outbox e o bloqueio da agenda dependem de SQL específico do PostgreSQL (`FOR UPDATE SKIP
LOCKED`, *advisory locks*, *exclusion constraint*), que seria escrito à mão de qualquer forma.

**Concorrência:**

- **Agenda da Reserva:** a confirmação de uma reserva ocorre em uma transação que obtém dois
  *advisory locks* de transação do PostgreSQL, um pelo recurso e outro pelo solicitante, antes de
  verificar o conflito e o limite de reservas ativas. Uma *exclusion constraint* (`btree_gist`) na
  tabela de reservas impede a sobreposição mesmo que o código deixe passar.
- **Catálogo:** o nome único é garantido por índice único sobre `lower(nome)`. A mudança de estado
  lê o recurso com `SELECT ... FOR UPDATE`.

Os repositórios em memória deixam de ser usados pela aplicação e passam para o código de teste,
onde servem aos testes unitários dos serviços de aplicação.

## Consequências

- Os dados sobrevivem ao reinício, e as invariantes de concorrência valem com várias instâncias.
- A separação por schema torna a extração dos serviços uma mudança de configuração, não de modelo.
- Rodar a aplicação passa a exigir um PostgreSQL. O `docker-compose.yml` sobe um, e os testes de
  integração usam Testcontainers, o que exige Docker na máquina e na CI.
- O SQL escrito à mão é mais código para manter do que o gerado pelo JPA, e erros de mapeamento só
  aparecem nos testes de integração.
- O bloqueio e a *exclusion constraint* são específicos do PostgreSQL. Trocar de banco exigiria
  reescrever essa parte.
- Enquanto houver uma só instância do banco, um contexto *poderia* ler o schema do outro. A regra é
  mantida por revisão de código, não pelo banco.

## Referências

- Chris Richardson, *Microservices Patterns* (2018), cap. 2 — *Database per Service*.
- PostgreSQL, *Explicit Locking — Advisory Locks*:
  <https://www.postgresql.org/docs/17/explicit-locking.html#ADVISORY-LOCKS>
