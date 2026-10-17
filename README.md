# FinControl

Aplicação pessoal de gestão financeira em Java 17, Spring Boot e PostgreSQL.
Interface web em português para contas, lançamentos e investimentos, integração pessoal com
Meu Pluggy e PWA instalável no Android. A conexão bancária exige sua configuração e consentimento;
a instalação no telefone exige acesso seguro ao servidor, conforme as instruções abaixo.

## O que já pode ser usado

- contas bancárias;
- categorias de receita e despesa;
- transações manuais;
- filtro de transações por período;
- PostgreSQL com migrações Flyway;
- validação dos dados e respostas padronizadas de erro.
- dashboard com saldo consolidado, receitas, despesas e resultado mensal;
- edição e exclusão pela interface, com confirmação e proteção de vínculos;
- busca por descrição, filtros por mês, conta e tipo;
- comparação de receitas/despesas e distribuição de gastos por categoria;
- interface responsiva e compacta, com tema Sistema/Claro/Escuro escolhido em **Mais opções** (salvo no aparelho),
  edição por folha inferior no celular (toque na linha do lançamento para editar), sem dependências de CDN, Node ou React;
- execução em segundo plano com Docker Compose e dados persistentes em volume.
- carteira de investimentos com cadastro, edição, exclusão, alocação e resultado simples;
- sincronização manual com Meu Pluggy, sem duplicar registros importados;
- navegação Android com Visão geral, Lançamentos e Mais opções, gesto lateral e instalação como PWA pelo Chrome.
- visual com azul-marinho, verde-lima, categorias em cards coloridos e lançamentos recentes retráteis;
- login pessoal com senha protegida por BCrypt, sessão no servidor e proteção CSRF.
- lançamentos programados com recorrência mensal ou anual, projeção de saldo e alerta de comprometimento;
- despesas no crédito ou débito, lançamentos para meses futuros e cartões/faturas lidos diretamente do Meu Pluggy,
  com cada fatura contando como despesa no mês em que fecha.

## Abrir e usar

Na pasta do projeto, execute:

```bash
bash start.sh
```

O script executa os testes, empacota a aplicação e inicia os containers. Depois abra
**http://localhost:8080** em seu navegador. Você pode fechar o terminal após o comando terminar.
Na primeira execução, Maven e Docker precisam de internet para baixar dependências e a imagem Java.

Antes de acessar seus dados, configure o login pessoal em um terminal interativo:

```bash
python3 scripts/setup_auth.py
bash start.sh
```

O assistente pede usuário e senha com entrada oculta. Sem essa configuração, a aplicação inicia,
mas permanece bloqueada: não há senha padrão. Se já configurou o acesso, basta entrar.

1. Em **Contas**, crie sua conta com o saldo anterior aos lançamentos que vai registrar.
2. Em **Categorias**, utilize as categorias iniciais ou crie as suas próprias.
3. Clique em **Novo lançamento**, informe valor, data de lançamento/pagamento, conta e categoria.
   Para despesas, escolha débito ou crédito. Compras de cartões conectados ao Meu Pluggy não precisam
   ser lançadas: a fatura vem da instituição.
4. Marque **lançamento programado** para valores futuros e escolha se ele se repete mensal ou anualmente.
   Programados não alteram o saldo atual.
5. Em **Mais opções → Meu Pluggy**, sincronize contas correntes, movimentações bancárias, cartões e investimentos autorizados.
   Use o seletor de mês para consultar as faturas daquele período.
6. Edite ou exclua pelo ícone ao lado do registro. Exclusões recalculam os totais correspondentes.

A **Visão geral**, **Lançamentos** e filtros consideram somente contas correntes.
Poupança, investimentos, dinheiro e outros tipos permanecem preservados no banco, mas ficam ocultos.
Novos cadastros e sincronizações também aceitam apenas contas correntes. O saldo atual é a soma
das contas correntes de todos os bancos. O módulo de investimentos permanece no código e no banco,
mas sua interface está temporariamente oculta.

O menu principal mostra apenas **Visão geral**, **Lançamentos** e **Mais opções**. Contas correntes,
Categorias, Meu Pluggy e Instalar aplicativo ficam em Mais opções. No celular, também é possível
deslizar horizontalmente entre os três destinos principais.

O saldo atual de uma conta manual inclui receitas e despesas no débito não programadas até hoje.
Despesas no crédito, lançamentos programados e datas futuras não alteram esse saldo. Na projeção,
o débito não é subtraído novamente porque já saiu do saldo; crédito e valores programados são
considerados no mês escolhido.

Os dados ficam no PostgreSQL local e sobrevivem à reinicialização.
O modo Docker continua publicando a aplicação e o banco somente em `127.0.0.1`.
A autenticação não substitui HTTPS, proteção do servidor e backups; não publique a porta diretamente.

