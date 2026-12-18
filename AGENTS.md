# Convenções de design de código

Instruções para agentes que leem, alteram ou revisam código neste repositório. Aplique-as
em toda proposta, implementação e revisão. São **orientações de um guia vivo**, não regras
imutáveis: quando uma delas não fizer sentido no caso concreto, siga a intenção e explique a
decisão.

## Contexto do projeto

**Easy Eats API**: backend do sistema de gestão de restaurante Easy Eats (projeto de faculdade). Cuida
do salão e da cozinha: mesas, comandas (pedidos), vendas (a conta da mesa, da retirada ou do delivery),
pagamentos, caixa, estoque com ficha técnica, catálogo de produtos e preços, usuários e perfis. Também
expõe o cardápio digital público (QR Code), avisa o cliente por WhatsApp e registra dispositivos para
notificação push.

Quem consome a API:

| Consumidor | O que usa |
|---|---|
| Frontend Angular (`Easy-Eats-Frontend`, outro repositório) | Todas as rotas, com o JWT. O `BACKEND_COMPATIBILIDADE.md` do frontend lista tela por rota |
| App mobile (Expo, outro repositório) | Rotas de pedido, mesa e notificação push, pela rede local |
| Cliente do cardápio digital | `/publico/cardapio/**`, sem login |
| `whatsapp-gateway` (Node, nesta pasta) | Recebe as mensagens que a API envia pelo módulo `integracao.whatsapp` |

| Item | Valor |
|---|---|
| Linguagem | Java **21** |
| Framework | Spring Boot **4.1.1** (MVC, Security, Data JPA, Validation, Actuator) |
| Persistência | Hibernate com PostgreSQL; `ddl-auto=update`; Flyway só para ajustes que o Hibernate não faz |
| Autenticação | JWT (jjwt 0.12.6), `Authorization: Bearer`, token de 1 hora |
| Documentação | springdoc (Swagger UI em `/swagger-ui.html`) |
| Bibliotecas | Lombok (`@RequiredArgsConstructor`, `@Data`, `@Slf4j`) |
| Testes | JUnit 5 + `MockMvc` com a cadeia do Spring Security, contra o H2 em memória (profile `test`) |
| Execução | Porta 8080, sem context-path, escutando em `0.0.0.0` |

Pacotes em `src/main/java/com/easyeats/api`:

| Pacote | Conteúdo |
|---|---|
| `controller` | Rotas HTTP. Finas: validam com `@Valid`, delegam ao serviço e escolhem o status |
| `service` | Regra de negócio. Classes concretas, sem interface, `@Transactional` |
| `repository` | Interfaces do Spring Data JPA (`CaixaRepository`, `VendaRepository`...) |
| `entity` | Entidades JPA, enums de domínio e `enums/Role` |
| `dto` e `dto/mapper` | Records de entrada e saída, e mappers escritos à mão (`@Component`) |
| `exception` | `RegraNegocioException`, `RecursoNaoEncontradoException` e o `GlobalExceptionHandler` |
| `security` | `JwtUtil`, `JwtAuthFilter` e `UsuarioAutenticado` |
| `config` | Segurança, CORS, Swagger e `UserDetails` |
| `integracao/whatsapp` | Provedores de WhatsApp (`baileys`, `http`, `log`) e o controller de configuração |

Comandos principais (a partir desta pasta, no CMD ou no PowerShell):

| Ação | Comando |
|---|---|
| Subir a API (precisa de JDK 21 e do Postgres) | `mvnw.cmd spring-boot:run` |
| Rodar os testes (não precisa de Postgres) | `mvnw.cmd test` |
| Gerar o jar sem testes | `mvnw.cmd -DskipTests package` |
| Subir só o banco local | `docker run -d --name ee-db -p 5432:5432 -e POSTGRES_DB=easy_eats -e POSTGRES_USER=easyeats -e POSTGRES_PASSWORD=senha postgres:16.4-alpine` |

O Maven precisa rodar com o **JDK 21**. Com o JDK 17 do `JAVA_HOME`, o build falha com
`release version 21 not supported`. Confira com `java -version`.

### Configuração

1. **Tudo vem de `application.properties`**, com variável de ambiente e valor padrão para uso local:
   `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS` e as `WHATSAPP_*`. O
   padrão do `JWT_SECRET` serve só para desenvolvimento: em produção ele vem do ambiente.
