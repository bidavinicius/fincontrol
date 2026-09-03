# FinControl

Aplicação pessoal de gestão financeira, preparada para receber dados manuais, arquivos CSV e,
posteriormente, informações do Meu Pluggy por meio do Connector 200.

## Estado da primeira versão

- contas bancárias;
- categorias de receita e despesa;
- transações manuais;
- filtro de transações por período;
- PostgreSQL com migrações Flyway;
- validação dos dados e respostas padronizadas de erro.

## Requisitos

- Java 17 ou superior;
- Maven 3.6.3 ou superior;
- Docker com Docker Compose.

No Ubuntu:

```bash
sudo apt update
sudo apt install openjdk-17-jdk maven docker.io docker-compose-v2
```

## Executando

```bash
docker compose up -d
mvn spring-boot:run
```

O PostgreSQL do Docker é exposto na porta `5433` para não conflitar com uma
instalação local do PostgreSQL na porta padrão `5432`.

A API estará disponível em `http://localhost:8080`.

O campo `currentBalance` enviado ao criar ou atualizar uma conta representa o saldo inicial.
O saldo retornado pela API é calculado como saldo inicial mais receitas menos despesas.

## Exemplos

Criar conta:

```bash
curl -X POST http://localhost:8080/api/accounts \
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
  -H 'Content-Type: application/json' \
  -d '{
    "accountId": "UUID_DA_CONTA",
    "categoryId": "UUID_DA_CATEGORIA",
    "description": "Mercado",
    "amount": 149.90,
    "type": "EXPENSE",
    "occurredOn": "2026-09-03"
  }'
```

Listar as transações do mês:

```bash
curl 'http://localhost:8080/api/transactions?start=2026-09-01&end=2026-09-30'
```

## Atualização e exclusão

Os recursos podem ser atualizados com `PUT /api/accounts/{id}`,
`PUT /api/categories/{id}` e `PUT /api/transactions/{id}`, usando o mesmo corpo
das respectivas criações. Para exclusão, use `DELETE` nos mesmos caminhos.

Exemplo de atualização de transação:

```bash
curl -X PUT http://localhost:8080/api/transactions/UUID_DA_TRANSACAO \
  -H 'Content-Type: application/json' \
  -d '{
    "accountId": "UUID_DA_CONTA",
    "categoryId": "UUID_DA_CATEGORIA",
    "description": "Mercado semanal",
    "amount": 170.50,
    "type": "EXPENSE",
    "occurredOn": "2026-09-04"
  }'
```

Uma conta ou categoria com transações vinculadas não pode ser excluída. Exclua ou
mova as transações primeiro.

## Próxima etapa

Adicionar o primeiro dashboard web, importação CSV e integração com Pluggy.