## Acesso pessoal e autenticação

O FinControl usa Spring Security e **um único proprietário**. Todos os dados existentes continuam
pertencendo a esse espaço pessoal; não há cadastro público, múltiplos usuários ou recuperação por e-mail.

- `scripts/setup_auth.py` define ou substitui o usuário e a senha; não altera os dados financeiros.
- O usuário aceita de 3 a 80 letras ASCII, números, ponto, hífen, `_` e `@`.
- A senha exige pelo menos 12 caracteres e no máximo 72 bytes UTF-8. Use uma senha longa e exclusiva.
- O assistente grava apenas o hash BCrypt (custo 12), preserva as variáveis Pluggy e mantém `.env`
  com permissão `0600`, fora do Git. Nunca envie senha, hash, cookies ou segredos pelo chat.
- `FINCONTROL_USERNAME` e `FINCONTROL_PASSWORD_HASH` configuram o acesso. Ambos ausentes mantêm
  a API bloqueada; configuração parcial ou hash inválido impede a inicialização, sem liberar os dados.
- A sessão fica no servidor, expira após 30 minutos sem atividade e é invalidada ao sair ou reiniciar
  a aplicação. Cookies usam `HttpOnly` e `SameSite=Lax`; senha e sessão não vão para `localStorage`.
- Operações de escrita, login e logout exigem CSRF. A sessão e o token são renovados no login.
- Há limite de 10 tentativas de login por minuto por IP observado pelo servidor. É uma proteção
  básica em memória, não substitui controles de um futuro proxy ou MFA.
- Sair remove também os dados renderizados e os formulários. Se a conexão falhar, a saída permanece
  pendente neste navegador até conseguir encerrar a sessão no servidor.

Para trocar uma senha esquecida, execute o mesmo assistente e reinicie com `bash start.sh`.
Quem administra o computador, o Docker ou `.env` pode redefinir esse acesso: proteja o sistema operacional.
O assistente exige o JAR atualizado em `target`; em um clone novo, rode `mvn --batch-mode package` primeiro.

Em uma futura instalação **HTTPS**, configure `FINCONTROL_SECURE_COOKIE=true` para que o cookie só
seja enviado por HTTPS. Em `http://localhost:8080`, mantenha `false`. A publicação requer configurar
e validar também TLS, proxy, restrição de rede e backups; nada foi publicado automaticamente.

Fluxo da API (mesma origem):

1. `GET /api/auth/status` informa se o acesso está configurado e se há sessão, sem retornar segredos.
2. `GET /api/auth/csrf` retorna `headerName` e `token`; preserve o cookie recebido.
3. `POST /api/auth/login`, com `application/x-www-form-urlencoded`, recebe `username` e `password`
   e exige o cabeçalho CSRF. Credenciais incorretas retornam 401; excesso de tentativas, 429.
4. Após o login, obtenha um **novo** token CSRF e preserve o novo cookie de sessão.
5. Envie o cookie nas APIs financeiras e o cabeçalho CSRF em POST, PUT e DELETE.
6. `POST /api/auth/logout`, com CSRF, invalida a sessão. GET não realiza logout.

As APIs financeiras exigem o proprietário autenticado, inclusive a sincronização Pluggy.
Sem sessão, leituras retornam 401; requisições sem CSRF válido podem retornar 403 antes da autenticação.
Página inicial, estilos, scripts e ícones são públicos, mas não contêm dados financeiros.

Para iniciar novamente uma versão já construída:

```bash
docker compose --profile app up -d --wait
```

Para parar sem apagar dados:

```bash
docker compose --profile app stop
```

Para verificar execução e logs:

```bash
docker compose --profile app ps
docker compose logs --tail=100 app
```

Os containers têm `restart: unless-stopped`: voltam quando o Docker inicia, salvo se foram parados
explicitamente. Não execute `docker compose down -v`: isso apaga o volume do banco.

## Backup

Exporte o banco antes de mudanças importantes (o arquivo contém seus dados financeiros):

```bash
docker compose exec -T postgres pg_dump -U fincontrol -d fincontrol -Fc > fincontrol-backup.dump
```

Guarde o arquivo em local seguro e fora do Git. A restauração deve ser feita em um banco vazio e
validada antes de substituir o banco em uso.

## Requisitos

- Java 17 ou superior;
- Maven 3.6.3 ou superior;
- Docker com Docker Compose.
- Python 3 para os assistentes locais e os testes HTTP;
- Node.js 22 ou superior, apenas para executar os testes JavaScript (não necessário para usar o app).

No Ubuntu:

```bash
sudo apt update
sudo apt install openjdk-17-jdk maven docker.io docker-compose-v2
```

## Desenvolvimento

Caso o container da aplicação já esteja usando a porta 8080, pare-o antes de executar pelo Maven:

```bash
docker compose --profile app stop app
```

```bash
docker compose up -d
mvn spring-boot:run
```

O PostgreSQL do Docker é exposto na porta `5433` para não conflitar com uma
instalação local do PostgreSQL na porta padrão `5432`.

A interface e a API estarão disponíveis em `http://localhost:8080`. Nesse modo, mantenha
o terminal aberto; `Ctrl+C` para a aplicação. Depois de editar o código, reinicie pelo Maven
ou execute `bash start.sh` para reconstruir a versão Docker.
O Maven não carrega `.env` automaticamente: forneça as variáveis de autenticação no ambiente
do processo ou use Docker Compose. Sem elas, a tela de configuração é exibida e a API fica bloqueada.

Nas contas manuais, o campo `currentBalance` enviado ao criar ou atualizar uma conta representa o saldo inicial.
O saldo retornado pela API é calculado como saldo inicial mais receitas menos despesas no débito,
considerando apenas lançamentos não programados com data até hoje.
O campo adicional `openingBalance` nas respostas expõe o saldo inicial original; use esse campo
ao preencher a edição de uma conta. Não reutilize o saldo calculado como saldo inicial.
Nas contas Pluggy, `currentBalance` é o saldo informado pelo banco e `openingBalance` é `null`.
Não somamos novamente as transações importadas a esse saldo. O nome exibido pode ser personalizado
em **Mais opções → Contas correntes**. Esse apelido fica separado dos dados bancários e não é
substituído por novas sincronizações do Meu Pluggy.

## Arquitetura

Monólito organizado por domínio: `account`, `category`, `transaction` e `investment` contêm controllers REST,
services transacionais, repositories JPA, entidades e DTOs. `shared` centraliza os erros HTTP.
O Flyway versiona o esquema PostgreSQL. Valores monetários são `BigDecimal`, com duas casas decimais.
`pluggy` separa configuração, cliente HTTP, sincronização em segundo plano e persistência transacional.
Todas as páginas remotas são obtidas antes da gravação; falhas impedem uma importação parcial.
`auth` concentra configuração de segurança, sessão, CSRF, limite de tentativas e geração local do hash.
A autenticação é por cookie de sessão, sem JWT e sem adicionar tabelas ou serviços externos.

O Spring Boot serve `static/index.html`, CSS e JavaScript na mesma origem da API.
A interface usa `fetch`, estados de carregamento/erro e formulários nativos do navegador;
o PostgreSQL é a fonte dos dados, não o armazenamento do navegador. Não há microserviços.
`styles.css` é a única folha de estilos: tokens de cor (com modo escuro via `prefers-color-scheme`),
layout, componentes e telas. `auth.js` cuida da tela de acesso e do ciclo da sessão.
O service worker armazena somente a estrutura visual: respostas da API usam `no-store` e não
entram no Cache Storage. Sem conexão, a interface avisa que os dados estão indisponíveis.

## Planejamento mensal e cartões sincronizados

A **Visão geral** mostra saldo atual, saldo final projetado, o indicador de comprometimento e três
cards selecionáveis: entradas programadas, despesas programadas e faturas de cartão.
Cada card mostra o que compõe o total no mês. A visão usa somente contas correntes e calcula:

```text
saldo atual de todas as contas correntes
+ entradas programadas
- despesas programadas
- faturas de cartão do mês ainda a pagar
= saldo final projetado
```

O gasto no crédito é medido pelas faturas dos cartões; não existe mais o card de despesas gerais e compras
no crédito digitadas como lançamento não são somadas de novo. Despesas no débito ficam visíveis nos
lançamentos, mas não entram no indicador: seu efeito já está contido no saldo atual.

**Faturas de cartão** vêm do Meu Pluggy e contam como despesa no **mês em que a fatura fecha**
(por exemplo, uma fatura que fecha em 28/10 e vence em 05/11 é despesa de outubro). Todas as faturas
do mês entram no total de gastos do indicador. No saldo projetado, uma fatura fechada cujo vencimento
já passou não é subtraída de novo, porque o pagamento já saiu da conta corrente; as demais são.

Um lançamento importado pode ser validado como despesa no crédito e assimilado a uma despesa
programada já cadastrada. O lançamento bancário continua visível, mas deixa de entrar em
o total de despesas, evitando duplicidade com o valor programado. O FinControl guarda a descrição
normalizada e o valor da cobrança; novas importações exatamente iguais são assimiladas
automaticamente. Se o valor ou a descrição mudarem, a associação precisa ser validada novamente.