2. **O `JWT_SECRET` é Base64.** Gere com `openssl rand -base64 48`. Valor que não seja Base64 válido
   impede a API de subir.
3. **Chave nova de configuração** entra no `application.properties` com padrão seguro e, se o Docker a
   usa, no `docker-compose.yml` do repositório `Easy-Eats-Docker`.
4. **CORS** (`CorsConfig`) aceita só os métodos `GET`, `POST`, `PUT`, `PATCH`, `DELETE` e `OPTIONS` e só os
   cabeçalhos `Authorization`, `Content-Type` e `Accept`. Cabeçalho novo precisa entrar na lista.
5. **Segredo novo** (token, senha, chave) não vai para arquivo versionado, log, migration nem resposta.
6. **Teste** usa `application-test.properties`: H2 em memória, Flyway desligado, `ddl-auto=create-drop`.

### Entrega

O repositório fica no GitHub, com a branch principal `master`. As entregas são **pull requests**.

1. **Quem faz commit, push e merge é o usuário.** O agente cria a branch e edita os arquivos, **sem
   commitar nem fazer push**, e pergunta antes.
2. **Antes de pedir o PR**, rode `mvnw.cmd test` e diga o resultado.
3. **Rota ou campo que muda** obriga atualizar o `DOCUMENTACAO_*.md` do assunto e, se a tela depende
   dele, avisar o frontend (o `BACKEND_COMPATIBILIDADE.md` de lá).

## Intenção

Toda mudança deve:

1. Facilitar a leitura e a manutenção do código.
2. Reduzir complexidade desnecessária.
3. Melhorar a colaboração entre desenvolvedores.
4. Deixar espaço para a evolução contínua do design.

## Tamanho de PRs

1. **Mudança pequena e focada**: cada PR resolve um problema específico.
2. **Quebrar o que cresceu**: se a entrega ficou grande, divida em partes revisáveis antes de
   seguir.
3. **Revisão como critério**: prefira o recorte que for mais fácil de revisar, entender e corrigir.
4. **API antes das telas**: o endpoint vai em um PR deste repositório e a tela em outro. O frontend e o
   app mobile já em uso não podem quebrar: acrescente campos e rotas em vez de renomear ou remover.

| Evitar | Preferir |
|---|---|
| Um PR que mistura feature, refatoração e correção | Um PR por problema |
| Acumular etapas até "terminar tudo" | Entregar cada etapa funcional separadamente |
| Renomear um campo do JSON que o frontend lê | Acrescentar o campo novo e remover o antigo depois |

## Trabalho iterativo

1. **Incremental**: avance em passos pequenos e verificáveis.
2. **Quando a mudança ficar complexa**:
   1. Extraia a **menor parte funcional possível**.
   2. Deixe-a pronta para o usuário commitar.
   3. Se fizer sentido, sugira um PR.
   4. Continue a partir daí.
3. **Objetivo**: reduzir risco, antecipar feedback e evitar grandes reescritas.

## Arquitetura

O fluxo é Controller → `Service` → `Repository` → entidade. Não há interface de serviço: o controller
depende da classe `Service`. Entidade não sai pela API: o controller devolve `Dto`, montado por um
`Mapper`.

Um recurso novo cria, como em `Mesa`:

| Pacote | Arquivo | Responsabilidade |
|---|---|---|
| `entity` | `<Recurso>` | Entidade JPA (`@Entity`, `@Table(name = "tb_<recurso>")`, `@Data`) |
| `repository` | `<Recurso>Repository` | Interface que estende `JpaRepository` |
| `dto` | `<Recurso>Dto` | `record` com validação (`@NotNull`, `@Positive`) e `@Schema` |
| `dto/mapper` | `<Recurso>Mapper` | `@Component` com `toDto` e `toEntity` |
| `service` | `<Recurso>Service` | Regra de negócio, `@Transactional` (`readOnly = true` nas consultas) |
| `controller` | `<Recurso>Controller` | Rota fina, com `@Tag`, `@Operation`, `@ApiResponse` e `@SecurityRequirement(name = "bearerAuth")` |
| `test/.../integration` | `<Recurso>CadastroTest` | Teste de integração da rota |

1. **Rotas no singular e no padrão REST**: `GET` lista, `GET /{id}` detalha, `POST` cria (201),
   `PUT /{id}` altera, `DELETE /{id}` exclui (204). Ação que não é CRUD usa `POST` ou `PATCH` com o verbo
   (`/vendas/{id}/finalizar`, `/caixa/{id}/fechar`, `/pedido/{id}/status/{status}`).
2. **Lista vazia**: algumas rotas antigas respondem 204 sem corpo (`GET /mesa`). Mantenha o que o frontend já
   espera e não mude o status de uma rota em uso.
3. **Lista que cresce é paginada no banco** e devolve `PaginaDto` (`itens`, `total`, `pagina`, ...). A página
   começa em **0**. Veja `VendaService.listar`.
4. **Injeção pelo construtor**, com `@RequiredArgsConstructor` e campo `private final`. Nunca `@Autowired`
   em campo.
5. **Consulta com parâmetro** (método derivado do Spring Data ou `@Param`), nunca concatenando valor em
   JPQL ou SQL.
6. **`Optional` do repositório**: use `orElseThrow` com `RecursoNaoEncontradoException` e uma mensagem. Evite
   devolver `null` do serviço, como `MesaService.alterar` faz (legado).
7. **Exclusão é lógica** onde já é assim: `Mesa` usa `flativo` com `"S"` ou `"N"`, e a listagem esconde os
   inativos. Consulta nova desses recursos filtra os ativos.
8. **Controller não tem regra.** Conferir perfil, estado da venda, saldo ou estoque é com o `Service`.

### Pedido, venda, caixa e estoque

Os nomes confundem, então guarde: **pedido** é a **comanda** (`/pedido`); **venda** é a **conta** que agrupa
as comandas de uma mesa, de uma retirada ou de um delivery (`/vendas`).

1. **A venda abre sozinha** quando a primeira comanda da mesa ou da retirada é lançada. Ela fica `ABERTA`
   até ser `FINALIZADA` ou `CANCELADA`, e a mesa só fica livre depois disso.
2. **Tipos de venda**: `MESA`, `RETIRADA` e `DELIVERY`. Comanda de retirada não tem mesa (`mesa_id` é
   opcional desde a `V6`).
3. **Status da comanda**: `ABERTO`, `EM_PREPARO`, `FINALIZADO` e `CANCELADO`. Quem muda é
   `PATCH /pedido/{id}/status/{status}`.
4. **O estoque baixa quando a comanda vai para `EM_PREPARO`**, pela ficha técnica (`ProdutoIngrediente`), na
   mesma transação. `Pedido.isEstoqueBaixado` impede baixar duas vezes. Antes, o pedido valida a
   disponibilidade (`EstoqueService.validarDisponibilidade`).
5. **Estoque tem versão** (`@Version`): a edição simultânea responde 409 pelo `GlobalExceptionHandler`.
   A quantidade é decimal desde a `V5`.
6. **Finalizar uma venda exige caixa aberto** e pagamentos que somem **exatamente** o total. Pagamento em
   dinheiro calcula o troco a partir de `valorRecebido`. A parte paga em dinheiro, sem o troco, vira uma
   movimentação `VENDA` no caixa. Só existe um caixa aberto por vez, garantido no banco.
   `Caixa`, `Venda` e `Estoque` têm `@Version`.
7. **Cancelar uma venda** pede o motivo. Devolver itens ao estoque exige a **senha do gerente**
   (`senhaGerente`).
8. **Caixa**: `FUNDO_INICIAL`, `SUPRIMENTO`, `SANGRIA` e `VENDA`. Qualquer perfil abre o caixa e lança
   suprimento. Sangria, fechamento e consultas de histórico são só de Administrador e Gerente.
9. **Dinheiro é `BigDecimal`**, com arredondamento explícito na divisão.
10. **Cardápio digital**: o pedido público cria uma venda `DELIVERY` ou `RETIRADA` com origem
    `CARDAPIO_DIGITAL`. Telefone, endereço e forma de pagamento vêm do cliente: valide tudo.

### Segurança e acesso

1. **Toda rota exige JWT**, exceto as liberadas em
   [SecurityConfig](src/main/java/com/easyeats/api/config/SecurityConfig.java): `/auth/**`,
   `/publico/cardapio/**`, Swagger, Actuator e `/usuarios/**`. Rota pública nova precisa de justificativa no PR.