Em **Mais opções → Cartões**, o FinControl exibe os cartões conectados no Meu Pluggy e, para o mês
selecionado, a fatura que fecha nele: valor, fechamento, vencimento, limite disponível e as compras.
Não existe cadastro manual de cartão: cartões, faturas e compras são somente leitura e vêm da
instituição. Faça alterações no banco/cartão e sincronize novamente.

- **Fatura fechada / aberta:** a instituição retornou a fatura (`GET /bills`); valor, fechamento e vencimento
  são os dela. Cada compra de `/v2/transactions` é ligada à fatura por `creditCardMetadata.billId`. O endpoint
  `/bills/{id}/transactions` não é usado: no Meu Pluggy ele responde 403 e derrubava toda a sincronização.
- **Fechamento estimado:** se a instituição não informa `billClosingDate`, usa-se a data da última compra
  ligada à fatura (nunca depois do vencimento).
- **Compras pendentes:** compras recentes que ainda não pertencem a uma fatura são atribuídas ao próximo
  fechamento, projetado pelo dia do último fechamento real (ou pela previsão da Pluggy). O valor é a
  soma dessas compras e pode mudar até a instituição publicar a fatura.

- **Compras parceladas:** cada parcela traz número e total (`installmentNumber/totalInstallments`). Alguns
  bancos não listam as parcelas futuras nem a do ciclo corrente, e a fatura ficava abaixo do valor real.
  Para cada compra parcelada, o FinControl projeta as parcelas que faltam depois da última listada, com o
  mesmo valor, nas faturas seguintes. Elas aparecem marcadas como "prevista" e somem sozinhas quando o banco
  passa a listar a parcela real. Compras com a mesma descrição e valores diferentes, números de parcela
  repetidos, parcelas já listadas com outra descrição ou última parcela anterior à fatura anterior não são
  projetadas, para evitar valores inventados.
- **Total inconsistente:** quando a instituição informa um total de fatura menor que R$ 1,00 mas há compras
  no ciclo, o valor exibido é a soma das compras e parcelas previstas (marcado como estimado).

- **Estornos e créditos:** todo crédito do cartão que não seja pagamento da fatura (estorno, tarifa estornada,
  crédito de parcelamento, reembolso de lojista) entra como valor negativo na fatura; assim a soma das compras
  bate com o total da instituição. Quando a primeira parcela de uma compra parcelada é estornada, as demais
  parcelas que o banco ainda lista como futuras são removidas.
- **Compras manuais:** o Open Finance pode demorar a informar compras recentes (ou nunca informar parcelas
  antigas). Em **Cartões → fatura → Adicionar compra que o banco não informou**, lance a compra (valor da
  parcela, número de parcelas e mês da fatura em que fecha). As parcelas vão para as faturas seguintes, ficam
  marcadas como "manual", somam ao total da fatura e não são apagadas pela sincronização. Se o banco passar a
  listar a compra, exclua o lançamento manual (`DELETE /api/card-charges/{id}?series=true|false`;
  `POST /api/card-charges` cria).
- **Retirar da fatura:** qualquer compra da fatura (importada ou manual) pode ser retirada pelo ícone ao lado
  dela, por exemplo uma compra estornada que o banco ainda lista. Ela continua visível, riscada, deixa de
  somar no total e a escolha sobrevive às sincronizações (`PATCH /api/card-charges/{id}/excluded?value=true|false`).
- **Pendências:** ao fim de cada sincronização, cada compra manual é comparada com as importadas do mesmo
  cartão (mesmo valor e data com até 1 dia de diferença). Pares parecidos aparecem em **Mais opções →
  Pendências**: aprovar descarta a compra manual (vale a importada); reprovar mantém as duas, e o par não é
  sugerido de novo (`GET /api/card-charge-matches`, `POST .../{id}/approve` e `POST .../{id}/reject`).
- **Atualização dos dados:** o FinControl só lê o que o Meu Pluggy já coletou do banco. O conector Meu Pluggy
  recusa atualização pela API (`MeuPluggy item cant be updated`) e, nesta conta, os itens não têm sincronização
  automática agendada (`nextAutoSyncAt` vazio): só mudam quando a conexão é atualizada no próprio Meu Pluggy.
  Por isso cada cartão mostra quando os dados do banco foram atualizados e a data da última compra importada;
  compras posteriores a isso não existem para o FinControl e a fatura aparece menor que a do banco. Atualize a
  conexão em meu.pluggy.ai e sincronize de novo.

Limitação: algumas instituições só disponibilizam faturas fechadas pelo Open Finance. Nesse caso,
as compras do ciclo atual aparecem como pendentes até a fatura definitiva.

Lançamentos programados podem não se repetir, repetir mensalmente ou anualmente. Toda nova
recorrência exige uma data final. A data inicial define o primeiro mês e o dia das ocorrências;
em meses mais curtos, usa-se o último dia válido. Registros recorrentes criados em versões antigas
sem término continuam compatíveis, mas passam a exigir a data final quando forem editados.

O indicador de comprometimento usa `despesas programadas + faturas de cartão do mês`, dividido pelas
entradas programadas do mês:

- abaixo de 70%: verde, informa quanto falta para amarelo e vermelho;
- de 70% até antes de 75%: amarelo, informa quanto falta para vermelho;
- 75% ou mais: vermelho, informa quanto ultrapassou o limite vermelho;
- sem entradas programadas e com gastos: pede uma entrada para permitir a comparação.

Endpoints principais: `GET/POST /api/transactions`, `PUT/DELETE /api/transactions/{id}`,
`GET /api/credit-cards?month=AAAA-MM` (somente leitura) e
`GET /api/planning/summary?month=AAAA-MM` (inclui `cardBills` e `cardBillItems`). Parâmetros antigos
`accountType` e `accountId` do resumo são aceitos por compatibilidade, mas a visão geral sempre
considera todas as contas correntes.

## Testes e CI/CD

```bash
mvn test
mvn --batch-mode verify
node scripts/frontend_test.cjs
python3 scripts/integration_test.py
python3 scripts/smoke_test.py
```

`integration_test.py` exige o JAR atualizado e PostgreSQL disponível. Inicia e encerra uma instância
temporária em `127.0.0.1:18080`, com usuário e senha aleatórios apenas no processo, sem alterar `.env`
e sem credenciais Pluggy. Verifica login, bloqueio de acesso, CSRF, cookies e invalidação da sessão,
e executa o smoke test. Usa `DB_URL` quando definido, ou o banco local na porta 5433.

`smoke_test.py` exige a aplicação em execução e pede o login pelo terminal com senha oculta.
Em CI, recebe `FINCONTROL_TEST_USERNAME` e `FINCONTROL_TEST_PASSWORD` somente no ambiente temporário.
Ele verifica a página inicial e,
pela API real, criação, atualização, exclusão, cálculos de saldo, filtros, precisão monetária,
categorias duplicadas e proteção de vínculos. Cria registros temporários com nomes únicos e
remove apenas esses registros ao terminar. Os testes unitários não dependem do banco.
Também verifica CRUD e cálculos de investimentos, status de configuração Pluggy e arquivos PWA.
Os testes Pluggy usam um servidor HTTP simulado: autenticação, paginação, interpretação de valores,
erros, idempotência e conciliação. Não usam credenciais nem comprovam conexão com um banco real.
Os testes JavaScript verificam encerramento de sessão, respostas atrasadas, reconexão, estrutura
da visão geral e contraste das combinações centrais do tema. Usam um substituto mínimo de DOM, não um navegador.

O workflow CI roda `mvn verify`, os testes JavaScript e os testes HTTP autenticados com PostgreSQL isolado no GitHub Actions,
e publica o JAR como artefato. O workflow Release gera uma GitHub Release com o JAR quando
uma tag `v*` é enviada. Isso não faz deploy em um servidor de produção.

## Exemplos

Os comandos abaixo são modelos de requisição **após autenticar** pelo fluxo descrito acima.
`FINCONTROL_COOKIE` representa `JSESSIONID=valor_da_sessao` e `FINCONTROL_CSRF` é o token recebido
**depois** do login. O navegador gerencia isso automaticamente; em um cliente HTTP, preserve
os cookies e envie o token nas escritas. Não salve esses valores no repositório nem os compartilhe.
Para testar o fluxo completo sem manipular cookies manualmente, use `python3 scripts/smoke_test.py`.

Criar conta:

```bash
curl -X POST http://localhost:8080/api/accounts \
  -b "$FINCONTROL_COOKIE" -H "X-CSRF-TOKEN: $FINCONTROL_CSRF" \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "Conta principal",
    "institution": "Meu banco",
    "type": "CHECKING",
    "currentBalance": 0
  }'
```

Criar categoria:

```bash
curl -X POST http://localhost:8080/api/categories \
  -b "$FINCONTROL_COOKIE" -H "X-CSRF-TOKEN: $FINCONTROL_CSRF" \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "Alimentação",
    "type": "EXPENSE",
    "color": "#F97316"
  }'
```

Para criar uma transação, substitua os identificadores pelos valores retornados nas requisições anteriores:

```bash
curl -X POST http://localhost:8080/api/transactions \
  -b "$FINCONTROL_COOKIE" -H "X-CSRF-TOKEN: $FINCONTROL_CSRF" \
  -H 'Content-Type: application/json' \
  -d '{
    "accountId": "UUID_DA_CONTA",
    "categoryId": "UUID_DA_CATEGORIA",
    "description": "Mercado",
    "amount": 149.90,
    "type": "EXPENSE",
    "occurredOn": "2026-10-10",
    "scheduled": false,
    "recurrence": "NONE",
    "recurrenceEndOn": null,
    "paymentMethod": "CREDIT",
    "creditCardId": null,
    "matchedScheduledTransactionId": null
  }'
```

`paymentMethod` aceita `DEBIT` ou `CREDIT` em despesas e `NONE` em receitas. `recurrence` aceita
`NONE`, `MONTHLY` ou `YEARLY`; uma recorrência diferente de `NONE` exige `scheduled: true` e
`recurrenceEndOn` igual ou posterior à primeira ocorrência.
`creditCardId` deve ser `null`: o vínculo com cartão existe apenas em registros antigos. Datas futuras são aceitas.
`matchedScheduledTransactionId` é usado somente ao editar um lançamento importado classificado
como despesa no crédito e deve apontar para uma despesa programada manual.

Listar as transações do mês:

```bash
curl -b "$FINCONTROL_COOKIE" 'http://localhost:8080/api/transactions?start=2026-09-01&end=2026-09-30'
```

## Atualização e exclusão

Os recursos podem ser atualizados com `PUT /api/accounts/{id}`,
`PUT /api/categories/{id}` e `PUT /api/transactions/{id}`, usando o mesmo corpo
das respectivas criações. Para exclusão, use `DELETE` nos mesmos caminhos.

Exemplo de atualização de transação:

```bash
curl -X PUT http://localhost:8080/api/transactions/UUID_DA_TRANSACAO \
  -b "$FINCONTROL_COOKIE" -H "X-CSRF-TOKEN: $FINCONTROL_CSRF" \
  -H 'Content-Type: application/json' \
  -d '{
    "accountId": "UUID_DA_CONTA",
    "categoryId": "UUID_DA_CATEGORIA",
    "description": "Mercado semanal",
    "amount": 170.50,
    "type": "EXPENSE",
    "occurredOn": "2026-10-10",
    "scheduled": true,
    "recurrence": "MONTHLY",
    "recurrenceEndOn": "2027-10-10",
    "paymentMethod": "CREDIT",
    "creditCardId": null
  }'
```

Uma conta ou categoria com transações vinculadas não pode ser excluída. Exclua ou
mova as transações primeiro.

## Categorias e regras automáticas

A migração V4 inclui 12 categorias de despesas (Alimentação, Supermercado, Moradia, Contas de
consumo, Transporte, Saúde, Educação, Lazer, Compras, Assinaturas, Impostos e tarifas, Outras
despesas) e 4 de receitas (Salário, Trabalho extra, Rendimentos, Outras receitas). Categorias
existentes com o mesmo nome/tipo são preservadas. Você pode editar nomes e cores ou criar outras.

Em **Categorias → Nova regra**, informe um trecho específico do estabelecimento e a categoria:
por exemplo, `PADARIA CENTRAL` → `Alimentação`. Também há um botão de regra ao lado de cada
lançamento, que preenche sua descrição para você ajustar antes de salvar.

- As regras ignoram maiúsculas, acentos e pontuação e combinam palavras/frases inteiras.
- A frase mais longa tem prioridade. Uma regra de despesa não classifica receitas.
- Novos lançamentos manuais sem categoria e importações Pluggy sem categoria usam essas regras.
- Uma categoria já atribuída é preservada, inclusive nas próximas sincronizações.
- Use **Aplicar aos sem categoria** para preencher o histórico disponível.
  Isso é uma ação explícita, não executada na inicialização; não altera valores nem saldos.
- Não há classificação por IA ou palpites sobre estabelecimentos desconhecidos. Sem regra
  correspondente, o lançamento continua sem categoria para sua revisão.
- Editar/excluir uma regra não reclassifica o histórico. Categorias com regras vinculadas
  não podem ser excluídas nem mudar entre receita/despesa até que as regras sejam removidas.

API: `GET/POST /api/category-rules`, `PUT/DELETE /api/category-rules/{id}` e
`POST /api/category-rules/apply` (retorna `categorized`, a quantidade preenchida).
POST/PUT recebem `{"pattern":"PADARIA CENTRAL","categoryId":"UUID_DA_CATEGORIA"}`.
Regras com o mesmo trecho normalizado e tipo retornam HTTP 409; edite a existente.

## Investimentos