2. **O login é `POST /auth/login`** com `username` e `password` como parâmetros de formulário, e devolve o
   token em texto. O token carrega as roles (`ROLE_ADMIN`, `ROLE_GERENTE`, `ROLE_FUNCIONARIO`).
3. **Perfis**: `Role` tem `ADMIN`, `GERENTE` e `FUNCIONARIO`. A checagem de Administrador ou Gerente é feita
   **no serviço**, com `UsuarioAutenticado.de(authentication).gestao()`, que lança `AccessDeniedException`
   (403). Exemplos: `CaixaService`, `VendaService` e o `WhatsAppController`. O controller recebe
   `Authentication` e repassa.
4. **Não presuma que a rota está protegida por perfil.** Quase tudo só exige um token válido. Se a regra é
   "só gestão", confira no serviço e escreva o teste do 403.
5. **Nunca registre nem devolva segredo**: JWT, senha, hash, `senhaGerente` e token do WhatsApp não vão para
   log, resposta ou mensagem de erro. Não devolva a entidade `Usuario`.
6. **Senha com BCrypt** (`PasswordEncoder`). Nunca grave senha em texto.

### Erros

O serviço lança uma exceção e o `GlobalExceptionHandler` a converte em `{ "erro": "mensagem" }`. A validação
acrescenta `"campos": ["campo: mensagem"]`. O frontend mostra o `erro` ao usuário.

| Situação | Exceção | Status |
|---|---|---|
| Campo inválido no corpo | anotação no DTO + `@Valid` | 400 (com `campos`) |
| Corpo ou tipo ilegível (texto em número) | Spring | 400 |
| Registro não existe | `RecursoNaoEncontradoException` | 404 |
| Regra de negócio violada | `RegraNegocioException` | 422 |
| Argumento inválido (ex.: mesa duplicada) | `IllegalArgumentException` | 422 |
| Sem permissão de gestão | `AccessDeniedException` | 403 |
| Estoque alterado por outra operação | `ObjectOptimisticLockingFailureException` | 409 |
| Qualquer outra | — | 500, mas veja a nota abaixo |

1. **Para regra de negócio, lance `RegraNegocioException`.** `IllegalArgumentException` também vira 422, mas
   existe por legado (`MesaService`); em código novo prefira a específica.
2. **Exceção sem handler vira 403, não 500.** O Spring redireciona para `/error`, que exige autenticação. O
   frontend trata um 403 com token válido como erro comum. Por isso, exceção nova de negócio precisa de
   handler ou de uma das classes acima.
3. **A mensagem é para o usuário final**: em português, dizendo o que aconteceu e o que fazer
   (`"A mesa tem uma venda aberta e não pode ser excluída"`).
4. **Sem `e.printStackTrace()`**: use o logger (`@Slf4j`).
5. **Validação de formato fica no DTO**; validação que depende do banco fica no serviço.

### Banco de dados e migrations

1. **O Hibernate cria e atualiza tabelas e colunas** (`ddl-auto=update`). Ele **não altera** restrições
   `CHECK`, `NOT NULL` existentes nem apaga coluna. Isso é trabalho de uma migration.
2. **Migration Flyway** em
   [src/main/resources/db/migration](src/main/resources/db/migration), formato
   `V<n>__descricao_em_snake_case.sql`, com a **próxima versão** (hoje a maior é `V6`).
3. **Migration publicada é imutável**: corrija com uma migration nova.
4. **O Flyway roda antes do Hibernate.** Em banco novo as tabelas ainda não existem: proteja o `ALTER` com
   `to_regclass(...)` e `IF EXISTS`, como na `V6`. O teste usa o H2 com o Flyway desligado.
5. **Tabelas das entidades de negócio** levam o prefixo `tb_` e nomes em snake_case (`tb_mesa`). As tabelas
   de usuário (`usuario`, `role`, `usuario_roles`) não têm o prefixo.
6. **Enum gravado como texto** (`EnumType.STRING`): renomear um valor exige migrar os dados.
7. **Migration destrutiva** (`drop`, `delete`, `alter` que perde dado) precisa ser apontada no PR.
8. **O usuário padrão `superadmin`** nasce da `V3`. Não commite senha nova nem a troque por migration.

## Nomenclatura