O domínio de investimentos continua implementado e seus dados foram preservados, mas a entrada de
navegação está temporariamente oculta. A API e a sincronização continuam disponíveis para uma futura
reativação. Cada posição guarda valor atual total e, quando conhecido, o total aplicado.

- Resultado simples = valor atual menos valor aplicado.
- Percentual = resultado / valor aplicado × 100; fica indisponível quando o aplicado é zero.
- Quando o custo é desconhecido, não inventamos resultado: aparece como não informado.
- Os totais de resultado consideram somente posições com custo conhecido.
- Não é rentabilidade anualizada, cotação em tempo real nem cálculo de dividendos, impostos ou operações.
- Cadastrar uma posição não debita uma conta. A carteira fica separada do saldo bancário.
  Não duplique manualmente uma posição que será importada.

Endpoints: `GET /api/investments`, `POST /api/investments`,
`PUT /api/investments/{id}` e `DELETE /api/investments/{id}`.
POST e PUT usam o mesmo formato:

```bash
curl -X POST http://localhost:8080/api/investments \
  -b "$FINCONTROL_COOKIE" -H "X-CSRF-TOKEN: $FINCONTROL_CSRF" \
  -H 'Content-Type: application/json' \
  -d '{"name":"CDB reserva","code":"","institution":"Meu banco","type":"FIXED_INCOME","quantity":null,"investedAmount":1000,"currentValue":1050,"referenceDate":"2026-09-03"}'
```

Tipos: `FIXED_INCOME`, `EQUITY`, `ETF`, `MUTUAL_FUND`, `SECURITY`, `COE`, `OTHER`.
As respostas acrescentam `gain`, `returnPercentage`, `source` e `syncedAt`.

## Configurar o Meu Pluggy gratuito

O fluxo pessoal usa o conector **MeuPluggy (200)**, não a contratação de conectores bancários
diretos. Segundo o [projeto oficial](https://github.com/pluggyai/meu-pluggy), a leitura pessoal
continua disponível após o período de teste; o provedor atualiza os dados diariamente.
Condições e disponibilidade dependem da Pluggy. O FinControl não contrata planos nem força
atualizações pagas: o botão sincroniza os dados já disponíveis no provedor.

1. Entre em [Meu Pluggy](https://meu.pluggy.ai) e conecte seus bancos com consentimento.
2. Crie uma aplicação de desenvolvimento no [Dashboard Pluggy](https://dashboard.pluggy.ai).
3. Habilite o conector MeuPluggy. No Demo, autorize o compartilhamento por OAuth **para cada banco**.
   Copie o `itemId` de cada conexão criada nessa aplicação de desenvolvimento.
4. Na pasta do FinControl, execute o assistente abaixo. Ele pede as credenciais sem exibi-las
   e grava `.env` com permissão `0600`, ignorado pelo Git. Nunca envie segredos pelo chat.

```bash
python3 scripts/setup_pluggy.py
bash start.sh
```

5. Abra **Mais opções → Meu Pluggy** no FinControl e clique em **Sincronizar agora**.

Variáveis: `PLUGGY_CLIENT_ID`, `PLUGGY_CLIENT_SECRET` e `PLUGGY_ITEM_IDS` (UUIDs separados por vírgula).
Veja `.env.example`, sem credenciais reais. O Docker Compose lê `.env`; o Maven não o carrega
automaticamente — para desenvolver, forneça essas variáveis no ambiente do processo.
Os segredos ficam no servidor e nunca são retornados ao navegador. Quem administra Docker tem
acesso ao ambiente dos containers; proteja também o computador e seus backups.

### Escopo e conciliação

- Somente contas correntes em BRL e seus lançamentos efetivados dos últimos 12 meses, quando disponibilizados.
- Investimentos em BRL quando o conector disponibiliza esse produto; custo ausente permanece desconhecido.
- Cartões de crédito (subtipo `CREDIT_CARD`) em BRL, faturas, fechamentos, vencimentos, limites e compras são sincronizados quando a
  instituição disponibiliza esses dados. O Pluggy pode expor compras pendentes antes de fechar a
  fatura; a fatura fechada é a referência do valor e do vencimento.
- IDs externos identificam contas, transações e posições. Repetir a sincronização atualiza sem duplicar.
- O saldo importado é o saldo do banco, não a soma de um histórico potencialmente incompleto.
- Registros importados não podem ser excluídos manualmente. Em transações, você pode validar ou
  corrigir crédito (entrada), débito (saída) e categoria; essa escolha é preservada nas sincronizações.
  É permitido adicionar lançamentos manuais a uma conta importada; seu saldo continua sendo o valor
  informado pelo banco, portanto o lançamento manual não é somado novamente ao saldo bancário.
- Transações importadas que desaparecerem da janela completamente consultada são removidas;
  histórico anterior à janela e registros manuais são preservados. Posições importadas ausentes
  são removidas apenas quando a consulta de investimentos daquele item foi concluída.
- Conexões retiradas da configuração deixam seus dados anteriores salvos. Não há exclusão automática
  de contas nem sincronização agendada pelo FinControl. Consulte a data da última sincronização.
- Transferências entre contas podem aparecer como receita e despesa: classificação de transferências
  e conciliação com cadastros manuais ainda não existem. Evite duplicar contas importadas manualmente.

`GET /api/integrations/pluggy/status` informa configuração, estado, última sincronização e avisos.
`POST /api/integrations/pluggy/sync` inicia a sincronização em segundo plano (HTTP 202).
Sem configuração, retorna HTTP 400. Só uma sincronização por instância pode executar por vez.
Esta entrega valida o contrato com respostas simuladas; a primeira conexão real depende da sua configuração.

## Instalar no Android (PWA)

Não é APK nem publicação na Play Store. O Chrome instala a interface web em modo aplicativo.
Há navegação inferior, formulários adaptados ao toque e ícones próprios. O computador precisa
permanecer ligado com Docker em execução. Não há consultas ou lançamentos financeiros offline.

**Importante:** `localhost` no telefone é o próprio telefone, não o computador. Abrir por IP da
rede via HTTP não garante instalação: [PWAs exigem contexto seguro](https://developer.mozilla.org/en-US/docs/Web/Progressive_web_apps/Guides/Making_PWAs_installable).
Não altere a porta do Docker para `0.0.0.0` nem exponha o app diretamente: login não substitui HTTPS e proteção de rede.

Escolha um acesso privado:

1. **USB para uso e teste local:** instale as ferramentas Android Platform Tools (`adb`) no Ubuntu,
   habilite depuração USB no Android e autorize seu computador. Com o cabo conectado, execute
   `adb reverse tcp:8080 tcp:8080`. No Chrome do telefone, abra `http://localhost:8080`.
   A conexão depende do cabo/encaminhamento; pode ser necessário repetir o comando ao reconectar.
   Desabilite a depuração USB quando não for mais necessária.
2. **HTTPS privado sem cabo:** configure Tailscale no computador e no Android, somente para seus
   dispositivos autorizados. Configure [Tailscale Serve](https://tailscale.com/docs/reference/tailscale-cli/serve)
   com `tailscale serve --bg http://127.0.0.1:8080` e abra no telefone o endereço HTTPS fornecido.
   Use `FINCONTROL_SECURE_COOKIE=true` para esse acesso HTTPS e entre com seu login no telefone.
   Revise as permissões da sua rede privada e restrinja seus dispositivos autorizados.
   Não use Funnel nem publique o endereço por um túnel público.

Depois, no Chrome, menu **⋮ → Instalar aplicativo / Adicionar à tela inicial**.
A tela **Mais opções → Instalar aplicativo** repete as instruções e oferece o botão quando
o navegador disponibiliza essa opção. Esta entrega não instala ferramentas, altera sua rede
ou acessa o telefone automaticamente; a instalação física precisa ser feita no seu dispositivo.

## Hospedagem gratuita

Para usar pelo celular sem o computador ligado, siga [docs/HOSPEDAGEM.md](docs/HOSPEDAGEM.md)
(Oracle Cloud Always Free + Tailscale, com `scripts/server_setup.sh`, `scripts/deploy.sh` e backup diário
em `scripts/backup.sh`). O `Dockerfile` compila o projeto dentro do Docker, então o servidor só precisa de Docker.

## Próximos passos

### Celular sem depender do computador

É possível manter esta PWA no Android e executar o Spring Boot e o PostgreSQL em um servidor
hospedado, em vez do computador pessoal. O telefone passa a acessar esse servidor via HTTPS.
Transformar a interface em APK, por si só, não elimina a dependência do backend.

Login, autorização na API, proteção de sessão e CSRF já estão implementados para uso pessoal.
Antes dessa publicação, configurar HTTPS, segredos no ambiente do servidor, proteção do proxy,
limitação de tentativas adequada ao ambiente e backup com restauração validada. A migração do banco
e das credenciais Pluggy exige escolher e autorizar o provedor. Não foi contratada hospedagem
nem enviado qualquer dado a terceiros nesta etapa. O funcionamento atual continua local.

1. Definir seu login pessoal e entrar na nova interface.
2. Instalar a PWA no Android por um dos acessos privados acima.
3. Evoluir classificação de transferências, conciliação de faturas e histórico de investimentos.
4. Escolher e autorizar hospedagem para uso sem o computador, com HTTPS e backup automatizado.