**Identificadores, mensagens e banco em português.** O código fala a língua do negócio: `listarAtivas`,
`registrarPagamento`, `finalizar`, `ocupacaoMesas`. Termos técnicos e sufixos de camada ficam em inglês
(`Controller`, `Service`, `Repository`, `Dto`, `Mapper`).

1. **Expressar intenção, não implementação**: o nome diz o que o elemento faz e por que existe.
2. **Nunca genérico ou ambíguo**: evite `dados`, `obj`, `lista`, `aux` quando existe um nome do domínio.
3. **Nunca abreviar**, exceto `Dto`, `Id` e as siglas do domínio (`CPF`, `CNPJ`, `PIX`).
4. **Vocabulário fixo**: mesa, pedido (comanda), item do pedido, venda, pagamento, caixa, movimentação,
   suprimento, sangria, produto, preço, categoria, ingrediente, estoque, ficha técnica (`ProdutoIngrediente`).
   Não troque **venda** por **conta** nem **pedido** por **comanda** no código.
5. **Verbos do serviço**: `salvar`, `alterar`, `excluir`, `listar...`, `buscarPorId`, e o verbo da ação quando
   não é CRUD (`abrir`, `fechar`, `finalizar`, `cancelar`).
6. **DTO é `record`** e termina em `Dto` (`MesaDto`). Entrada e saída diferentes ganham nomes próprios
   (`AberturaVendaDto`, `VendaDto`, `VendaResumoDto`).
7. **Teste em português**: `@DisplayName` e nome de método dizem o comportamento.

| Evitar | Preferir |
|---|---|
| `processar()`, `executar()` | `finalizar()`, `registrarPagamento()` |
| `"from Mesa m where m.numero = " + numero` | método derivado `findByNumero(numero)` |
| `throw new RuntimeException("Mesa não existe")` | `throw new RecursoNaoEncontradoException("...")` |
| Devolver `Mesa` (entidade) no controller | Devolver `MesaDto` |

## Testes

Os testes ficam em `src/test/java/com/easyeats/api`, em **JUnit 5**, e são quase todos de integração: sobem o
contexto Spring com o profile `test` (H2 em memória) e chamam a rota com `MockMvc`, **com a cadeia de filtros
do Spring Security**. O JWT é exercitado de verdade. Há uma classe por assunto
(`MesaCadastroTest`, `VendaPagamentoFinalizacaoTest`, `CaixaMovimentacaoTest`).

1. **Teste o que foi alterado**: rota ou regra nova vem com teste do caminho feliz e dos erros esperados,
   conferindo status e a mensagem (`$.erro`, `$.campos`).
2. **Estenda as bases**: `IntegrationTestBase` (e `VendaTestBase`, `CaixaTestBase`). Elas limpam as tabelas
   antes de cada teste, geram o token (`tokenDe`) e trazem helpers como `post`, `put`, `criarMesa`,
   `assertErroValidacao` e `assertRegraNegocio`.
3. **Os testes não são `@Transactional` de propósito**, para exercitar commit e rollback reais dos serviços.
4. **Teste de perfil**: para rota restrita, cubra Administrador, Gerente e Funcionário (200 ou 403).
5. **Nunca use dados reais**; crie com os helpers.
6. **Nunca chame serviço externo de verdade**: com `WHATSAPP_HABILITADO=false` (o padrão), as mensagens
   só vão para o log.
7. **Diga o que não foi verificado**: se não rodou `mvnw.cmd test` ou não testou contra o Postgres real
   (`ddl-auto=update` e Flyway só são exercitados nele), escreva isso no PR.

## Comentários

1. **Código autoexplicativo primeiro**: nomes e estrutura devem dispensar comentários sempre que possível.
2. **Comente o que não for imediatamente claro**, explicando o porquê, não o quê.
3. **Registre decisões importantes**, como a baixa de estoque na mesma transação, o 403 de exceções sem
   handler e as restrições que o Hibernate não migra.
4. **Comentário em português.** `TODO` diz o que falta e quando pode ser removido.
5. **Swagger é documentação de contrato**: `@Operation`, `@ApiResponse` e `@Schema` em português, descrevendo o
   que o frontend precisa saber (status, regra, exemplo).

## Design e melhorias

1. **Atenção ao design**: identifique melhorias possíveis no código que está sendo alterado.
2. **Só no escopo**: aplique apenas melhorias **diretamente relacionadas** à mudança em andamento.
3. **Sem refatoração ampla no meio de uma entrega**. Há legado conhecido que não deve ser corrigido de
   carona:
   - `/usuarios/**` liberado sem login em `SecurityConfig`;
   - `management.endpoints.web.exposure.include=*` (Actuator inteiro exposto), `show-sql=true` e log
     `TRACE` do Spring Security;
   - a chave `spring.jpa.database-plataform` (com erro de digitação, ignorada);
   - `ddl-auto=update` em vez de migrations para tudo;
   - o `TesteSecurityController`, a entidade `StatusPedido` sem uso e o `StatusPedidoEnum` ao lado dela;
   - `spring-boot-starter-flyway` e `-test` declarados duas vezes no `pom.xml`;
   - `MesaService.alterar` devolvendo `null`, e `IllegalArgumentException` como regra de negócio.
4. **Dependência nova é decisão**: antes de adicionar, veja se o Spring ou a JDK resolve.
5. **Fora do escopo, sinalize ao usuário** o problema e a proposta, sem aplicar sem pedido.

## Formatação de código

Não há formatador nem checkstyle no build: siga o que o código já faz.

1. **Indentação de 4 espaços**, chaves na mesma linha, linha de até uns 120 colunas.
2. **Imports explícitos**, sem nome totalmente qualificado no meio do código. Alguns arquivos usam `*`
   (`org.springframework.web.bind.annotation.*`): mantenha o estilo do arquivo.
3. **Lombok** só onde já se usa (`@RequiredArgsConstructor`, `@Data`, `@Slf4j`). DTO é `record`, sem Lombok.
4. **Sem número ou texto solto na regra**: vira constante com nome.
5. **Linha em branco entre blocos**: separe declarações iniciais, condicionais, o passo principal e o
   `return`.
6. **Arquivos em UTF-8**, com acentos corretos nas mensagens.

## Commits e branches

1. **Mensagem de commit em português, no padrão Conventional Commits**, curta e minúscula: `feat: cardápio
   digital com pedido público`, `docs(swagger): documenta caixa`, `fix(rotas): ...`.
2. **Branch a partir de `master`**: `feat/<descricao_em_snake_case>`, `fix/<descricao>` ou
   `docs/<descricao>`. Quando a entrega também muda o frontend, use o mesmo nome nos dois repositórios.
3. **Não commite direto em `master`** nem faça force push.
4. **Não versione** `target/`, `logs/`, `.idea/`, `.vscode/` nem arquivo com credencial real.
5. **O usuário é quem commita, faz push e dá merge.** O agente deixa as alterações prontas e pergunta.

## Evolução deste documento

1. Este guia pode (e deve) ser questionado e será revisado com o tempo.
2. Ao encontrar uma orientação que conflite com o caso real, **aponte o conflito** e sugira o ajuste em vez
   de ignorá-lo em silêncio.

## Checklist rápido

Antes de propor ou concluir uma mudança, verifique:

1. A mudança resolve um problema específico e cabe num PR pequeno? Mantém o frontend e o app funcionando (sem
   renomear nem remover campo ou rota em uso)?
2. O código novo segue Controller → `Service` → `Repository`, com injeção pelo construtor e `Dto` na resposta?
3. A regra de perfil (Administrador ou Gerente) está no serviço, com teste do 403? Rota pública tem
   justificativa? Nenhum segredo vai para log ou resposta?
4. Erros usam `RegraNegocioException` ou `RecursoNaoEncontradoException`, com mensagem em português?
5. Consultas usam parâmetro? Listas que crescem são paginadas (página a partir de 0)? Dinheiro é `BigDecimal`?
6. Mexeu em restrição ou coluna que o Hibernate não migra? Há migration `V<n>__...sql` nova, protegida para
   banco novo? Nenhuma migration antiga foi editada?
7. Mexeu em pedido, venda, caixa ou estoque? A baixa de estoque, o caixa aberto e a senha do gerente continuam
   valendo?
8. Regra nova tem teste de integração? `mvnw.cmd test` passa (com JDK 21)? O que não foi verificado foi dito?
9. O Swagger e o `DOCUMENTACAO_*.md` refletem a mudança?
10. Alguma melhoria saiu do escopo? Sinalize em vez de aplicar.
